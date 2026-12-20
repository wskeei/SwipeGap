import json
import unittest
from io import StringIO
from pathlib import Path
from tempfile import TemporaryDirectory
from unittest.mock import patch

from scripts import analyze_app_page as pages


PKG = "example.shop"
ACTIVITY = "example.shop.Main"


def sample(*ids, selected=False):
    nodes = "".join(
        f'<node package="{PKG}" class="android.widget.FrameLayout" resource-id="{name}" />'
        for name in ids
    )
    return f"""<hierarchy><node package="{PKG}" class="android.view.View"
        text="private-note" content-desc="Home" clickable="true"
        selected="{str(selected).lower()}" bounds="[0,10][40,60]">{nodes}
        <node package="example.keyboard" resource-id="example.keyboard:id/secret" class="android.view.View"/>
        <node package="{PKG}" text="private-note" class="android.view.View" resource-id="https://example.org/path"/>
    </node></hierarchy>""".encode()


class AnalyzePageTest(unittest.TestCase):
    def read(self, *ids, selected=False):
        return pages.inspect_tree(sample(*ids, selected=selected), PKG, ACTIVITY, ["Home"])

    def test_only_repeatable_target_ids_survive_all_controls(self):
        base = self.read("example.shop:id/header", selected=True)
        after = self.read("example.shop:id/footer")
        feed = "example.feature:id/feed"
        first = self.read("example.shop:id/header", feed, "example.feature:id/ad")
        second = self.read("example.shop:id/footer", feed)
        result = pages.compare([base, after], [first, second])
        self.assertEqual(result["matches"], [
            'FrameLayout[id="example.feature:id/feed"][visibleToUser=true]'
        ])
        self.assertEqual(result["activityIds"], [ACTIVITY])
        self.assertNotIn("action", result)
        self.assertEqual(base["controls"][0]["center"], [20, 35])
        self.assertTrue(base["controls"][0]["selected"])
        self.assertFalse(first["controls"][0]["selected"])

    def test_no_raw_text_or_foreign_nodes_and_no_guess_on_identical_pages(self):
        page = self.read("example.shop:id/header")
        report = pages.compare([page], [page])
        self.assertEqual(report["matches"], [])
        rendered = json.dumps([page, report])
        for private in ("private-note", "keyboard", "https://", "secret"):
            self.assertNotIn(private, rendered)

    def test_rejects_wrong_package_malformed_tree_and_activity_change(self):
        for raw in (sample().split(b'</hierarchy>')[0], b'<hierarchy/>', b'private-note', b'<hierarchy><node package="other"/></hierarchy>'):
            with self.assertRaises(pages.CaptureError) as failure:
                pages.inspect_tree(raw, PKG, ACTIVITY, [])
            self.assertNotIn("private-note", str(failure.exception))
        with patch.object(pages, "activity", side_effect=[ACTIVITY, "example.shop.Other"]):
            with self.assertRaises(pages.CaptureError):
                pages.capture(lambda *cmd: sample(), PKG, [])

    def test_resumed_activity_expands_relative_names_and_rejects_other_apps(self):
        dump = b"topResumedActivity=ActivityRecord{abc u0 example.shop/.Main t12}"
        self.assertEqual(pages.activity(lambda *cmd: dump, PKG), ACTIVITY)
        with self.assertRaises(pages.CaptureError):
            pages.activity(lambda *cmd: dump, "example.other")


