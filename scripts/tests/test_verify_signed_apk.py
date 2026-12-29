import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import time
import unittest
from unittest import mock
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "scripts"))
import verify_signed_apk as verifier  # noqa: E402


FP = "a1" * 32
SCHEMES = ("Verified using v2 scheme (APK Signature Scheme v2): true\n"
           "Verified using v3 scheme (APK Signature Scheme v3): true\n"
           "Number of signers: 1\n")
DIGEST = "V3.0 Signer: certificate SHA-256 digest: " + FP
XML = ('<manifest xmlns:android="http://schemas.android.com/apk/res/android" '
       'package="io.github.wskeei.swipegap" android:versionName="26.1229.1" android:versionCode="124">'
       '<uses-sdk android:minSdkVersion="26" android:targetSdkVersion="37"/>'
       '<application android:hasCode="false"/></manifest>')


class ValidationTest(unittest.TestCase):
    def test_accepted_sdk_formats(self):
        for label in ("Signer #1", "V3.0 Signer:", "V3.1 Signer:"):
            verifier.check_signature(SCHEMES + DIGEST.replace("V3.0 Signer:", label), ":".join(["A1"] * 32))
        verifier.check_manifest(XML, "26.1229.1", "124")

    def test_reject_unknown_ambiguous_or_unverified_signature(self):
        reports = [SCHEMES, SCHEMES + DIGEST.replace("certificate", "public key"),
                   SCHEMES + DIGEST.replace("V3.0 Signer:", "SourceStamp"),
                   SCHEMES + DIGEST + "\n" + DIGEST, SCHEMES + DIGEST.replace(FP, "ff" * 32),
                   SCHEMES + DIGEST + "0", SCHEMES.replace("signers: 1", "signers: 2") + DIGEST,
                   SCHEMES.replace("true", "false", 1) + DIGEST,
                   SCHEMES.replace("v3): true", "v3): false") + DIGEST,
                   SCHEMES + "Number of signers: 1\n" + DIGEST]
        for report in reports:
            with self.subTest(report=report), self.assertRaises(ValueError):
                verifier.check_signature(report, FP)
        for fingerprint in ("", "ab", "G" * 64):
            with self.assertRaises(ValueError):
                verifier.check_signature(SCHEMES + DIGEST, fingerprint)

    def test_historical_v2_only_is_restricted_to_verified_manual_legacy_tag(self):
        old = dict(GITHUB_EVENT_NAME="workflow_dispatch", GITHUB_REF="refs/heads/main",
                   RELEASE_PUBLISH="false", RELEASE_LEGACY="true", RELEASE_TAG="v4.2.3")
        self.assertTrue(verifier.manual_historical_validation("4.2.3", old))
        for field, val in [("GITHUB_EVENT_NAME", "push"), ("GITHUB_REF", "refs/tags/v4.2.3"),
                           ("RELEASE_PUBLISH", "true"), ("RELEASE_LEGACY", "false"),
                           ("RELEASE_TAG", "v4.2.2")]:
            self.assertFalse(verifier.manual_historical_validation("4.2.3", dict(old, **{field: val})))
        self.assertFalse(verifier.manual_historical_validation("26.1229.1", dict(old, RELEASE_TAG="v26.1229.1")))
        v2 = SCHEMES.replace("v3): true", "v3): false") + DIGEST.replace("V3.0 Signer:", "V2 Signer:")
        verifier.check_signature(v2, FP, historical=True)
        with self.assertRaises(ValueError):
            verifier.check_signature(v2, FP)
        for bad in [v2.replace("v2): true", "v2): false"), v2.replace("v3): false", "v3): unknown"),
                    v2 + "\n" + DIGEST, v2.replace(FP, "0" * 64)]:
            with self.assertRaises(ValueError):
                verifier.check_signature(bad, FP, historical=True)

    def test_manifest_is_namespace_and_value_sensitive(self):
        for xml in (XML.replace("wskeei", "other"), XML.replace("26.1229.1", "26.1229.2"),
                    XML.replace('"124"', '"125"'), XML.replace("android:versionCode", "versionCode"),
                    XML.replace("android:versionName", "versionName"),
                    XML.replace("android:versionCode", 'android:versionCode="125" android:versionCode'),
                    "<bad", "<other/>"):
            with self.subTest(xml=xml), self.assertRaises((ValueError, ET.ParseError)):
                verifier.check_manifest(xml, "26.1229.1", "124")

    @mock.patch.object(verifier.subprocess, "check_output")
    def test_each_tool_runs_once_on_the_same_signed_file(self, cmd):
        cmd.side_effect = [SCHEMES + DIGEST, XML.encode()]
        verifier.verify("signed.apk", "signer", "analyzer", FP, "26.1229.1", "124")
        self.assertEqual([c.args[0] for c in cmd.call_args_list], [
            ["signer", "verify", "--verbose", "--print-certs", "signed.apk"],
            ["analyzer", "manifest", "print", "signed.apk"]])

    @mock.patch.object(verifier.subprocess, "check_output")
    def test_valid_stdout_with_nonzero_exit_is_rejected(self, cmd):
        for outputs in ([subprocess.CalledProcessError(1, "signer", output=SCHEMES + DIGEST)],
                        [SCHEMES + DIGEST, subprocess.CalledProcessError(1, "analyzer", output=XML)]):
            cmd.side_effect = outputs
            with self.assertRaises(subprocess.CalledProcessError):
                verifier.verify("signed.apk", "signer", "analyzer", FP, "26.1229.1", "124")


