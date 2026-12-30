#!/usr/bin/env python3
# Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
# SPDX-License-Identifier: Apache-2.0
"""Offline Maven layout. No remote publication or access to the default GPG home."""
import argparse
import hashlib
import json
import re
import runpy
import sys
import shutil
import subprocess
import tempfile
import xml.etree.ElementTree as ET
from pathlib import Path
from zipfile import ZipFile

SDK_COMMIT = '0f98ce508d793de18b2c3d601d214ac1a3f2d6b0'
VERSION = '3.0.0'
MODULES = 'tooling-core tooling-protocol tooling-project-conversion tooling-cli preview-host preview-worker'.split()
BASE = 'com.totalcross'
KC = 'KnowCodeXML'
HASHES = ('md5', 'sha1', 'sha256', 'sha512')
REFERENCE_SDK = 'c742dfb2093c57a99ca3adc126077883d98b71809acdad4e7f920c2a0fa08bc6'


def require(ok, message):
    if not ok:
        raise ValueError(message)


def sdk_helpers(repo):
    with tempfile.TemporaryDirectory() as folder:
        for name in ['prepare-maven-central-bundle.py', 'provenance/build_identity.py',
                     'provenance/artifact_identity.py']:
            target = Path(folder, name)
            target.parent.mkdir(exist_ok=True)
            target.write_bytes(subprocess.check_output(
                ['git', '-C', repo, 'show', SDK_COMMIT + ':scripts/' + name]))
        sys.path.insert(0, folder)
        return runpy.run_path(str(Path(folder, 'prepare-maven-central-bundle.py')))


def inventory(args):
    for a in MODULES:
        yield args.tooling, BASE+'.tooling', a, VERSION
    for a in ['totalcross-gradle-plugin', 'totalcross-maven-plugin']:
        yield args.tooling, BASE, a, VERSION
    for kind in ['application', 'library']:
        group = BASE + '.' + kind
        yield args.tooling, group, group+'.gradle.plugin', VERSION
    yield args.know, BASE+'.knowcode', KC, args.version
    if args.sdk:
        yield args.sdk, BASE, 'totalcross-sdk', '7.3.1'


def suffixes(a):
    yield '.pom'
    if a.endswith('.gradle.plugin'):
        return
    yield from ['.jar', '-sources.jar', '-javadoc.jar']
    if a == 'tooling-cli':
        yield '-all.jar'
    if a in MODULES or a == 'totalcross-gradle-plugin':
        yield '.module'


def prepare_pom(path, a):
    content = path.read_text()
    if a in MODULES and '<connection>' not in content:
        scm = 'github.com/TotalCross/totalcross-tooling.git'
        content = content.replace('<scm>', f'''<scm>
    <connection>scm:git:https://{scm}</connection>
    <developerConnection>scm:git:ssh://git@{scm}</developerConnection>''')
    if a == 'totalcross-maven-plugin':
        # The releaseMode and Invoker profiles are local build configuration.
        content = re.sub(r'(?s)<profiles>.*?</profiles>', '', content)
        content = re.sub(r'\s*<tooling.repository>.*?</tooling.repository>', '', content)
    path.write_text(content)


def validate_pom(path, g, a, v):
    root = ET.parse(path).getroot()
    for node in root.iter():
        node.tag = node.tag.split('}')[-1]
    require(not any(root.find('.//'+t) is not None for t in
                    ('repositories', 'pluginRepositories', 'parent', 'systemPath')), path)
    for tag in ['name', 'description', 'url', 'licenses/license/name', 'licenses/license/url',
                'developers/developer/name', 'scm/url', 'scm/connection', 'scm/developerConnection']:
        require((root.findtext(tag) or '').strip(), (path, tag))
    def gav(node):
        values = []
        for tag in ['groupId', 'artifactId', 'version']:
            value = node.findtext(tag, '')
            if value.startswith('$'+'{'):
                value = root.findtext('properties/'+value[2:-1], '')
            require(re.fullmatch(r'[\w.-]+', value), (path, tag))
            values.append(value)
        return ':'.join(values)
    require(gav(root) == ':'.join((g,a,v)), path)
    deps = [(gav(n), n.findtext('scope','compile'), n.findtext('classifier',''))
            for n in root.findall('dependencies/dependency')]
    if a.endswith('.gradle.plugin'):
        require(root.findtext('packaging') == 'pom' and
                deps == [(BASE+':totalcross-gradle-plugin:'+v, 'compile', '')], path)
    if a == KC:
        require(root.findtext('properties/totalcross.version')=='7.3.0',path)
        require([d for d in deps if d[1] != 'test'] ==
                [(BASE+':totalcross-sdk:7.3.0', 'provided', '')], path)
    if a == 'totalcross-maven-plugin':
        require(root.findtext('packaging') == 'maven-plugin' and
                (BASE+'.tooling:tooling-cli:'+v, 'compile', 'all') in deps, path)
    return deps


