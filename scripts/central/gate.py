#!/usr/bin/env python3
# Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
# SPDX-License-Identifier: Apache-2.0
"""Read the companion directly from a pinned VSIX. Never construct or patch a VSIX."""
import argparse
import hashlib
import json
import tempfile
from pathlib import Path
from zipfile import ZipFile
from bundle import MODULES, VERSION, BASE, require
from verify import verify

ROOT = Path(__file__).resolve().parents[2]
ENTRY = 'extension/companion/totalcross-tooling.jar'
CLI = f'com/totalcross/tooling/tooling-cli/{VERSION}/tooling-cli-{VERSION}-all.jar'


def digest(data):
    return hashlib.sha256(data).hexdigest()


def licenses(repo):
    records = {}
    for a in MODULES + ['totalcross-maven-plugin','totalcross-gradle-plugin']:
        group = BASE+'.tooling' if a in MODULES else BASE
        source = ROOT if a in MODULES else ROOT/a.removeprefix('totalcross-')
        for classifier in (['','-all'] if a == 'tooling-cli' else ['']):
            name = f'{a}-{VERSION}{classifier}.jar'
            path = repo/group.replace('.','/')/a/VERSION/name
            record = {'sha256':digest(path.read_bytes())}
            with ZipFile(path) as jar:
                for kind in ('LICENSE','NOTICE'):
                    entry = 'META-INF/'+kind
                    expected = (source/kind).read_bytes()
                    require(expected.strip() and jar.namelist().count(entry)==1 and
                            jar.read(entry)==expected, f'{name}: missing or incorrect {entry}')
                    record[kind] = digest(expected)
            records[name] = record
    require(len(records)==9,'expected nine binaries')
    return records


def inspect(repo, vsix, expected, report):
    report['cliSha256'] = digest((repo/CLI).read_bytes())
    report['licenses'] = licenses(repo)
    require(vsix and vsix.is_file(), 'definitive VSIX missing')
    report['vsixSha256'] = digest(vsix.read_bytes())
    with ZipFile(vsix) as archive:
        require(archive.namelist().count(ENTRY)==1,'missing or duplicate companion')
        report['companionSha256'] = digest(archive.read(ENTRY))
        require(report['cliSha256']==report['companionSha256'],'companion mismatch')
        require(report['vsixSha256']==expected, 'missing or incorrect approved VSIX hash')
        manifest = json.loads(archive.read('extension/package.json'))
        require((manifest['publisher'],manifest['name'])==('TotalCross','vscode-totalcross'),
                'unexpected extension')
        sidecar = ENTRY.removesuffix('.jar')+'.sha256'
        require(archive.namelist().count(sidecar)==1 and
                archive.read(sidecar).decode().split()[0]==report['cliSha256'],
                'companion checksum mismatch')
        report['version'] = manifest['version']


def check(folder, vsix, expected, output):
    report = {'status':'blocked'}
    with output.open('x') as log:
        try:
            with tempfile.TemporaryDirectory() as tmp:
                verify(folder,Path(tmp))
                inspect(Path(tmp),vsix,expected,report)
                report['bundleSha256'] = digest((folder/'central-preliminary.zip').read_bytes())
                report['status'] = 'matched'
        except Exception as exc:
            report['reason'] = str(exc)
            raise
        finally:
            json.dump(report,log,indent=2,sort_keys=True)
            log.write('\n')


if __name__=='__main__':
    p = argparse.ArgumentParser()
    p.add_argument('folder',type=Path)
    p.add_argument('output',type=Path)
    p.add_argument('--vsix',type=Path)
    p.add_argument('--vsix-sha256')
    args = p.parse_args()
    check(args.folder,args.vsix,args.vsix_sha256,args.output)
