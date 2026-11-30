#!/usr/bin/env python3
"""Build SpreeCore-2.1.5.jar from the supplied SpreeCore-2.1.4.jar.

This is a binary-compatible patch build because the checked-in main branch
still predates the deployed 2.0.8+ bytecode. Does not download anything.
Requires Java 21 with javac.
"""
from pathlib import Path
import argparse
import hashlib
import subprocess
import tempfile
import zipfile

REPO = Path(__file__).resolve().parents[1]
SOURCE = REPO / "src/main/java/dev/howluma/spreecore/expansion"
PATCHER = REPO / "tools/SpreePatch215.java"

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base", type=Path, required=True, help="SpreeCore-2.1.4.jar")
    parser.add_argument("--out", type=Path, default=Path("SpreeCore-2.1.5.jar"))
    args = parser.parse_args()
    sources = sorted(SOURCE.glob("*.java"))
    if not sources or not PATCHER.is_file():
        raise RuntimeError("Missing expansion source or native patcher")

    with tempfile.TemporaryDirectory(prefix="spree215-") as temp:
        tmp = Path(temp)
        classes = tmp / "classes"
        classes.mkdir()
        subprocess.run(
            ["javac", "-encoding", "UTF-8", "-d", str(classes), *map(str, sources)],
            check=True
        )
        subprocess.run(
            ["javac", "--add-exports=java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED",
             "-d", str(tmp), str(PATCHER)], check=True
        )
        replacements = {
            f"dev/howluma/spreecore/expansion/{path.name}": path.read_bytes()
            for path in (classes / "dev/howluma/spreecore/expansion").glob("*.class")
        }
        with zipfile.ZipFile(args.base) as original:
            for name in ("FinalLegendaries1868", "LegendaryFrameStyles", "LegendaryNamePalette"):
                path = f"dev/howluma/spreecore/{name}.class"
                before = tmp / f"{name}.class"
                after = tmp / "patched" / f"{name}.class"
                before.write_bytes(original.read(path))
                subprocess.run(
                    ["java", "--add-exports=java.base/jdk.internal.org.objectweb.asm=ALL-UNNAMED",
                     "-cp", str(tmp), "SpreePatch215", str(before), str(after)],
                    check=True
                )
                replacements[path] = after.read_bytes()
            args.out.parent.mkdir(parents=True, exist_ok=True)
            with zipfile.ZipFile(args.out, "w", zipfile.ZIP_DEFLATED, compresslevel=6) as output:
                copied = set()
                for entry in original.infolist():
                    copied.add(entry.filename)
                    data = replacements.get(entry.filename, original.read(entry.filename))
                    if entry.filename == "plugin.yml":
                        assert b"version: 2.1.4" in data
                        data = data.replace(b"version: 2.1.4", b"version: 2.1.5")
                    output.writestr(entry, data)
                for path, content in replacements.items():
                    if path not in copied:
                        output.writestr(path, content)

        with zipfile.ZipFile(args.base) as old, zipfile.ZipFile(args.out) as new:
            assert new.testzip() is None
            assert len(new.namelist()) == len(set(new.namelist()))
            for path in old.namelist():
                if path not in replacements and path != "plugin.yml":
                    assert old.read(path) == new.read(path), f"Unexpected change: {path}"
    print(args.out, hashlib.sha256(args.out.read_bytes()).hexdigest())

if __name__ == "__main__":
    main()