def validate_gradle(path, g, a, v, deps):
    data = json.loads(path.read_bytes())
    require([data['component'][k] for k in ['group','module','version']] == [g,a,v], path)
    files = set()
    links = set()
    for variant in data['variants']:
        for d in variant.get('dependencies', []):
            links.add(':'.join([d['group'],d['module'],d['version']['requires']]))
        for f in variant.get('files', []):
            name = f['name']
            require(name == f['url'] == Path(name).name, path)
            body = (path.parent/name).read_bytes()
            require(f['size'] == len(body) and all(hashlib.new(h,body).hexdigest() == f[h]
                    for h in HASHES), name)
            files.add(name)
    require(links == {d[0] for d in deps}, (path,links))
    require(files == {a+'-'+v+s for s in ['.jar','-sources.jar','-javadoc.jar']}, files)


def scan(body, name):
    require(not re.search(rb'/(Users|home)/[a-zA-Z0-9_.-]+/|/private/(var|tmp)/|'
                          rb'-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----|'
                          rb'(?:ghp_|github_pat_|AKIA)[a-zA-Z0-9_]{16,}|https?://[^/\s:]+:[^/\s]+@', body), name)


def inspect_jar(path, a, helpers):
    helpers['assert_jar'](path)
    for kind in ('sources','javadoc'):
        if path.name.endswith('-'+kind+'.jar'):
            helpers['validate_classifier_contents'](kind, path)
    with ZipFile(path) as z:
        names = z.namelist()
        require(len(set(names)) == len(names), path)
        for name in names:
            require(not name.startswith('/') and '..' not in Path(name).parts and
                    not name.lower().endswith(('.jks','.p12','.key','.pem','.keystore')), name)
            scan(z.read(name), (path,name))
        if path.name.endswith(('-sources.jar','-javadoc.jar')):
            return
        majors = {int.from_bytes(z.read(n)[6:8],'big') for n in names if n.endswith('.class')}
        if a == KC:
            require(majors == {52} and not any(n.startswith('totalcross/') for n in names), path)
            require([n for n in names if n.lower().endswith('.tcz')] == ['KnowCodeXMLLib.tcz'], path)
            require(b'TotalCross-Min-SDK-Version: 7.3.0' in z.read('META-INF/MANIFEST.MF'), path)
            return hashlib.sha256(z.read('KnowCodeXMLLib.tcz')).hexdigest()
        if a != 'totalcross-sdk':
            require(majors == {61}, (path, majors))


