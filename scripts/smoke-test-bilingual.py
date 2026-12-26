#!/usr/bin/env python3
"""Check the first-run consent & navigation UI in both languages on a disposable CI AVD."""
import argparse
import re
import subprocess
import time
import xml.etree.ElementTree as ET
from pathlib import Path

PKG = "io.github.wskeei.swipegap"
TITLE = "使用声明"
ACCEPT = "同意"
A11Y = "关于无障碍"
PAUSE = "知止"
HUB = "管理应用拦截、使用申请和规则订阅。"
APP_LIST = "应用列表"
SETTINGS = "设置"
TAB_IDS = {"首页": "swipegap_tab_0", PAUSE: "swipegap_tab_1",
           "分析": "swipegap_tab_4", SETTINGS: "swipegap_tab_3"}
PAUSE_SHORTCUTS = ("swipegap://page?tab=1", "gkd://page/4")
RES = Path(__file__).resolve().parents[1] / "app/src/main/res"


def strings(folder):
    out = {}
    for file in sorted(folder.glob("*.xml")):
        for node in ET.parse(file).getroot().findall("string"):
            value = "".join(node.itertext()).strip()
            if len(value) >= 2 and value.startswith('"') and value.endswith('"'):
                value = value[1:-1]
            out[node.get("name")] = value
    return out


def terms(labels):
    zh_dir = RES / "values-zh"
    zh = strings(zh_dir if zh_dir.is_dir() else RES / "values")
    en = strings(RES / ("values" if zh_dir.is_dir() else "values-en"))
    expected = {}
    for label in labels:
        english = {en[key] for key, value in zh.items() if value == label and key in en}
        english = {v for v in english if v.strip() and not re.search(r"[\u3400-\u9fff]", v)}
        if not english:
            raise ValueError(f"Missing English resource for checked UI label {label!r}")
        expected[label] = english
    return expected


def selected_control(node, parents):
    """Android exposes Compose selection as selected (tab) or checked (radio)."""
    while node is not None:
        if node.get("checked") == "true" or node.get("selected") == "true":
            return True
        if node.get("clickable") == "true":
            return False
        node = parents.get(node)
    return False


