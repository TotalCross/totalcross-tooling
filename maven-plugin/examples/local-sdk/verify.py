# Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
# SPDX-License-Identifier: Apache-2.0
"""Run the SDK example offline in a fresh directory using a prepared Maven repository."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess

def verify():
    args = argparse.ArgumentParser(description=__doc__)
    for name in ('work', 'repository', 'native', 'settings', 'jar'):
        args.add_argument('--'+name, required=True, type=lambda x: Path(x).resolve())
    args.add_argument('--version', required=True)
    args.add_argument('--deploy-jar', type=Path)
    args.add_argument('--repository-mode', action='store_true')
    options = args.parse_args()
    root = options.work
    root.mkdir(mode=0o700)
    demo = Path(__file__).resolve().parent
    shutil.copyfile(demo/'pom.xml', root/'pom.xml')
    shutil.copytree(demo/'src', root/'src')
    env = os.environ.copy()
    for key in ('JAVA_TOOL_OPTIONS', '_JAVA_OPTIONS', 'JDK_JAVA_OPTIONS', 'MAVEN_ARGS', 'MAVEN_OPTS'):
        env.pop(key, None)
    home = root/'home'
    home.mkdir()
    env.update(HOME=str(home), MAVEN_SKIP_RC='true',
               JAVA_TOOL_OPTIONS=f'"-Duser.home={home}" -Djava.awt.headless=true -XX:ActiveProcessorCount=2')
    jar = options.jar
    if not options.repository_mode:
        jar = root/'SDK São Luís.jar'
        shutil.copyfile(options.jar, jar)
    command = [os.environ.get('MVN', 'mvn'), '-o', '-B', '-ntp', '-f', root/'pom.xml',
               '-s', options.settings, '-gs', options.settings, f'-Dmaven.repo.local={options.repository}',
               '-Dtotalcross-preview.noLaunch=true', f'-Dtotalcross.sdkVersion={options.version}',
               f'-Dtotalcross.home={options.native}', f'-Dtotalcross.jdkPath={env["JAVA_HOME"]}']
    if not options.repository_mode:
        command.append(f'-Dtotalcross.sdkJar={jar}')
    plugin = 'com.totalcross:totalcross-maven-plugin:3.0.0:'
    if options.deploy_jar:
        command.append(f'-Dtotalcross.deploySdkJar={options.deploy_jar.resolve()}')
    for phase, goal in [('clean', 'preview'), ('incremental', 'run')]:
        with (root/(phase+'.log')).open('wb') as log:
            subprocess.run(command + (['clean'] if phase == 'clean' else []) + ['package', plugin+goal],
                           stdout=log, stderr=subprocess.STDOUT, env=env, check=True, timeout=180)
        output = root/'target'
        model = json.loads((output/'totalcross/project-model.json').read_text())
        if model['sdkVersion'] != options.version or Path(model['project']).resolve() != root:
            raise RuntimeError('Unexpected project or SDK version')
        if sum(Path(p).resolve() == jar for p in model['dependencies']) != 1:
            raise RuntimeError('The requested SDK must appear exactly once')
        # tc.Deploy can move the original TCZ into the installation tree.
        tcz = (output/'install/linux_arm/App.tcz').read_bytes()
        if not tcz or (output/'install/linux_arm64/App.tcz').read_bytes() != tcz:
            raise RuntimeError('Missing or different application TCZ')
        if (output/'App.tcz').exists() and (output/'App.tcz').read_bytes() != tcz:
            raise RuntimeError('Application TCZ differs from the one in the installation tree')
        print(options.version, phase, goal, hashlib.sha256(jar.read_bytes()).hexdigest(),
              hashlib.sha256(tcz).hexdigest(), flush=True)

if __name__ == '__main__':
    verify()
