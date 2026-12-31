# Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
# SPDX-License-Identifier: Apache-2.0
"""Run against the freshly built local archive with npm run verify:vsix."""
import json
from pathlib import Path
import subprocess
import tempfile
import unittest
import zipfile


class StableVsixTest(unittest.TestCase):
    def test_rejects_prerelease_metadata(self):
        root = Path(__file__).resolve().parents[1]
        with tempfile.TemporaryDirectory() as tmp, zipfile.ZipFile(root / "totalcross-preview.vsix") as src:
            for key in ("xml", "preview", "__metadata"):
                with self.subTest(key=key):
                    target = Path(tmp) / (key + ".vsix")
                    with zipfile.ZipFile(target, "w") as out:
                        for name in src.namelist():
                            data = src.read(name)
                            if key == "xml" and name == "extension.vsixmanifest":
                                data = data.replace(b"</Properties>", b'<Property Id="Microsoft.VisualStudio.Code.PreRelease" Value="true"/></Properties>')
                            if key != "xml" and name == "extension/package.json":
                                manifest = json.loads(data)
                                manifest[key] = True if key == "preview" else {"isPreReleaseVersion": True}
                                data = json.dumps(manifest).encode()
                            out.writestr(name, data)
                    result = subprocess.run(["node", "tools/verify-vsix.js", target],
                                            cwd=root, capture_output=True, text=True, check=False)
                    self.assertNotEqual(result.returncode, 0)
                    self.assertIn("pre-release metadata", result.stderr)
