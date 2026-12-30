from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

from scripts import ci_candidate_cache as cache

ROOT = Path(__file__).resolve().parents[2]


class RollingCandidateTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.snap = Path(self.temp.name, "snapshot")
        self.live = Path(self.temp.name, "live")
        self.snap.mkdir()

    @staticmethod
    def key(i):
        return f"{i:032x}"

    def test_real_read_hot_new_and_cold_compete_under_exact_cap(self):
        a, b, c, new = (self.key(i) for i in range(4))
        for name in (a, b, c):
            (self.snap / name).write_bytes(b"1234")
        (self.snap / cache.HISTORY).write_text(f"{a} 01\n{b} ff\n")
        self.assertTrue(cache.prepare(self.snap, self.live))
        with (self.live / a).open("rb") as stream:
            self.assertEqual(stream.read(), b"1234")
        (self.live / new).write_bytes(b"4321")
        (self.live / "gc.properties").write_text("local only")
        self.assertTrue(cache.pack(self.snap, self.live, 80))
        self.assertEqual(cache.history(self.snap), {a: 3, new: 1})
        self.assertEqual(sum(f.stat().st_size for f in self.snap.iterdir()), 80)
        self.assertFalse((self.snap / "gc.properties").exists())
        self.assertTrue((self.live / b).exists())  # never evict a live Gradle entry

    def test_eight_build_history_and_determinism_across_restores(self):
        a, b, c = (self.key(i) for i in range(3))
        for name in (c, b, a):
            (self.snap / name).write_bytes(b"x")
        (self.snap / cache.HISTORY).write_text(f"{a} 80\n{b} 16\n{c} 13\n")
        self.assertTrue(cache.prepare(self.snap, self.live))
        self.assertTrue(cache.pack(self.snap, self.live, 37))
        self.assertEqual(cache.history(self.snap), {c: 0x26})

    def test_oversize_key_does_not_prevent_small_snapshot_or_count_as_hit(self):
        self.assertTrue(cache.prepare(self.snap, self.live))
        (self.live / self.key(1)).write_bytes(b"x" * 100)
        (self.live / self.key(2)).write_bytes(b"x")
        self.assertTrue(cache.pack(self.snap, self.live, 37))
        self.assertEqual(cache.history(self.snap), {self.key(2): 1})

    def test_only_oversized_or_empty_refuses_optional_save(self):
        self.assertTrue(cache.prepare(self.snap, self.live))
        self.assertFalse(cache.pack(self.snap, self.live, 100))
        (self.live / self.key(1)).write_bytes(b"x" * 100)
        self.assertFalse(cache.pack(self.snap, self.live, 100))

    def test_links_invalid_history_and_directory_roots_fail_closed(self):
        key = self.key(1)
        (self.snap / key).symlink_to(__file__)
        with self.assertRaises(ValueError):
            list(cache.payloads(self.snap))
        (self.snap / key).unlink()
        (self.snap / cache.HISTORY).symlink_to(__file__)
        with self.assertRaises(ValueError):
            cache.history(self.snap)
        (self.snap / cache.HISTORY).unlink()
        (self.snap / cache.HISTORY).write_text(f"{key} 01\n{key} 02\n")
        with self.assertRaises(ValueError):
            cache.history(self.snap)
        other = self.live
        other.symlink_to(self.snap, target_is_directory=True)
        with self.assertRaises(ValueError):
            list(cache.payloads(other))

    def test_noatime_detection_skips_publish_without_losing_warm_inputs(self):
        (self.snap / self.key(0)).write_bytes(b"x")
        with patch.object(cache, "supports_read_tracking", return_value=False):
            self.assertFalse(cache.prepare(self.snap, self.live))
        self.assertTrue((self.live / self.key(0)).is_file())

    def test_workflow_stages_only_candidate_and_never_saves_a_pr(self):
        ci = (ROOT / ".github/workflows/ci.yml").read_text()
        candidate = ci.split("  candidate:\n", 1)[1].split("  image:\n", 1)[0]
        self.assertEqual(candidate.count("path: ${{ env.SWIPEGAP_CANDIDATE_SNAPSHOT }}"), 2)
        self.assertIn("scripts/ci_candidate_cache.py prepare", candidate)
        self.assertIn("scripts/ci_candidate_cache.py pack", candidate)
        self.assertIn("steps.task-cache-inputs.outputs.allowed == 'true'", candidate)
        self.assertIn("github.ref == 'refs/heads/main'", candidate.split("- name: Save Gradle task outputs")[1])
        self.assertNotIn("ci_candidate_cache", ci.split("  candidate:\n", 1)[0])