def exercise_sdk():
    if os.environ.get("SWIPEGAP_TEST_SIGNED_APK_SDK") == "1":
        return True
    if os.environ.get("GITHUB_EVENT_NAME") != "pull_request":
        return False
    pr = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_text())["pull_request"]
    paths = (".github/workflows/release.yml", "scripts/verify_signed_apk.py",
             "scripts/tests/test_verify_signed_apk.py")
    result = subprocess.run(["git", "diff", "--quiet", pr["base"]["sha"], pr["head"]["sha"], "--", *paths],
                            cwd=ROOT)
    return result.returncode != 0  # missing history? run the integration test


class AndroidSdkContractTest(unittest.TestCase):
    def test_disposable_signed_apk(self):
        if not exercise_sdk():
            self.skipTest("SDK fixture runs on release-tool PRs or with SWIPEGAP_TEST_SIGNED_APK_SDK=1")
        sdk = Path(os.environ["ANDROID_HOME"])
        tool = max((p for p in (sdk / "build-tools").iterdir() if p.name.replace(".", "").isdigit()),
                   key=lambda p: tuple(map(int, p.name.split("."))))
        platform = max((p for p in (sdk / "platforms").glob("android-*/android.jar")
                        if p.parent.name.removeprefix("android-").isdigit()),
                       key=lambda p: int(p.parent.name.removeprefix("android-")))
        analyzer = shutil.which("apkanalyzer") or str(sdk / "cmdline-tools/latest/bin/apkanalyzer")
        with tempfile.TemporaryDirectory() as tmp:
            dest = Path(tmp)
            def run(*args):
                return subprocess.check_output([str(arg) for arg in args], cwd=tmp, stderr=subprocess.STDOUT)
            (dest / "AndroidManifest.xml").write_text(XML)
            run(tool / "aapt2", "link", "-o", "unsigned.apk", "-I", platform, "--manifest", "AndroidManifest.xml")
            run("keytool", "-genkeypair", "-keystore", "ephemeral.jks", "-alias", "smoke", "-keyalg", "RSA",
                "-validity", "2", "-dname", "CN=DisposableFixture", "-storepass", "android", "-keypass", "android")
            cert = run("keytool", "-exportcert", "-keystore", "ephemeral.jks", "-alias", "smoke", "-storepass", "android")
            run(tool / "apksigner", "sign", "--ks", "ephemeral.jks", "--ks-pass", "pass:android",
                "--out", "signed.apk", "unsigned.apk")
            signed = str(dest / "signed.apk")
            started = time.monotonic()
            verifier.verify(signed, str(tool / "apksigner"), analyzer, hashlib.sha256(cert).hexdigest(), "26.1229.1", "124")
            print(f"Verified disposable SDK fixture in {time.monotonic() - started:.2f}s (2 SDK commands)")
            run(tool / "apksigner", "sign", "--v3-signing-enabled", "false", "--ks", "ephemeral.jks",
                "--ks-pass", "pass:android", "--out", "v2-only.apk", "unsigned.apk")
            v2_report = run(tool / "apksigner", "verify", "--verbose", "--print-certs", "v2-only.apk").decode()
            verifier.check_signature(v2_report, hashlib.sha256(cert).hexdigest(), historical=True)
            with self.assertRaises(ValueError):
                verifier.check_signature(v2_report, hashlib.sha256(cert).hexdigest())
            with self.assertRaises(subprocess.CalledProcessError):
                verifier.verify(str(dest / "unsigned.apk"), str(tool / "apksigner"), analyzer,
                                hashlib.sha256(cert).hexdigest(), "26.1229.1", "124")


if __name__ == "__main__":
    unittest.main()
