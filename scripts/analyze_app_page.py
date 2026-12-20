#!/usr/bin/env python3
"""Compare Android UI structures locally and suggest SwipeGap selector candidates."""

import argparse
import json
import os
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from collections import Counter
from pathlib import Path


class CaptureError(Exception):
    pass


def activity(adb, package):
    dump = adb("shell", "dumpsys", "activity", "activities").decode(errors="replace")
    for line in dump.splitlines():
        if not re.search(r"(?:topResumedActivity|mResumedActivity|ResumedActivity)\s*[:=]", line):
            continue
        entry = re.search(r"\s([\w.]+)/([\w.$]+)(?:\s|})", line)
        if not entry:
            continue
        if entry[1] != package:
            break
        return package + entry[2] if entry[2].startswith(".") else entry[2]
    raise CaptureError("当前前台应用不匹配，或无法确认 Activity。")


def inspect_tree(raw, package, name, labels):
    # Keep only structural attributes and explicitly allowed public navigation labels.
    try:
        body, closing, _ = raw.partition(b"</hierarchy>")
        tree = ET.fromstring(body + closing)
    except ET.ParseError:
        raise CaptureError("未获取到完整控件树，请等页面稳定后重试。") from None
    controls = []
    count = 0
    structure_complete = True

    def visit(node, button=None):
        nonlocal count, structure_complete
        if node.get("package") != package or node.get("password") == "true":
            structure_complete = False
            return None
        count += 1
        kind = node.get("class", "")
        if not re.fullmatch(r"[A-Za-z_][\w.]*", kind, re.ASCII):
            kind = "Unknown"
        item = dict(name=kind, children=[], visibleToUser=node.get("visible-to-user") != "false")
        for attr in ("clickable", "selected", "scrollable", "checked", "focusable", "focused",
                     "long-clickable", "enabled", "checkable"):
            item[attr.replace("long-clickable", "longClickable")] = node.get(attr) == "true"
        resource = node.get("resource-id", "")
        if re.fullmatch(r"(?:[A-Za-z_][\w.]*:id/)?[A-Za-z_]\w*", resource, re.ASCII):
            item["id"] = resource
            if resource.startswith(package + ":id/"):
                item["vid"] = resource.split("/")[-1]
        if item["clickable"]:
            button = node
        for attr, key in (("text", "text"), ("content-desc", "desc")):
            label = node.get(attr)
            if not label or label not in labels:
                continue
            item[key] = label
            if button is None or not item["visibleToUser"] or button.get("visible-to-user") == "false":
                continue
            bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", button.get("bounds", ""))
            if bounds:
                x, y, right, bottom = map(int, bounds.groups())
                control = dict(label=label, selected=button.get("selected") == "true",
                               center=[(x + right) // 2, (y + bottom) // 2])
                if right > x and bottom > y and control not in controls:
                    controls.append(control)
        for child in node.findall("node"):
            value = visit(child, button)
            if value is not None:
                item["children"].append(value)
        return item

    roots = [v for v in (visit(node) for node in tree.findall("node")) if v is not None]
    if not roots:
        raise CaptureError("控件树中没有目标应用的节点。")
    root = roots[0] if len(roots) == 1 else dict(name="Hierarchy", children=roots)
    return analyze(dict(activity=name, nodes=count, controls=controls, tree=root,
                        structureComplete=structure_complete and len(roots) == 1))


def capture(adb, package, labels):
    before = activity(adb, package)
    raw = adb("exec-out", "uiautomator", "dump", "/dev/tty")
    if activity(adb, package) != before:
        raise CaptureError("采集过程中 Activity 改变，请重新采集。")
    return inspect_tree(raw, package, before, labels)


CONTAINERS = ("RecyclerView", "ListView", "ScrollView", "HorizontalScrollView", "ViewPager",
              "ViewPager2", "TabWidget", "GridView", "WebView")


def kind(node):
    return node["name"].split(".")[-1]


def structure(node, depth=0):
    details = [node["id"]] if "id" in node else []
    details.extend(k for k in ("clickable", "selected", "scrollable") if node.get(k))
    if not node.get("visibleToUser", True):
        details.append("hidden")
    details.append(f'children={len(node["children"])}')
    yield "  " * depth + kind(node) + " [" + ", ".join(details) + "]"
    for child in node["children"]:
        yield from structure(child, depth + 1)


def analyze(page):
    counts = Counter()

    def walk(node):
        if not node.get("visibleToUser", True):
            return
        tag = kind(node)
        children = node["children"]
        if "id" in node:
            counts[f'{tag}[id="{node["id"]}"][visibleToUser=true]'] += 1
        # Use short relationships instead of the full, often unstable layout path.
        for index, child in enumerate(children):
            walk(child)
            if page.get("structureComplete") is not True or not child.get("visibleToUser", True):
                continue
            if "id" in child and tag not in CONTAINERS:
                continue
            leaf = kind(child) + "[visibleToUser=true]"
            if child.get("clickable"):
                leaf += "[clickable=true]"
            parent = tag + "[visibleToUser=true]"
            if tag in CONTAINERS or child.get("clickable") or kind(child) != tag:
                counts[f"{leaf} <n {parent}"] += 1
            if index and children[index - 1].get("visibleToUser", True):
                prev = kind(children[index - 1])
                if prev != kind(child):
                    counts[f"{prev}[visibleToUser=true] + {leaf} <n {parent}"] += 1
            if tag in CONTAINERS and child.get("clickable") and child["children"]:
                size = len(child["children"])
                for i, sub in enumerate(child["children"][:3], 1):
                    if sub.get("visibleToUser", True):
                        counts[f"{kind(sub)}[visibleToUser=true] <{i} {leaf}[childCount={size}] <{index+1} {parent}"] += 1

    walk(page["tree"])
    return dict(page, selectors=sorted(counts), counts=counts)


def compare(controls, targets, limit=8):
    shared = set.intersection(*(set(page["selectors"]) for page in targets))
    for page in controls:
        shared.difference_update(page["selectors"])

    def rank(selector):
        unique = all(p["counts"][selector] == 1 for p in targets)
        container = any(t + "[" in selector for t in CONTAINERS)
        short_id = bool(re.search(r':id/\w{1,3}"', selector))
        structural = " <" in selector
        score = 5 * container + 3 * unique + 2 * (not structural) - 2 * short_id
        if "[childCount=" in selector:
            score += 2
        return -score, len(selector), selector

    return dict(activityIds=sorted({page["activity"] for page in targets}),
                matches=sorted(shared, key=rank)[:limit])


def group_pages(pages, limit):
    controls = [page for page in pages if not page["expected"]]
    # Never merge different activities or routes without shared distinguishing evidence.
    routes = {}
    for page in pages:
        if page["expected"]:
            routes.setdefault((page["route"], page["activity"]), []).append(page)
    groups = []
    for (_, activity_id), samples in routes.items():
        for group in groups:
            if group[0]["activity"] == activity_id and compare(controls, group + samples, 1)["matches"]:
                group.extend(samples)
                break
        else:
            groups.append(samples[:])
    return [dict(routes=list(dict.fromkeys(p["route"] for p in group)), samples=len(group),
                 **compare(controls, group, limit)) for group in groups]


def read_json(path):
    try:
        return json.loads(path.read_text(encoding="utf-8"))
    except (OSError, ValueError):
        raise CaptureError("无法读取 JSON，请检查文件路径和格式。") from None


def require_complete_structure(pages):
    if any(p.get("structureComplete") is not True for p in pages):
        raise CaptureError("样本结构不完整，无法可靠回放或导出。请重新采集不含过滤节点的页面。")


def verify(group, samples):
    require_complete_structure(samples["pages"])
    # Pipe sanitized data to JVM test code. No XML, device identifiers or action execution.
    cmd = ["bash", "scripts/verify-local.sh", "--gradlew", "-q", "--no-configuration-cache",
           ":selector:verifyPages"]
    data = "\n".join(json.dumps(item, ensure_ascii=False) for item in (group, samples)) + "\n"
    try:
        result = subprocess.run(cmd, input=data.encode(), capture_output=True, check=True,
                                cwd=Path(__file__).resolve().parents[1], timeout=300)
        line = next(line for line in result.stdout.splitlines() if line.startswith(b"PAGE_RESULTS="))
        hits = json.loads(line.split(b"=", 1)[1])
        if not isinstance(hits, list) or len(hits) != len(samples["pages"]):
            raise ValueError()
    except (OSError, subprocess.SubprocessError, StopIteration, ValueError):
        raise CaptureError("验证失败，请检查 JDK 21、Android SDK、规则数组及选择器支持的属性。") from None
    rows = []
    for page, rules in zip(samples["pages"], hits):
        expected = page["expected"]
        rows.append(dict(route=page["route"], activity=page["activity"], expected=expected,
                         matched=bool(rules), rules=rules, passed=None if expected is None else expected == bool(rules)))
    return rows


def draft(groups, key):
    if not groups or any(not group["matches"] for group in groups):
        raise CaptureError("存在缺少独有特征的页面，不能安全生成草稿。请增加对照或检查页面结构。")
    rules = []
    for i, group in enumerate(groups, 1):
        rules.append(dict(key=i, name=f"页面 {i}", activityIds=group["activityIds"],
                          matches=group["matches"][:2], action="back"))
    return dict(key=key, name=f"页面退出草稿 {key}", matchRoot=True, fastQuery=False,
                actionCd=500, rules=rules)


def export(directory, samples, group, rows):
    if len(rows) != len(samples["pages"]) or not all(row["passed"] for row in rows):
        raise CaptureError("草稿回放存在误拦或漏拦，未导出。请检查候选和对照样本。")
    key = group["key"]
    test = f'''package li.songe.selector

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class PageDraft{key}Test {{
    @Test
    fun matchesOnlyTargetPages() {{
        val files = File("src/jvmTest/resources/page-draft-{key}")
        val hits = replayPages(
            files.resolve("group.json").readText(),
            files.resolve("samples.json").readText(),
        )
        assertEquals(listOf({", ".join(str(p["expected"]).lower() for p in samples["pages"])}), hits.map {{ it.isNotEmpty() }})
    }}
}}
'''
    checklist = [f'# {samples["package"]} · {samples["version"]}', '',
                 '仅供本地审查。检查规则组编号冲突、返回动作、其他版本及无障碍和 Automation 模式。',
                 '将 Kotlin 文件放入 selector/src/jvmTest/kotlin，两个 JSON 放入',
                 f'`selector/src/jvmTest/resources/page-draft-{key}/`，运行 `:selector:jvmTest`。', '']
    for i, row in enumerate(rows, 1):
        expected = '应返回' if row["expected"] else '应保留'
        checklist.append(f'- [ ] 样本 {i} · {row["route"]} · {row["activity"]} · {expected}')
    try:
        directory.mkdir(mode=0o700, parents=True, exist_ok=False)
        for name, value in (("samples", samples), ("group", group)):
            (directory / f"{name}.json").write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n",
                                                    encoding="utf-8")
        (directory / f"PageDraft{key}Test.kt").write_text(test, encoding="utf-8")
        (directory / "CHECKLIST.md").write_text("\n".join(checklist) + "\n", encoding="utf-8")
    except OSError:
        raise CaptureError("导出失败，请指定新的、可写的目录。不会覆盖已有目录。") from None


def collect(args, adb):
    def read(prompt, route, expected):
        if prompt:
            print(f"[{route}] {prompt}，按回车采集。", file=sys.stderr, flush=True)
            input()
        page = capture(adb, args.package, args.label)
        summary = {k: page[k] for k in ("activity", "nodes", "controls")}
        print(json.dumps(summary, ensure_ascii=False), file=sys.stderr, flush=True)
        return dict(page, route=route, expected=expected)

    if args.inspect:
        return [read("", "当前页", None if not args.expect else args.expect == "target")]
    pages = []
    for route in args.route or ["默认"]:
        pages.append(read("打开普通页面", route, False))
        for i in range(args.targets):
            pages.append(read(f"打开目标页面或切换内容（{i+1}/{args.targets}）", route, True))
        pages.append(read("返回普通页面", route, False))
    return pages


def main():
    parser = argparse.ArgumentParser(description="只读对比 Android 页面并用 SwipeGap 选择器复验")
    parser.add_argument("--package", required=True, help="目标应用包名")
    parser.add_argument("--label", action="append", default=[], help="允许保留的公开导航词，完整匹配，可重复")
    parser.add_argument("--inspect", action="store_true", help="只检查当前页面")
    parser.add_argument("--expect", choices=["target", "control"], help="单页验证预期")
    parser.add_argument("--targets", type=int, default=2, help="每个入口的目标页采样次数")
    parser.add_argument("--route", action="append", help="公开入口名，每个入口分别对比，可重复")
    parser.add_argument("--structure", action="store_true", help="输出脱敏控件树")
    parser.add_argument("--limit", type=int, default=8, help="每组候选数量上限")
    parser.add_argument("--verify", type=Path, help="用 JVM 选择器验证本地应用规则组 JSON")
    parser.add_argument("--save", type=Path, help="独立保存脱敏对比样本到新文件，便于重复调试")
    parser.add_argument("--replay", type=Path, help="读取脱敏 samples.json，跳过 ADB")
    parser.add_argument("--draft", type=Path, help="验证后导出到新目录")
    parser.add_argument("--key", type=int, help="新草稿的规则组编号")
    args = parser.parse_args()
    if not re.fullmatch(r"[A-Za-z_][\w.]*", args.package, re.ASCII):
        parser.error("请提供合法包名")
    if min(args.targets, args.limit) < 1:
        parser.error("--targets 和 --limit 至少为 1")
    if args.expect and not (args.inspect and args.verify):
        parser.error("--expect 需要 --inspect 和 --verify")
    if args.inspect and (args.draft or args.route or args.replay or args.save):
        parser.error("--inspect 不支持多入口、回放或导出草稿")
    if args.replay and (args.save or args.label or args.route):
        parser.error("--replay 使用已保存的入口和公开导航词，不重新采集")
    if args.draft and (args.verify or not args.key or not 0 < args.key <= 2147483647):
        parser.error("--draft 需指定正整数 --key，不能与 --verify 同用")
    if args.route and len(set(args.route)) != len(args.route):
        parser.error("入口名应唯一")

    if any(path and path.exists() for path in (args.draft, args.save)):
        parser.error("输出路径已经存在，请使用新路径。")
    if args.save and not args.save.parent.is_dir():
        parser.error("--save 需要已存在的父目录")
    existing = read_json(args.verify) if args.verify else None

    def adb(*cmd):
        try:
            return subprocess.run(["adb", *cmd], capture_output=True, check=True, timeout=30).stdout
        except (OSError, subprocess.SubprocessError):
            raise CaptureError("ADB 采集失败，请确认已授权单台设备并保持页面稳定。") from None

    version = "unknown"
    if args.replay:
        saved = read_json(args.replay)
        if saved["package"] != args.package:
            raise CaptureError("回放包名不匹配。")
        version = saved["version"]
        pages = [analyze(page) for page in saved["pages"]]
        expected = [p["expected"] for p in pages]
        if not all(isinstance(value, bool) for value in expected) or set(expected) != {True, False}:
            raise CaptureError("回放需要正反两种样本。")
    else:
        pages = collect(args, adb)
        if args.draft or args.save:
            try:
                dump = adb("shell", "dumpsys", "package", args.package).decode(errors="replace")
            except CaptureError:
                dump = ""  # A missing version should not discard a complete session.
            match = re.search(r"\bversionName=([\w.+-]+)", dump, re.ASCII)
            if match:
                version = match[1]
    samples = dict(package=args.package, version=version,
                   pages=[dict(route=p["route"], expected=p["expected"], activity=p["activity"],
                               tree=p["tree"], structureComplete=p.get("structureComplete") is True)
                          for p in pages])
    if args.save:
        try:
            with open(args.save, "x", encoding="utf-8", opener=lambda path, flags: os.open(path, flags, 0o600)) as output:
                json.dump(samples, output, ensure_ascii=False)
        except OSError:
            raise CaptureError("保存失败，请使用新文件并确认父目录可写。") from None
    result = compare([p for p in pages if p["expected"] is False],
                     [p for p in pages if p["expected"] is not False], args.limit)
    result["structureComplete"] = all(p.get("structureComplete") is True for p in pages)
    if not result["structureComplete"]:
        print("部分页面仅可检查，结构有缺失或未知，不支持验证与草稿导出。", file=sys.stderr)
    if not args.inspect:
        result["groups"] = group_pages(pages, args.limit)
    if args.structure:
        result["structure"] = [dict(route=p["route"], activity=p["activity"], expected=p["expected"],
                                    lines=list(structure(p["tree"]))) for p in pages]
    if args.verify or args.draft:
        require_complete_structure(pages)
        group = existing if args.verify else draft(result["groups"], args.key)
        if re.search(r"\b(text|desc)\s*[!^$*~=]", json.dumps(group, ensure_ascii=False)):
            print("文字条件只会看到采集时 --label 指定的完整公开导航词。", file=sys.stderr)
        rows = verify(group, samples)
        result["verification"] = rows
        if args.draft and all(row["passed"] for row in rows):
            export(args.draft, samples, group, rows)
            result["draft"] = str(args.draft)
    print(json.dumps(result, ensure_ascii=False, indent=2))
    if any(row["passed"] is False for row in result.get("verification", [])):
        sys.exit("存在误拦或漏拦，请检查规则和公开导航词。")
    if not result["matches"] and not any(g["matches"] for g in result.get("groups", [])):
        print("没有所有目标页共享的独有特征，请检查分组或 --structure。", file=sys.stderr)


if __name__ == "__main__":
    try:
        main()
    except CaptureError as error:
        sys.exit(str(error))
    except (KeyError, TypeError, AttributeError, IndexError, ValueError, RecursionError):
        sys.exit("页面数据格式不正确或层级过深。")
    except (EOFError, KeyboardInterrupt):
        sys.exit("已取消采集。")
