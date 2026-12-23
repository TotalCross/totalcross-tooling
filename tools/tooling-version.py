# Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
# SPDX-License-Identifier: Apache-2.0

"""Keep native project metadata usable without running a bootstrap build."""

import argparse
from pathlib import Path
import re

ROOT = Path(__file__).resolve().parents[1]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--write", action="store_true", help="Refresh the checked-in defaults")
    write = parser.parse_args().write
    properties = (ROOT / "tooling-java/gradle.properties").read_text(encoding="utf-8")
    version, = re.findall(r"^toolingVersion=([0-9]+[.][0-9]+[.][0-9]+[-.a-zA-Z0-9]*)$", properties, re.M)
    for file, pattern in [
        ("maven-plugin/pom.xml", r"(<revision>)[^<]+(</revision>)"),
        ("vscode-extension/package.json", r'("totalcross[.]gradlePluginVersion":\s*\{\s*"type":\s*"string",\s*"default":\s*")[^"]+(")'),
    ]:
        path = ROOT / file
        original = path.read_text(encoding="utf-8")
        updated, count = re.subn(pattern, lambda m: m[1] + version + m[2], original)
        if count != 1:
            raise SystemExit(f"Expected exactly one version field in {file}")
        if updated != original:
            if not write:
                raise SystemExit(f"Stale {file}. Run python3 tools/tooling-version.py --write")
            path.write_text(updated, encoding="utf-8")
    print(version)


if __name__ == "__main__":
    main()