def ui_matches(root, expected, *, selected=None, tab_ids=None):
    """Match localized content; constrain nav labels to their actual tagged tab setters."""
    tab_ids = tab_ids or {}
    parents = {child: parent for parent in root.iter() for child in parent}
    hits, observed = {}, []
    for node in root.iter("node"):
        if node.get("package") != PKG:
            continue
        for attr in ("text", "content-desc"):
            value = node.get(attr, "").strip()
            if value:
                observed.append(value)
            for key, options in expected.items():
                if key in hits or value not in options:
                    continue
                target = node
                if key in tab_ids:
                    # Unmerged trees may report the label on a child of the tab.
                    while target is not None and target.get("resource-id") != tab_ids[key]:
                        target = parents.get(target)
                    if target is None:
                        continue
                    # Compose does not expose an already selected Role.Tab as clickable.
                    if target.get("clickable") != "true" and target.get("selected") != "true":
                        continue
                if key == selected and not selected_control(target, parents):
                    continue
                bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", target.get("bounds", ""))
                if bounds:
                    left, top, right, bottom = map(int, bounds.groups())
                    if right > left and bottom > top:
                        hits[key] = (str((left + right) // 2), str((top + bottom) // 2))
    return hits, observed


def device(args):
    def adb(*parts, timeout=25):
        return subprocess.check_output(
            [args.adb, "-s", args.serial, *parts], text=True, timeout=timeout
        ).strip()

    if not re.fullmatch(r"emulator-\d+", args.serial) or not any(
        adb("shell", "getprop", key) == "1" for key in ("ro.boot.qemu", "ro.kernel.qemu")
    ):
        raise RuntimeError("Refusing to modify locales or accept terms on anything except the disposable smoke AVD")
    if int(adb("shell", "getprop", "ro.build.version.sdk")) < 33:
        raise RuntimeError("API 33+ required")

    def switch(tag):
        adb("shell", "cmd", "locale", "set-app-locales", PKG, "--user", "0", "--locales", tag)
        adb("shell", "am", "force-stop", PKG)
        if tag not in adb("shell", "cmd", "locale", "get-app-locales", PKG, "--user", "0"):
            raise RuntimeError(f"OS did not persist {tag}")
        output = adb("shell", "am", "start", "-W", "-n", PKG + "/.MainActivity")
        if "Status: ok" not in output:
            raise RuntimeError(f"Locale cold launch failed: {output}")

    dump = "/data/local/tmp/swipegap-bilingual-smoke.xml"

    def locate(expected, *, english=False, selected=None, scroll_to_brief=False, tab_ids=None):
        swipes = 0
        limit = time.monotonic() + 35
        hits, observed = {}, []
        while time.monotonic() < limit:
            adb("shell", "rm", "-f", dump)
            try:
                adb("shell", "uiautomator", "dump", dump, timeout=12)
                root = ET.fromstring(adb("exec-out", "cat", dump))
                hits, observed = ui_matches(root, expected, selected=selected, tab_ids=tab_ids)
                if hits.keys() == expected.keys():
                    if english and any(re.search(r"[\u3400-\u9fff]", s) for s in observed):
                        raise RuntimeError("Chinese text leaked into English first-run consent UI")
                    return hits
                # Only the Home overview scrolls here; restrict gestures to its viewport.
                if scroll_to_brief and swipes < 3:
                    for viewport in root.iter("node"):
                        if viewport.get("package") != PKG or viewport.get("scrollable") != "true":
                            continue
                        bounds = re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", viewport.get("bounds", ""))
                        if bounds:
                            l, t, r, b = map(int, bounds.groups())
                            x, h = (l + r) // 2, b - t
                            if h > 0:
                                adb("shell", "input", "swipe", str(x), str(t + h * 3 // 4),
                                    str(x), str(t + h // 4), "350")
                                swipes += 1
                                break
            except (ET.ParseError, subprocess.CalledProcessError, subprocess.TimeoutExpired):
                pass
            time.sleep(.35)
        missing = [key for key in expected if key not in hits]
        raise RuntimeError(f"Missing expected app UI {missing}. Visible app labels: {observed[:20]}")

    def zh(*labels):
        return {label: {label} for label in labels}

    def verify_hub(labels):
        nav = locate(labels(*TAB_IDS), tab_ids=TAB_IDS)
        adb("shell", "input", "tap", *nav[PAUSE])
        # Check both the selected tab and body rather than trusting a persistent bottom label.
        locate(labels(HUB, *TAB_IDS), selected=PAUSE, tab_ids=TAB_IDS)

        for uri in PAUSE_SHORTCUTS:
            # Reset to Settings before each link, so a link that no-ops cannot pass.
            nav = locate(labels(SETTINGS), tab_ids=TAB_IDS)
            adb("shell", "input", "tap", *nav[SETTINGS])
            locate(labels(APP_LIST, SETTINGS), selected=SETTINGS, tab_ids=TAB_IDS)
            result = adb("shell", "am", "start", "-W", "-a", "android.intent.action.VIEW",
                         "-d", uri, "-p", PKG)
            if "Status: ok" not in result:
                raise RuntimeError(f"Shortcut {uri} failed: {result}")
            locate(labels(HUB, *TAB_IDS), selected=PAUSE, tab_ids=TAB_IDS)

    def verify_brief(folder):
        tr = strings(RES / folder)

        def tap(hits, key):
            adb("shell", "input", "tap", *hits[key])

        analytics, home, today, month, review = (
            tr[key] for key in ("i18n_home_analytics", "i18n_home_home", "i18n_core_today",
                                "i18n_core_last_30_days", "i18n_home_full_review")
        )
        # Start with a different, verified choice. A broken link which merely switches
        # tabs while retaining the previous period must not pass this check.
        tap(locate(zh(analytics), tab_ids={analytics: TAB_IDS["分析"]}), analytics)
        tap(locate(zh(review, month)), month)
        tap(locate(zh(month, home), selected=month, tab_ids={home: TAB_IDS["首页"]}), home)

        # The test APK starts with a clean installation. The card deliberately replaces
        # the visible texts with a localized TalkBack summary in its semantics.
        summary = re.sub(r"%[123]\$d", "0", tr["home_overview_briefing_a11y_summary"])
        summary += " " + tr["home_overview_briefing_empty_hint"]
        tap(locate(zh(summary), scroll_to_brief=True), summary)
        locate(zh(review, today), selected=today)

    # Navigation only on the disposable AVD; never grant permissions, enable
    # accessibility, add subscriptions, or modify enforcement settings.
    try:
        switch("zh-CN")
        locate(zh(TITLE, ACCEPT))
        switch("en-US")
        for title in (TITLE, A11Y):
            hit = locate(terms((title, ACCEPT)), english=True)
            adb("shell", "input", "tap", *hit[ACCEPT])
        verify_brief("values")
        verify_hub(lambda *labels: terms(labels))
        switch("zh-CN")
        verify_brief("values-zh")
        verify_hub(zh)
        print("Verified zh/en consent, Home summary to Today, Pause hub, Settings app list and legacy links on " + args.serial)
    finally:
        # No locales argument = empty, returning to the system language.
        adb("shell", "cmd", "locale", "set-app-locales", PKG, "--user", "0")
        adb("shell", "rm", "-f", dump)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", required=True)
    parser.add_argument("--serial", required=True)
    device(parser.parse_args())
