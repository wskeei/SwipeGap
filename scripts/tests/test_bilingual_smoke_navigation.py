"""Regression tests for the release smoke test's duplicate-label navigation."""
import runpy
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

smoke = runpy.run_path(str(Path(__file__).resolve().parents[1] / "smoke-test-bilingual.py"))
PKG, SETTINGS, TAB_IDS = (smoke[key] for key in ("PKG", "SETTINGS", "TAB_IDS"))
ui_matches = smoke["ui_matches"]


class BilingualSmokeNavigationTest(unittest.TestCase):
    def test_same_named_page_action_cannot_shadow_settings_tab(self):
        for label in ("Settings", "设置"):
            with self.subTest(label=label):
                root = ET.fromstring(f"""
                  <hierarchy>
                    <node package="{PKG}" text="{label}" clickable="true"
                          bounds="[0,10][90,90]" />
                    <node package="{PKG}" resource-id="{TAB_IDS[SETTINGS]}" clickable="false"
                          selected="true" bounds="[300,810][400,890]">
                        <node package="{PKG}" text="{label}" bounds="[315,850][385,880]" />
                    </node>
                  </hierarchy>""")
                self.assertEqual(
                    {SETTINGS: ("350", "850")},
                    ui_matches(root, {SETTINGS: {label}}, selected=SETTINGS, tab_ids=TAB_IDS)[0],
                )

    def test_wrong_label_missing_tag_and_inactive_tab_do_not_pass(self):
        for text, resource, selected, clickable in (
            ("Settings", "", "true", "false"),
            ("设置", TAB_IDS[SETTINGS], "true", "false"),
            ("Settings", TAB_IDS[SETTINGS], "false", "true"),
            ("Settings", TAB_IDS[SETTINGS], "false", "false"),
        ):
            with self.subTest(text=text, resource=resource, selected=selected, clickable=clickable):
                root = ET.fromstring(f"""
                  <hierarchy>
                    <node package="{PKG}" text="{text}" resource-id="{resource}" clickable="{clickable}"
                          selected="{selected}" bounds="[300,810][400,890]" />
                  </hierarchy>""")
                self.assertEqual(
                    {},
                    ui_matches(root, {SETTINGS: {"Settings"}}, selected=SETTINGS, tab_ids=TAB_IDS)[0],
                )
