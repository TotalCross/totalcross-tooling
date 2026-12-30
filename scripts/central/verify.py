#!/usr/bin/env python3
# Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
# SPDX-License-Identifier: Apache-2.0
"""Verify a local handoff, optionally exercising throwaway signing outside it."""
import argparse
import hashlib
import json
import subprocess
import tempfile
from pathlib import Path
from zipfile import ZipFile
from bundle import require, suffixes, HASHES


def verify(folder, target):
    info = json.loads((folder/'manifest.json').read_bytes())
    archive = folder/'central-preliminary.zip'
    require(hashlib.sha256(archive.read_bytes()).hexdigest() == info['bundle'], 'bundle digest')
    names = set()
    for gav in info['components']:
        g,a,v = gav.split(':')
        for s in suffixes(a):
            names.add(f"{g.replace('.','/')}/{a}/{v}/{a}-{v}{s}")
    require(names == set(info['sha256']), 'manifest inventory')
    with ZipFile(archive) as z:
        require(sorted(z.namelist()) == sorted(n+s for n in names for s in
                ['', *['.'+h for h in HASHES]]), 'extra or missing files')
        for n in sorted(names):
            require('..' not in Path(n).parts and not Path(n).is_absolute(), n)
            data = z.read(n)
            require(hashlib.sha256(data).hexdigest() == info['sha256'][n],n)
            for h in HASHES:
                require(hashlib.new(h,data).hexdigest().encode() == z.read(n+'.'+h),n)
        z.extractall(target)
    print(f'{len(names)} primary files, {len(names)*len(HASHES)} checksums verified')
    return sorted(target/n for n in names)


def rehearsal(paths, temp, folder, sdk_source):
    signer, verifier = temp/'sign', temp/'check'
    for home in (signer,verifier):
        home.mkdir(mode=0o700)

    def gpg(home, *args, data=None, check=True):
        return subprocess.run(['gpg','--no-options','--homedir',home,'--batch',
                               '--no-auto-key-retrieve','--pinentry-mode','loopback',*args],
                              input=data,check=check,capture_output=True)
    try:
        gpg(signer,'--passphrase','','--quick-generate-key','Local QA only','ed25519','sign','1d')
        gpg(verifier,'--import',data=gpg(signer,'--export').stdout)
        for path in paths:
            gpg(signer,'--armor','--detach-sign',path)
            gpg(verifier,'--verify',str(path)+'.asc',path)
        bad = gpg(verifier,'--verify',str(paths[0])+'.asc',paths[1],check=False)
        require(bad.returncode != 0, 'wrong file accepted')
        from seal import assemble
        keyring = temp/'test.gpg'
        keyring.write_bytes(gpg(signer,'--export').stdout)
        assemble(folder,temp/'repository',temp/'test.zip',keyring,sdk_source)
        print(f'{len(paths)} disposable signatures passed. Wrong input rejected. No release signature.')
    finally:
        for home in (signer,verifier):
            subprocess.run(['gpgconf','--homedir',home,'--kill','all'],check=True)


if __name__ == '__main__':
    p = argparse.ArgumentParser()
    p.add_argument('folder',type=Path)
    p.add_argument('--rehearse',action='store_true')
    p.add_argument('--sdk-source',type=Path,default=Path.home()/'repos/TotalCross')
    args = p.parse_args()
    with tempfile.TemporaryDirectory(dir='/tmp') as d:
        temp = Path(d)
        paths = verify(args.folder,temp/'repository')
        if args.rehearse:
            rehearsal(paths,temp,args.folder,args.sdk_source)
