#!/usr/bin/env python3
# Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
# SPDX-License-Identifier: Apache-2.0
"""Pin the complete release manifest separately from the source Maven tree."""
import hashlib
import json
from pathlib import Path
from types import SimpleNamespace

from bundle import inventory, suffixes, require


def names(with_sdk=False):
    args = SimpleNamespace(tooling=None, know=None, version='2.0.0', sdk=with_sdk)
    return {f"{g.replace('.','/')}/{a}/{v}/{a}-{v}{suffix}"
            for _,g,a,v in inventory(args) for suffix in suffixes(a)}


def read_lock(path, expected):
    content = path.read_bytes()
    require(hashlib.sha256(content).hexdigest() == expected, 'wrong frozen manifest digest')
    info = json.loads(content)
    require(set(info['sha256']) == names() and len(info['sha256']) == 46,
            'expected the exact eleven coordinates and 46 primaries')
    require(not info['sdk'] and info['preview8Checked']==0, 'wrong baseline')
    return info


def check_hashes(info, files, *, expanded=False):
    require(set(files)==names(expanded), 'incorrect primary inventory')
    for name, expected in info['sha256'].items():
        require(files[name]==expected,'frozen file changed: '+name)


def check_repo(info, repo):
    actual = {p.relative_to(repo).as_posix():hashlib.sha256(p.read_bytes()).hexdigest()
              for p in repo.rglob('*') if p.suffix in {'.jar','.pom','.module'}}
    check_hashes(info,actual)


def freeze(folder, lock):
    import tempfile
    from gate import licenses
    from verify import verify
    data = (folder/'manifest.json').read_bytes()
    info = json.loads(data)
    with tempfile.TemporaryDirectory() as tmp:
        verify(folder,Path(tmp))
        licenses(Path(tmp))
        check_repo(info,Path(tmp))
    check_repo(info,folder/'repository')
    require(not info['sdk'] and info['preview8Checked']==0,'wrong baseline')
    with lock.open('xb') as f:
        f.write(data)
    lock.chmod(0o444)
    print(hashlib.sha256(data).hexdigest(),lock.name)


if __name__=='__main__':
    import argparse
    p=argparse.ArgumentParser()
    p.add_argument('folder',type=Path)
    p.add_argument('lock',type=Path)
    a=p.parse_args()
    freeze(a.folder,a.lock)
