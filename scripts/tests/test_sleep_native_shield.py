from pathlib import Path
import unittest
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
ANDROID = "{http://schemas.android.com/apk/res/android}"


class SleepNativeShieldContract(unittest.TestCase):
    def test_permissions_are_disclosed_and_recovery_is_private(self):
        manifest = ET.parse(ROOT / "app/src/main/AndroidManifest.xml")
        names = {entry.get(ANDROID + "name") for entry in manifest.findall("uses-permission")}
        for permission in ("ACCESS_NOTIFICATION_POLICY", "RECEIVE_BOOT_COMPLETED"):
            self.assertIn("android.permission." + permission, names)
            for document in ("PRIVACY.md", "PRIVACY.en.md"):
                self.assertIn(permission, (ROOT / document).read_text())
        receiver = next(r for r in manifest.findall("application/receiver")
                        if r.get(ANDROID + "name") == ".receiver.SleepRecoveryReceiver")
        self.assertEqual("false", receiver.get(ANDROID + "exported"))
        self.assertEqual("android.intent.action.BOOT_COMPLETED",
                         receiver.find("intent-filter/action").get(ANDROID + "name"))
        actions = {a.get(ANDROID + "name") for a in receiver.findall("intent-filter/action")}
        self.assertIn("android.intent.action.MY_PACKAGE_REPLACED", actions)
        self.assertNotIn("android.permission.SUSPEND_APPS", names)
        self.assertNotIn("android.permission.SCHEDULE_EXACT_ALARM", names)

    def test_recovery_files_are_private_and_commands_are_not_logged(self):
        src = ROOT / "app/src/main/kotlin/io/github/wskeei/swipegap"
        self.assertIn("noBackupFilesDir", (src / "store/SleepRecoveryFile.kt").read_text())
        service = (src / "shizuku/UserService.kt").read_text()
        self.assertNotIn('execCommand(command=$command)', service)
