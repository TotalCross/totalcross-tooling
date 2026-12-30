#!/usr/bin/env python3
# Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
# SPDX-License-Identifier: Apache-2.0
"""Resolve only tooling-cli and require all six modules through actual runtime linkage."""
import hashlib
import json
import os
import subprocess
import sys
from pathlib import Path
from bundle import VERSION, MODULES, require

repo, run = [Path(a).resolve() for a in sys.argv[1:]]
run.mkdir()
home = run/'home'
home.mkdir()
opts = f'-Duser.home={home} -Djava.awt.headless=true -Dapple.awt.UIElement=true -XX:ActiveProcessorCount=2'
os.environ.update(HOME=str(home), MAVEN_SKIP_RC='true', GRADLE_USER_HOME=str(run/'gradle'),
                  GRADLE_OPTS=opts, MAVEN_OPTS=opts, JAVA_TOOL_OPTIONS=opts)
os.chdir(run)
Path('settings.xml').write_text("""<settings><mirrors><mirror><id>public-only</id>
<mirrorOf>*,!bundle</mirrorOf><url>https://repo.maven.apache.org/maven2</url></mirror></mirrors></settings>""")
Path('pom.xml').write_text(f"""<project><modelVersion>4.0.0</modelVersion>
<groupId>local</groupId><artifactId>probe</artifactId><version>1</version>
<repositories><repository><id>bundle</id><url>{repo.as_uri()}</url></repository></repositories>
<dependencies><dependency><groupId>com.totalcross.tooling</groupId><artifactId>tooling-cli</artifactId>
<version>{VERSION}</version></dependency></dependencies></project>""")
Path('settings.gradle').write_text("rootProject.name='probe'")
Path('build.gradle').write_text(f"""
plugins {{ id 'java' }}
repositories {{ maven {{ url = uri('{repo.as_uri()}') }} }}
dependencies {{ implementation 'com.totalcross.tooling:tooling-cli:{VERSION}' }}
tasks.register('resolve') {{
    def jars = configurations.runtimeClasspath
    doLast {{ file('gradle.cp').text = jars.asPath }}
}}
""")
Path('Probe.java').write_text("""
class Probe {
    public static void main(String[] args) throws Exception {
        System.out.println(com.totalcross.tooling.cli.ToolingCli.runtimeClasspath());
    }
}
""")
commands = {
    'maven':['mvn','-ntp','-B','-s','settings.xml','-gs','settings.xml',f'-Dmaven.repo.local={run}/m2',
             'org.apache.maven.plugins:maven-dependency-plugin:3.8.1:build-classpath','-Dmdep.outputFile=maven.cp'],
    'gradle':[os.environ.get('GRADLE','gradle'),'--no-daemon','--max-workers=1',
              f'-Dorg.gradle.jvmargs={opts} -Dmaven.repo.local={run}/empty',f'-Dmaven.repo.local={run}/empty','resolve']}
expected = {f'{a}-{VERSION}.jar' for a in MODULES}
report = {}
for tool,cmd in commands.items():
    with open(tool+'.log','wb') as log:
        subprocess.run(cmd,check=True,stdout=log,stderr=subprocess.STDOUT)
    cp = Path(tool+'.cp').read_text().strip()
    loaded = subprocess.check_output(['java','-cp',cp,'Probe.java'],text=True).strip()
    require(set(cp.split(os.pathsep)) == set(loaded.split(os.pathsep)),tool)
    paths = list(map(Path,loaded.split(os.pathsep)))
    require(len(paths)==6 and {p.name for p in paths} == expected,tool)
    report[tool] = {}
    for path in paths:
        source, = repo.rglob(path.name)
        if tool == 'maven':
            require(path.name+'>bundle=' in (path.parent/'_remote.repositories').read_text(),path)
        else:
            require(path == source,path)
        require(path.read_bytes()==source.read_bytes(),path)
        report[tool][path.name] = hashlib.sha256(path.read_bytes()).hexdigest()
fat, = repo.rglob('*-all.jar')
require(subprocess.check_output(['java','-cp',fat,'Probe.java'],text=True).strip()==str(fat),fat)
subprocess.run(['java','-jar',fat,'--help'],check=True)
report['companion'] = hashlib.sha256(fat.read_bytes()).hexdigest()
Path('resolution.json').write_text(json.dumps(report,indent=2,sort_keys=True)+'\n')
