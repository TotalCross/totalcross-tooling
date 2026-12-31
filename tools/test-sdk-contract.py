# Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
# SPDX-License-Identifier: Apache-2.0
"""Probe the assembled CLI against disposable incompatible copies. Never launch an application."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
from zipfile import ZipFile

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('cli', type=Path)
parser.add_argument('sdk', type=Path)
parser.add_argument('work', type=Path)
args = parser.parse_args()
if not __debug__:
    raise SystemExit('Run with assertions enabled')
root = args.work.resolve()
root.mkdir(mode=0o700)
pin = 'ebda1853b99d9fd9a240d35af4189f8f032f2a870b8496be4c4d9e4c8cee8241'
assert hashlib.sha256(args.sdk.read_bytes()).hexdigest() == pin
result = {}


def reject(label, marker, filename=None, before=None, after=None):
    path = root / 'totalcross-sdk.jar'
    if label == 'corrupt':
        path.write_bytes(b'not a JAR')
    elif label == 'other':
        with ZipFile(path, 'w') as out:
            out.writestr('unrelated', 'test')
    else:
        with ZipFile(args.sdk) as source, ZipFile(path, 'w') as out:
            assert filename in source.namelist()
            for entry in source.infolist():
                data = source.read(entry)
                if entry.filename == filename:
                    if before is None:
                        continue
                    assert before in data
                    data = data.replace(before, after)
                out.writestr(entry, data)
    proc = subprocess.run(['java', '-Djava.awt.headless=true', '-Dapple.awt.UIElement=true',
                           '-jar', args.cli.resolve(), 'preview', '--once', '--offline',
                           '--project', root, '--main', 'demo.App', '--classpath', path],
                          cwd=root, text=True, capture_output=True, timeout=30)
    assert proc.returncode and marker in proc.stderr and '"event":"started"' not in proc.stdout, proc.stderr
    result[label] = marker


reject('corrupt', 'Unreadable runtime JAR')
reject('other', 'No TotalCross SDK found')
reject('missingClass', 'tc.preview.PreviewFrameSink', 'tc/preview/PreviewFrameSink.class')
reject('wrongMethod', 'tc.preview.PreviewSession.resize', 'tc/preview/PreviewSession.class', b'resize', b'resizX')
reject('oldMetadata', '7.3.0 or later', 'META-INF/maven/com.totalcross/totalcross-sdk/pom.xml', b'7.3.1', b'7.2.2')
print(json.dumps(result, indent=2))
