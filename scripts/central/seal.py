#!/usr/bin/env python3
# Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
# SPDX-License-Identifier: Apache-2.0
"""Build a local ZIP from detached signatures supplied separately by the release owner."""
import argparse
import hashlib
import json
import re
import shutil
import subprocess
import tempfile
from pathlib import Path
from zipfile import ZipFile
from bundle import require, sdk_helpers
from verify import verify


def check_signed(paths, root, keyring, temp):
    for path in paths:
        file = root/path
        asc = Path(str(file)+'.asc')
        require(asc.read_bytes().startswith(b'-----BEGIN PGP SIGNATURE-----'),asc.name)
        result = subprocess.run(['gpgv','--homedir',temp,'--keyring',keyring,asc,file],
                                capture_output=True)
        require(result.returncode==0, 'unverified signature for '+file.name)


def assemble(folder, signatures, output, keyring, sdk_source):
    require(not output.exists(), 'choose a new output')
    with tempfile.TemporaryDirectory(dir='/tmp') as d:
        temp = Path(d)
        stage = temp/'stage'
        paths = [p.relative_to(stage) for p in verify(folder,stage)]
        for path in paths:
            asc = Path(str(path)+'.asc')
            shutil.copyfile(signatures/asc,stage/asc)
        check_signed(paths,stage,keyring,temp)
        trial = temp/'candidate.zip'
        sdk_helpers(sdk_source)['deterministic_zip'](stage,trial)
        extracted = temp/'extracted'
        with ZipFile(trial) as archive:
            require(sorted(archive.namelist()) == sorted(str(p.relative_to(stage))
                    for p in stage.rglob('*') if p.is_file()),'inventory')
            archive.extractall(extracted)
        for src in stage.rglob('*'):
            if src.is_file():
                require(src.read_bytes()==(extracted/src.relative_to(stage)).read_bytes(),src.name)
        check_signed(paths,extracted,keyring,temp)
        with output.open('xb') as dest:
            dest.write(trial.read_bytes())
        print(len(paths),'verified',hashlib.sha256(output.read_bytes()).hexdigest())


if __name__ == '__main__':
    parser = argparse.ArgumentParser()
    for name in ('folder','signatures','output','keyring'):
        parser.add_argument(name,type=Path)
    parser.add_argument('--sdk-source',type=Path,default=Path.home()/'repos/TotalCross')
    parser.add_argument('--vsix',required=True,type=Path)
    parser.add_argument('--vsix-sha256',required=True)
    parser.add_argument('--frozen',required=True,type=Path)
    parser.add_argument('--frozen-sha256',required=True)
    args = parser.parse_args()
    from gate import check
    from frozen import check_hashes, read_lock
    lock = read_lock(args.frozen,args.frozen_sha256)
    info = json.loads((args.folder/'manifest.json').read_bytes())
    require(len(info['components'])==12 and info['sdk'] and
            'com.totalcross:totalcross-sdk:7.3.1' in info['components'] and
            re.fullmatch('[0-9a-f]{40}',info['tooling']) and
            info['preview8Checked']==0 and
            not any('local' in c for c in info['components']), 'preliminary release blocked')
    require(info['frozenSha256']==args.frozen_sha256,'wrong freeze')
    check_hashes(lock,info['sha256'],expanded=True)
    check(args.folder,args.vsix,args.vsix_sha256,Path(str(args.output)+'.gate.json'))
    assemble(args.folder,args.signatures,args.output,args.keyring.resolve(),args.sdk_source)