def main():
    p = argparse.ArgumentParser()
    for k in ('tooling','know','out'):
        p.add_argument(k, type=Path)
    p.add_argument('--sdk-source', type=Path, default=Path.home()/'repos/TotalCross')
    p.add_argument('--sdk', type=Path)
    p.add_argument('--sdk-commit')
    p.add_argument('--version', choices=['2.0.0'], default='2.0.0')
    p.add_argument('--know-commit', required=True)
    p.add_argument('--tooling-commit')
    p.add_argument('--frozen', type=Path)
    p.add_argument('--frozen-sha256')
    p.add_argument('--final',action='store_true')
    p.add_argument('--vsix',type=Path)
    p.add_argument('--vsix-sha256')
    args = p.parse_args()
    from frozen import read_lock, check_hashes, check_repo
    from gate import licenses, check
    require(args.tooling_commit, 'specify exact tooling revision')
    require(bool(args.sdk)==bool(args.sdk_commit),'pair SDK with its commit')
    require(args.final or not (args.vsix or args.vsix_sha256),'use --final for extension verification')
    if args.sdk:
        require(args.frozen and args.frozen_sha256,'adding SDK requires a frozen manifest and trusted digest')
        lock = read_lock(args.frozen,args.frozen_sha256)
        require(args.tooling.resolve()==args.know.resolve(),'use a single frozen repository')
        require((args.tooling_commit,args.know_commit)==(lock['tooling'],lock['know']),'source revision drift')
        check_repo(lock,args.tooling)
    for commit in [args.know_commit, args.tooling_commit] + (
            [args.sdk_commit] if args.sdk else []):
        require(commit and re.fullmatch('[0-9a-f]{40}', commit), 'full source commit required')
    args.out.mkdir()
    helpers = sdk_helpers(args.sdk_source)
    stage = args.out/'stage'
    files, components = {}, {}
    for repo,g,a,v in inventory(args):
        base = Path(g.replace('.','/'),a,v)
        (stage/base).mkdir(parents=True)
        for suffix in suffixes(a):
            rel = base/(a+'-'+v+suffix)
            path = stage/rel
            require(str(rel) not in files, rel)
            shutil.copyfile(repo/rel, path)
            if suffix == '.pom':
                if not args.sdk:
                    prepare_pom(path,a)
                deps = validate_pom(path,g,a,v)
                components[f'{g}:{a}:{v}'] = deps
            if suffix == '.module':
                validate_gradle(path,g,a,v,deps)
            if suffix.endswith('.jar'):
                tcz = inspect_jar(path,a,helpers)
                if tcz:
                    kc_hash = tcz
                if suffix == '-all.jar':
                    companion = helpers['digest'](path,'sha256')
                if a=='totalcross-sdk' and suffix=='.jar':
                    require(helpers['manifest_source_commit'](path)==args.sdk_commit,'SDK commit mismatch')
                    with ZipFile(path) as z:
                        embedded = z.read('META-INF/maven/com.totalcross/totalcross-sdk/pom.xml')
                        require(embedded==(path.with_suffix('.pom')).read_bytes(),'SDK POM mismatch')
            else:
                scan(path.read_bytes(), rel)
                require(not re.search(rb'SNAPSHOT|file:/|maven.totalcross.com|<password>',path.read_bytes(),re.I),rel)
            files[str(rel)] = helpers['digest'](path,'sha256')
            for h in HASHES:
                Path(str(path)+'.'+h).write_text(helpers['digest'](path,h))
    for deps in components.values():
        for gav,scope,classifier in deps:
            if gav.startswith(BASE) and gav not in ('com.totalcross:totalcross-sdk:7.3.0',
                                                   'com.totalcross:totalcross-annotations:1.0.0',
                                                   'com.totalcross.annotations:totalcross-annotations:1.0.0'):
                require(gav in components,gav)
    legal = licenses(stage)
    if args.sdk:
        check_hashes(lock,files,expanded=True)
    bundle = args.out/'central-preliminary.zip'
    helpers['deterministic_zip'](stage,bundle)
    extracted = args.out/'repository'
    with ZipFile(bundle) as z:
        require(sorted(z.namelist()) == sorted(k+s for k in files for s in
                ['', *['.'+h for h in HASHES]]), 'unexpected ZIP inventory')
        z.extractall(extracted)
    for k, expected in files.items():
        path = extracted/k
        require(helpers['digest'](path,'sha256') == expected,k)
        for h in HASHES:
            require(Path(str(path)+'.'+h).read_text() == helpers['digest'](path,h),k)
    manifest = dict(licenses=legal, frozenSha256=args.frozen_sha256, status='local-only-unsigned', components=components, sha256=files,
                    tooling=args.tooling_commit,
                    know=args.know_commit, sdk=args.sdk_commit, sdkHelpers=SDK_COMMIT,
                    referenceSdk=REFERENCE_SDK,
                    companion=companion, tcz=kc_hash, preview8Checked=0,
                    bundle=helpers['digest'](bundle,'sha256'))
    (args.out/'manifest.json').write_text(json.dumps(manifest,indent=2,sort_keys=True)+'\n')
    (args.out/'SHA256SUMS').write_text(''.join(helpers['digest'](f,'sha256')+'  '+
        str(f.relative_to(args.out))+'\n' for f in [bundle,args.out/'manifest.json',
        *sorted(f for f in extracted.rglob('*') if f.is_file())]))
    if args.final:
        check(args.out,args.vsix,args.vsix_sha256,args.out/'extension.json')
    print(len(components),len(files),manifest['bundle'])


if __name__ == '__main__':
    main()
