# Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
# SPDX-License-Identifier: Apache-2.0
"""Offline contract checks. Use PREVIEW_SDK_JAR with a real JAR and run after npm run compile."""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest
import zipfile

POM = "META-INF/maven/com.totalcross/totalcross-sdk/pom.xml"
SESSION = "tc/preview/PreviewSession.class"
OUT = Path(__file__).resolve().parents[1] / "out"


def fixture(original, target, version, *, missing=False, wrong=False, group="com.totalcross"):
    """Create a test double in a fresh file. Never install it or change the original."""
    with zipfile.ZipFile(original) as source, zipfile.ZipFile(target, "x", zipfile.ZIP_DEFLATED) as dest:
        for name in source.namelist():
            if name in (POM, POM[:-3] + "properties") or (missing and name == SESSION):
                continue
            data = source.read(name)
            if name == SESSION and wrong:
                # Change the key method descriptor from int/boolean/int to int/boolean/long.
                if data.count(b"(IZI)V") != 1:
                    raise ValueError("Expected the original keyboard descriptor")
                data = data.replace(b"(IZI)V", b"(IZJ)V")
            dest.writestr(name, data)
        dest.writestr(POM, f"<project><groupId>{group}</groupId><artifactId>totalcross-sdk</artifactId>"
                           f"<version>{version}</version></project>")
        dest.writestr("META-INF/preview-test-fixture", "Synthetic contract test only")


@unittest.skipUnless(os.environ.get("PREVIEW_SDK_JAR"), "Set PREVIEW_SDK_JAR to a local 7.3.x SDK")
class PreviewSdkTest(unittest.TestCase):
    def setUp(self):
        self.sdk = Path(os.environ["PREVIEW_SDK_JAR"]).resolve(strict=True)
        temp = tempfile.TemporaryDirectory(prefix="preview sdk ")
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)

    def probe(self, *files, error=None):
        result = subprocess.run(["java", "-Djava.awt.headless=true", "-cp", str(OUT), "PreviewSdkProbe"],
                                input="\0".join(map(str, files)).encode(), capture_output=True, timeout=15)
        if error:
            self.assertNotEqual(result.returncode, 0)
            self.assertIn(error, result.stderr.decode())
        else:
            self.assertEqual(result.returncode, 0, result.stderr)
        return result.stdout.decode()

    def test_compatible_releases_and_development(self):
        self.probe(self.sdk)
        for version in ("7.3.2", "7.4.0", "7.10.0-SNAPSHOT", "8.0.0-RC1"):
            target = self.root / f"arbitrary {version}.jar"
            fixture(self.sdk, target, version)
            self.assertEqual(self.probe(target, target), f"{version}\n{target}")

    def test_version_identity_and_api(self):
        cases = [
            ("7.2.99", {}, "too old"),
            ("7.3", {}, "Invalid SDK version"),
            ("7.3.2", {"group": "other"}, "Expected com.totalcross"),
            ("7.3.2", {"missing": True}, "PreviewSession"),
            ("7.3.2", {"wrong": True}, "PreviewSession.key"),
        ]
        for index, (version, options, message) in enumerate(cases):
            with self.subTest(version=version, options=options):
                target = self.root / f"fixture-{index}.jar"
                fixture(self.sdk, target, version, **options)
                self.probe(target, error=message)

    def test_conflicting_sdk_and_shadowed_classes(self):
        target = self.root / "local.jar"
        fixture(self.sdk, target, "7.3.2")
        self.probe(self.sdk, target, error="Conflicting TotalCross SDK")
        shadow = self.root / SESSION
        shadow.parent.mkdir(parents=True)
        shadow.touch()
        self.probe(self.root, self.sdk, error="shadow the SDK")

    def test_unrelated_and_corrupt_jar(self):
        target = self.root / "totalcross-sdk-7.4.0.jar"
        with zipfile.ZipFile(target, "x") as jar:
            jar.writestr("example.txt", "foreign")
        self.probe(target, error="No TotalCross SDK")
        target.write_bytes(target.read_bytes()[:30])
        self.probe(target, error="Unreadable runtime JAR")


if __name__ == "__main__":
    unittest.main()
