import importlib.util
import json
import unittest
from pathlib import Path

FILE = Path(__file__).resolve().parents[1] / "audit-material-icons.py"
SPEC = importlib.util.spec_from_file_location("audit_material_icons", FILE)
audit = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(audit)


class MaterialIconContractTest(unittest.TestCase):
    def test_original_sources(self):
        audit.verify_checkout(json.loads(audit.MANIFEST.read_text(encoding="utf-8")))

    def test_runtime_core_only(self):
        report = ("SECURITY_DEPENDENCY_SECTION=app-dependencies\n"
                  "releaseRuntimeClasspath - runtime\n"
                  "+--- androidx.compose.material:material-icons-core:1.7.8\n"
                  "|    \\--- androidx.compose.material:material-icons-core-android:1.7.8\n")
        audit.verify_runtime(report + "\ndebugRuntimeClasspath - debug\n+--- " + audit.EXT, "1.7.8")
        with self.assertRaises(ValueError):
            audit.verify_runtime(report + "|    \\--- " + audit.EXT + "-android:1.7.8", "1.7.8")
        with self.assertRaises(ValueError):
            audit.verify_runtime(report.replace("1.7.8\n", "1.7.8 -> 1.8.0\n"), "1.7.8")
        with self.assertRaises(ValueError):
            audit.verify_runtime(report.replace("releaseRuntimeClasspath", "debugRuntimeClasspath"), "1.7.8")


if __name__ == "__main__":
    unittest.main()