class PageWorkflowTest(unittest.TestCase):
    def page(self, body, route="Home", expected=True, activity=ACTIVITY):
        tree = f'<hierarchy><node class="FrameLayout" package="{PKG}">{body}</node></hierarchy>'
        page = pages.inspect_tree(tree.encode(), PKG, activity, ["Home"])
        return dict(page, route=route, expected=expected)

    def test_label_uses_nearest_clickable_ancestor_without_retaining_private_content(self):
        page = self.page("""
            <node package="example.shop" clickable="true" bounds="[0,0][400,400]">
              <node package="example.shop" clickable="true" selected="true" bounds="[10,20][50,60]">
                <node package="example.shop" text="Home" content-desc="private-note"/>
                <node package="example.shop" text="Home" />
                <node package="example.shop" password="true" resource-id="example.shop:id/secret"/>
                <node package="example.shop" resource-id="https://example.org/private"/>
              </node>
            </node>""")
        self.assertEqual(page["controls"], [dict(label="Home", selected=True, center=[30, 40])])
        for private in ("private-note", "secret", "https://", "bounds"):
            self.assertNotIn(private, json.dumps(page))

    def test_structure_and_siblings_without_ids(self):
        album = self.page("""
            <node class="ScrollView" package="example.shop">
              <node class="View" package="example.shop" clickable="true">
                <node class="ImageView" package="example.shop"/>
                <node class="ImageView" package="example.shop"/>
              </node>
              <node class="Button" package="example.shop"/>
            </node>""")
        matches = pages.compare([self.page("")], [album])["matches"]
        self.assertIn("[childCount=2]", matches[0])
        self.assertTrue(any(" + " in s for s in matches))
        self.assertIn("    View [clickable, children=2]", list(pages.structure(album["tree"])))
        self.assertFalse(pages.compare([album], [album])["matches"])

    def test_pruned_sibling_cannot_become_a_verified_first_child(self):
        target = self.page("""
            <node package="example.shop" class="ScrollView">
              <node package="example.shop" password="true" class="EditText" text="redacted"/>
              <node package="example.shop" class="View" clickable="true">
                <node package="example.shop" class="ImageView"/>
              </node>
            </node>""")
        self.assertFalse(target["structureComplete"])
        self.assertNotIn("redacted", json.dumps(target))
        self.assertNotIn("EditText", json.dumps(target))
        self.assertFalse(any(" <" in value for value in target["selectors"]))
        control = self.page("", expected=False)
        for incomplete in (target, {k: v for k, v in target.items() if k != "structureComplete"}):
            samples = {"package": PKG, "version": "1", "pages": [control, incomplete]}
            with self.assertRaisesRegex(pages.CaptureError, "结构不完整"), patch.object(pages.subprocess, "run") as jvm:
                pages.verify({}, samples)
            jvm.assert_not_called()
            with TemporaryDirectory() as tmp:
                path = Path(tmp) / "samples.json"
                path.write_text(json.dumps(samples))
                dest = Path(tmp) / "out"
                with patch("sys.argv", ["tool", "--package", PKG, "--replay", str(path),
                                       "--draft", str(dest), "--key", "123"]), patch("sys.stderr", new_callable=StringIO):
                    with self.assertRaisesRegex(pages.CaptureError, "结构不完整"):
                        pages.main()
                self.assertFalse(dest.exists())

    def test_limit_prefers_unique_containers_and_ignores_hidden_nodes(self):
        def widget(kind, resource, visible="true"):
            return (f'<node class="{kind}" package="{PKG}" resource-id="{PKG}:id/{resource}" '
                    f'visible-to-user="{visible}"/>')
        tree = "".join(widget("View", f"a{i}") for i in range(10))
        page = self.page(tree + widget("RecyclerView", "list_of_items") +
                         widget("RecyclerView", "other") * 2 + widget("ListView", "hidden", "false"))
        result = pages.compare([], [page], 1)
        self.assertEqual(len(result["matches"]), 1)
        self.assertIn("list_of_items", result["matches"][0])
        self.assertEqual(len(pages.compare([], [page], 20)["matches"]), 12)

    def test_routes_merge_only_with_common_evidence_and_activity(self):
        a = '<node package="example.shop" class="View" resource-id="example.shop:id/feed"/>'
        b = a.replace("feed", "album")
        samples = [self.page("", expected=False), self.page(a), self.page(a, "Search"),
                   self.page(b, "Profile"), self.page(a, "Other", activity="example.shop.Other")]
        groups = pages.group_pages(samples, 8)
        self.assertEqual([g["routes"] for g in groups], [["Home", "Search"], ["Profile"], ["Other"]])
        self.assertEqual(len(pages.draft(groups, 100)["rules"]), 3)
        with self.assertRaises(pages.CaptureError):
            pages.draft(pages.group_pages(samples + [self.page(a, expected=False)], 8), 100)

    def test_replay_reports_false_positives_and_misses(self):
        samples = dict(package=PKG, pages=[self.page("", expected=False), self.page("")])
        with patch.object(pages.subprocess, "run") as run:
            run.return_value.stdout = b'PAGE_RESULTS=[[1],[]]\n'
            rows = pages.verify({}, samples)
            self.assertEqual([row["passed"] for row in rows], [False, False])
            run.return_value.stdout = b'PAGE_RESULTS=[]\n'
            with self.assertRaises(pages.CaptureError):
                pages.verify({}, samples)

    def test_export_preserves_existing_files_and_skips_failed_replays(self):
        samples = dict(package=PKG, version="1.0", pages=[self.page("", expected=False), self.page("")])
        rows = [dict(route="Home", activity=ACTIVITY, expected=p["expected"], passed=True)
                for p in samples["pages"]]
        with TemporaryDirectory() as tmp:
            dest = Path(tmp) / "draft"
            with self.assertRaises(pages.CaptureError):
                pages.export(dest, samples, {"key": 12}, [{"passed": False}])
            self.assertFalse(dest.exists())
            pages.export(dest, samples, {"key": 12}, rows)
            self.assertEqual({p.name for p in dest.iterdir()},
                             {"samples.json", "group.json", "PageDraft12Test.kt", "CHECKLIST.md"})
            with self.assertRaises(pages.CaptureError):
                pages.export(dest, samples, {"key": 12}, rows)
            self.assertEqual(pages.read_json(dest / "samples.json"), samples)

    def test_capture_save_and_offline_replay_without_device(self):
        with TemporaryDirectory() as tmp:
            dest = Path(tmp) / "samples.json"
            cmd = ["analyze_app_page.py", "--package", PKG]
            feed = self.page('<node package="example.shop" class="RecyclerView" resource-id="example.shop:id/list"/>')
            control = self.page('<node package="example.shop" text="private-content"/>')
            with patch("sys.argv", cmd + ["--route", "Home", "--route", "Search", "--targets", "1",
                                          "--save", str(dest)]), patch("builtins.input", return_value=""), \
                    patch.object(pages, "capture", side_effect=[control, feed, control] * 2), \
                    patch.object(pages.subprocess, "run") as adb, patch("sys.stdout", new_callable=StringIO), \
                    patch("sys.stderr", new_callable=StringIO):
                adb.return_value.stdout = b"versionName=1.2.3"
                pages.main()
            self.assertNotIn("private-content", dest.read_text())
            self.assertEqual(pages.read_json(dest)["version"], "1.2.3")
            with patch("sys.argv", cmd + ["--replay", str(dest), "--structure"]), \
                    patch.object(pages.subprocess, "run") as adb, patch("sys.stdout", new_callable=StringIO) as out:
                pages.main()
                adb.assert_not_called()
                result = json.loads(out.getvalue())
                self.assertEqual(result["groups"][0]["routes"], ["Home", "Search"])
                self.assertEqual(len(result["structure"]), 6)
