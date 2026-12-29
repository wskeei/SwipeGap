"""Verify the final APK with two read-only Android SDK invocations (no signing keys)."""
import argparse
import os
import re
import subprocess
import sys
import xml.etree.ElementTree as ET

from release_version import parse as parse_release_version

ANDROID = "{http://schemas.android.com/apk/res/android}"
PACKAGE = "io.github.wskeei.swipegap"
DIGEST = re.compile(r"(?:Signer #1|V[0-9]+(?:\.[0-9]+)? Signer:) certificate SHA-256 digest: ([0-9a-fA-F]{64})")


def manual_historical_validation(version_name, env):
    # Trusted workflow outputs, exact historic tag, verification only. No CalVer,
    # automatic/tag-push publication or ordinary main build can opt out of v3.
    if not (env.get("GITHUB_EVENT_NAME") == "workflow_dispatch" and
            env.get("GITHUB_REF") == "refs/heads/main" and
            env.get("RELEASE_PUBLISH") == "false" and env.get("RELEASE_LEGACY") == "true" and
            env.get("RELEASE_TAG") == "v" + version_name):
        return False
    return parse_release_version(version_name)[1] is None


def check_signature(report, expected, historical=False):
    fingerprint = re.sub(r"[\s:]", "", expected)
    if not re.fullmatch(r"[0-9a-fA-F]{64}", fingerprint):
        raise ValueError("Missing or invalid release certificate fingerprint")
    lines = report.splitlines()
    for scheme in ("v2", "v3"):
        prefix = f"Verified using {scheme} scheme "
        values = [line for line in lines if line.startswith(prefix)]
        allowed = [[f"{prefix}(APK Signature Scheme {scheme}): true"]]
        if historical and scheme == "v3":
            allowed.append([f"{prefix}(APK Signature Scheme {scheme}): false"])
        if values not in allowed:
            raise ValueError(f"Expected verified APK Signature Scheme {scheme}")
    if [line for line in lines if line.startswith("Number of signers:")] != ["Number of signers: 1"]:
        raise ValueError("Expected exactly one APK signer")
    digests = [line for line in lines if " certificate SHA-256 digest:" in line]
    match = DIGEST.fullmatch(digests[0]) if len(digests) == 1 else None
    if not match or match[1].lower() != fingerprint.lower():
        raise ValueError("Unexpected APK signer certificate")


def check_manifest(xml, version_name, version_code):
    root = ET.fromstring(xml)
    if root.tag != "manifest" or root.get("package") != PACKAGE:
        raise ValueError("Unexpected APK applicationId")
    if not version_name or root.get(ANDROID + "versionName") != version_name:
        raise ValueError("Unexpected APK versionName")
    if not re.fullmatch(r"[1-9][0-9]*", version_code) or root.get(ANDROID + "versionCode") != version_code:
        raise ValueError("Unexpected APK versionCode")


def verify(apk, signer, analyzer, fingerprint, version_name, version_code):
    # Bind both checks to the signed file. check_output raises on a nonzero exit,
    # including when a tool printed a superficially valid report before failing.
    env = dict(os.environ, LC_ALL="C")
    report = subprocess.check_output([signer, "verify", "--verbose", "--print-certs", apk],
                                     text=True, env=env)
    check_signature(report, fingerprint, manual_historical_validation(version_name, env))
    manifest = subprocess.check_output([analyzer, "manifest", "print", apk], env=env)
    check_manifest(manifest, version_name, version_code)


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    for name in ("apk", "signer", "analyzer", "version_name", "version_code"):
        cli.add_argument(name)
    args = cli.parse_args()
    try:
        verify(args.apk, args.signer, args.analyzer, os.environ.get("RELEASE_CERT_SHA256", ""),
               args.version_name, args.version_code)
    except (ValueError, OSError, ET.ParseError, subprocess.CalledProcessError) as error:
        sys.exit(f"Signed APK verification failed: {error}")
