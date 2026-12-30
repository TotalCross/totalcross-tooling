# Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
# SPDX-License-Identifier: Apache-2.0
"""Audit stable standalone 3.0.0 bundle. No SDK binaries or extension needed."""
from pathlib import Path
from zipfile import ZipFile
from xml.etree import ElementTree as ET
import hashlib,sys,tempfile
from bundle import require,VERSION,validate_pom,validate_gradle
from gate import CLI,licenses
from frozen import read_lock
from verify import verify

def digest(data):
    return hashlib.sha256(data).hexdigest()

def know_poms(outer,inner):
    require(outer==inner,'KnowCodeXML internal and external POMs differ')
    require(b'beta' not in outer.lower(), 'beta in KnowCodeXML POM')
    root=ET.fromstring(outer)
    plugins=[p.findtext('{*}version') for p in root.findall('{*}build/{*}plugins/{*}plugin')
             if p.findtext('{*}artifactId')=='totalcross-maven-plugin' and
                p.findtext('{*}groupId')=='com.totalcross']
    require(plugins==[VERSION], 'wrong KnowCodeXML packaging plugin')

def audit(base,pin,cli):
    m=read_lock(base/'manifest.json',pin)
    require(len(m['components'])==11 and not m['sdk'],'expected standalone release')
    require(m['companion']==cli,'wrong CLI pin')
    with tempfile.TemporaryDirectory() as tmp:
        repo=Path(tmp)
        verify(base,repo)
        require(licenses(repo)==m['licenses'],'legal inventory')
        require(digest((repo/CLI).read_bytes())==cli,'different CLI')
        for gav,deps in m['components'].items():
            g,a,v=gav.split(':')
            require(v==('2.0.0' if a=='KnowCodeXML' else VERSION),'version')
            p=repo/g.replace('.','/')/a/v/(a+'-'+v+'.pom')
            actual=validate_pom(p,g,a,v)
            require([list(d) for d in actual]==deps,'dependency inventory')
            if p.with_suffix('.module').exists():
                validate_gradle(p.with_suffix('.module'),g,a,v,actual)
            if a=='KnowCodeXML':
                with ZipFile(p.with_suffix('.jar')) as z:
                    know_poms(p.read_bytes(),z.read('META-INF/maven/com.totalcross.knowcode/KnowCodeXML/pom.xml'))
                    require(digest(z.read('KnowCodeXMLLib.tcz'))==m['tcz'],'TCZ')
        for name in m['sha256']:
            f=repo/name
            if name.endswith('.jar'):
                with ZipFile(f) as z:
                    for n in z.namelist():
                        require(b'3.0.0-beta' not in z.read(n),(name,n))
            else:
                require(b'3.0.0-beta' not in f.read_bytes(),name)
    print('PASS',m['bundle'])
if __name__=='__main__':
    audit(Path(sys.argv[1]),sys.argv[2],sys.argv[3])
