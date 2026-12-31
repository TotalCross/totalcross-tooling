# Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
# SPDX-License-Identifier: Apache-2.0
"""Exercise resolved public dependencies, managed downloads, offline reuse and headless preview."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import runpy
import subprocess

tools = runpy.run_path(str(Path(__file__).with_name('test-tcz-libraries.py')))
pins = {
    '7.3.0': 'dc5b9c9b479d80efdde32b66077eea939dbf8494bbe63f67994b18725ef5af46',
    '7.3.1': 'de4b4595902492b2340b4532955be099947dcb6efdef4b7a988857d626a714ff',
}


def test(tool, project, version, repo, gradle):
    home = project.parent
    java = os.environ['JAVA_HOME']
    opts = f'-Duser.home={home} -Djava.awt.headless=true -Dapple.awt.UIElement=true -XX:ActiveProcessorCount=2'
    env = dict(os.environ, JAVA_TOOL_OPTIONS=opts, HOME=str(home), MAVEN_SKIP_RC='true',
               GRADLE_USER_HOME=str(home / 'gradle'), MAVEN_OPTS=opts)
    tools['project'](project, tool, repo, home, version)
    tools['write'](project / 'src/main/java/demo/App.java', tools['APP'])
    results = {}
    if tool == 'maven':
        file = project / 'pom.xml'
        old = f'<totalcrossHome>{home}</totalcrossHome>'
        command = ['mvn', '-B', '-ntp', f'-Dtotalcross.jdkPath={java}', f'-Dmaven.repo.local={home}/m2']
        tasks = ['clean', 'package']
        output = project / 'target'
        cache = home / '.totalcross/sdk'
    else:
        file = project / 'build.gradle'
        old = f"totalcrossHome = file(new URI('{home.as_uri()}'))"
        command = [gradle, '--max-workers=2', '--console=plain', '--warning-mode', 'all',
                   '--configuration-cache', '--configuration-cache-problems=fail', f'-Ptotalcross.jdkPath={java}']
        tasks = ['clean', 'assemble', 'totalcrossProjectModel']
        output = project / 'build/totalcross'
        cache = home / 'gradle/caches/totalcross/sdk'
    assert old in file.read_text()
    file.write_text(file.read_text().replace(old, ''))
    receipt = cache / 'verified-v1' / version / 'receipt'
    assert not receipt.exists()

    def run(label, arguments):
        log = project / (label + '.log')
        with log.open('wb') as stream:
            status = subprocess.run(command + arguments, env=env, cwd=project, stdout=stream,
                                    stderr=subprocess.STDOUT, timeout=420).returncode
        if status:
            raise RuntimeError(log)
        text = log.read_text()
        assert 'Task.project' not in text and 'Task.getProject()' not in text, log
        if tool == 'gradle':
            hit = 'Configuration cache entry reused.' in text
            assert hit or 'Configuration cache entry stored.' in text, log
            if label.endswith('2'):
                assert hit, log
            results[label] = 'reused' if hit else 'stored'
        else:
            results[label] = 'pass'

    for label, flags in [('online', []), ('offline', ['--offline']), ('offline2', ['--offline'])]:
        run(label, flags + tasks)
        assert receipt.read_text().splitlines()[:2] == [version, pins[version]]
        sdk = receipt.parent / 'TotalCross/dist/totalcross-sdk.jar'
        assert hashlib.sha256(sdk.read_bytes()).hexdigest() == tools['SDK_SHA'][version]
        assert (output / 'install/linux_arm64/App.tcz').stat().st_size
    if tool == 'gradle':
        for suffix in ['', '2']:
            try:
                run('preview' + suffix, ['--offline', 'totalcrossPreview'])
                assert (output / 'preview-frame.png').read_bytes().startswith(b'\x89PNG')
            finally:
                run('stop' + suffix, ['--offline', 'totalcrossPreviewStop'])
            run('runSession' + suffix, ['--offline', '-Ptotalcross-preview.noLaunch=true', 'totalcrossRun'])
    return results


if __name__ == '__main__':
    if not __debug__:
        raise SystemExit('Run with assertions enabled.')
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('repository', type=Path)
    parser.add_argument('work', type=Path)
    parser.add_argument('tool', choices=['maven', 'gradle'])
    args = parser.parse_args()
    work = args.work.resolve()
    work.mkdir()
    report = {}
    for sdk_version in pins:
        report[sdk_version] = test(args.tool, work / sdk_version, sdk_version,
                                   args.repository.resolve(), os.environ.get('GRADLE', 'gradle'))
        (work / 'report.json').write_text(json.dumps(report, indent=2))
        print(sdk_version, report[sdk_version], flush=True)
