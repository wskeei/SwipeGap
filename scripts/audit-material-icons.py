#!/usr/bin/env python3
"""Check vendored AndroidX source provenance; optional offline Maven archive and Gradle checks."""
import argparse
import hashlib
import json
import re
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = ROOT / "third_party/androidx-material-icons/upstream.json"
SRC = ROOT / "app/src/main/kotlin"
PREFIX = "androidx.compose.material.icons."
EXT = "androidx.compose.material:material-icons-extended"
CORE = "androidx.compose.material:material-icons-core"


def sha(data):
    return hashlib.sha256(data).hexdigest()


def require(ok, message):
    if not ok:
        raise ValueError(message)


def verify_checkout(manifest):
    expected = set()
    for name, row in manifest["icons"].items():
        require(name.startswith(PREFIX) and all(x.isidentifier() for x in name.split(".")), name)
        require(row["artifact"] in {"extended", "core"}, name)
        p = SRC / (name.replace(".", "/") + ".kt")
        if row["artifact"] == "core":
            require(not p.exists(), "core icon must not be vendored: " + name)
        else:
            expected.add(p)
            require(p.is_file() and sha(p.read_bytes()) == row["sha256"], "source drift: " + name)
    actual = set((SRC / "androidx/compose/material/icons").rglob("*.kt"))
    require(actual == expected, "extra/missing vendored AndroidX file")


def verify_jars(manifest, directory):
    for artifact, digest in manifest["sha256"].items():
        name = f"material-icons-{artifact}-android-{manifest['version']}-sources.jar"
        jar = directory / name
        require(sha(jar.read_bytes()) == digest, "incorrect upstream archive: " + name)
        with zipfile.ZipFile(jar) as z:
            entries = set(z.namelist())
            for icon, row in manifest["icons"].items():
                entry = "commonMain/" + icon.replace(".", "/") + ".kt"
                require((entry in entries) == (row["artifact"] == artifact), "origin mismatch: " + icon)
                if entry in entries:
                    require(sha(z.read(entry)) == row["sha256"], "upstream bytes differ: " + icon)


def verify_runtime(text, version):
    sections = re.split(r"^SECURITY_DEPENDENCY_SECTION=([-\w]+)\s*$", text, flags=re.M)
    index = {name: block for name, block in zip(sections[1::2], sections[2::2])}
    block = index.get("app-dependencies", "")
    # Each dependency tree line starts with a Gradle tree marker, not whitespace.
    lines = block.splitlines()
    start = next((i for i, l in enumerate(lines) if re.fullmatch(r"releaseRuntimeClasspath(?: -.*)?", l)), None)
    require(start is not None, "missing :app releaseRuntimeClasspath")
    graph = []
    for line in lines[start + 1:]:
        if not line.strip():
            if graph:
                break
            continue
        if not re.match(r"^(?:[|+\x5c ]|---)", line):
            break
        graph.append(line)
    require(graph, "empty :app releaseRuntimeClasspath")
    graph = "\n".join(graph)
    require(" FAILED" not in graph, "unresolved release runtime dependency")
    require(EXT not in graph, "material-icons-extended reintroduced (possibly transitively)")
    selected = re.findall(re.escape(CORE) + r"(?:-android)?:([^\s]+)(?: -> ([^\s]+))?", graph)
    require(bool(selected) and all((resolved or requested) == version for requested, resolved in selected),
            f"expected resolved material-icons-core {version}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--jars", type=Path, help="directory containing the two official source jars")
    parser.add_argument("--runtime-report", type=Path, help="existing security-dependencies.txt report")
    args = parser.parse_args()
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    verify_checkout(manifest)
    if args.jars:
        verify_jars(manifest, args.jars)
    if args.runtime_report:
        verify_runtime(args.runtime_report.read_text(encoding="utf-8"), manifest["version"])
    print("AndroidX icon checks passed.")


if __name__ == "__main__":
    main()
