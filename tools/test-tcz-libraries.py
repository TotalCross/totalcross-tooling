# Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
# SPDX-License-Identifier: Apache-2.0

"""Exercise both staged plugins with real library and application projects."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
from xml.sax.saxutils import escape
import zipfile

ROOT = Path(__file__).resolve().parents[1]
SDK_SHA = {
    "7.3.1": "ebda1853b99d9fd9a240d35af4189f8f032f2a870b8496be4c4d9e4c8cee8241",
    "7.3.0": "c742dfb2093c57a99ca3adc126077883d98b71809acdad4e7f920c2a0fa08bc6",
}
APP = """package demo;
public class App extends totalcross.ui.MainWindow {
    public void initUI() {}
}
"""


def digest(data):
    return hashlib.sha256(data).hexdigest()


def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text, encoding="utf-8")


def project(root, tool, stage, sdk, sdk_version, library=False, dependency="", platforms=("linux-arm",)):
    name = "SampleLib" if library else "App"
    manifest = stage.parent / "manifest.json"
    if manifest.is_file():
        components = json.loads(manifest.read_bytes())["components"]
        version, = [key.split(":")[2] for key in components if key.startswith("com.totalcross:totalcross-gradle-plugin:")]
        assert f"com.totalcross:totalcross-maven-plugin:{version}" in components
    else:
        version = subprocess.check_output([os.sys.executable, ROOT / "tools/tooling-version.py"], text=True).strip()
    if tool == "maven":
        config = "<totalcrossLib>true</totalcrossLib>" if library else (
            "<platforms>" + "".join(f"<platform>{p}</platform>" for p in platforms) + "</platforms>")
        scope = "<scope>provided</scope>" if library else ""
        write(root / "pom.xml", f"""<project>
  <modelVersion>4.0.0</modelVersion>
  <groupId>demo</groupId><artifactId>{name}</artifactId><version>1</version>
  <pluginRepositories><pluginRepository><id>tc-review</id><url>{stage.as_uri()}</url></pluginRepository></pluginRepositories>
  <dependencies>
    <dependency><groupId>com.totalcross</groupId><artifactId>totalcross-sdk</artifactId><version>{sdk_version}</version>{scope}</dependency>
    {dependency}
  </dependencies>
  <build>
    <finalName>{name}</finalName>
    <plugins>
      <plugin>
        <artifactId>maven-compiler-plugin</artifactId><version>3.13.0</version>
        <configuration><release>8</release></configuration>
      </plugin>
      <plugin>
        <groupId>com.totalcross</groupId><artifactId>totalcross-maven-plugin</artifactId><version>{version}</version>
        <configuration><totalcrossHome>{escape(str(sdk))}</totalcrossHome>{config}</configuration>
        <executions><execution><phase>package</phase><goals><goal>package</goal></goals></execution></executions>
      </plugin>
    </plugins>
  </build>
</project>
""")
    else:
        plugin = "library" if library else "application"
        write(root / "settings.gradle", f"""pluginManagement {{
    repositories {{ maven {{ url = uri('{stage.as_uri()}') }}; mavenCentral() }}
}}
rootProject.name = '{name}'
""")
        write(root / "build.gradle", f"""plugins {{ id 'com.totalcross.{plugin}' version '{version}' }}
repositories {{ mavenCentral() }}
tasks.withType(JavaCompile).configureEach {{ options.release = 8 }}
dependencies {{
    implementation 'com.totalcross:totalcross-sdk:{sdk_version}'
    {dependency}
}}
totalcross {{
    totalcrossHome = file(new URI('{sdk.as_uri()}'))
    platforms = {list(platforms) if not library else []}
}}
""")


def build(root, tool, label, m2):
    if tool == "gradle":
        wrapper = ROOT / "gradle-plugin" / ("gradlew.bat" if os.name == "nt" else "gradlew")
        command = [wrapper, "--max-workers=2", "--console=plain", "--warning-mode=all", "totalcrossPackage"]
    else:
        command = ["mvn", "-B", "-ntp", "-Dmaven.repo.local=" + str(m2), "package"]
    if os.environ.get("JAVA_HOME"):
        prefix = "-P" if tool == "gradle" else "-D"
        command.append(prefix + "totalcross.jdkPath=" + os.environ["JAVA_HOME"])
    log = root / (label + ".log")
    with log.open("wb") as out:
        code = subprocess.run(command, cwd=root, stdout=out, stderr=subprocess.STDOUT, timeout=300).returncode
    if code:
        raise RuntimeError(f"Failed build, see {log}")
    return root / ("target" if tool == "maven" else "build/totalcross")


def verify(output, name, data, targets=("linux_arm", "linux_arm64")):
    paths = [output / "totalcross-libs" / name]
    paths.extend(output / "install" / t / name for t in targets)
    pkg = output / "all.pkg"
    entries = pkg.read_text(encoding="utf-8").splitlines() if pkg.is_file() else []
    if data is None:
        assert not any(name in line for line in entries), entries
        assert not any(path.exists() for path in paths), paths
    else:
        assert entries.count("[L]" + str(paths[0])) == 1, entries
        for path in paths:
            assert path.read_bytes() == data, path


def exercise(work, stage, sdk, m2, sdk_version="7.3.0"):
    assert digest((sdk / "dist/totalcross-sdk.jar").read_bytes()) == SDK_SHA[sdk_version]
    work.mkdir()
    for producer in ("maven", "gradle"):
        lib = work / producer
        project(lib, producer, stage, sdk, sdk_version, library=True)
        write(lib / "src/main/java/demo/Value.java", "package demo; public class Value { public int value() { return 8; } }")
        jar = lib / ("target" if producer == "maven" else "build/libs") / "SampleLib.jar"
        name = "SampleLib.tcz"
        original = None
        for run in ("first", "repeat"):
            output = build(lib, producer, run, m2)
            data = (output / name).read_bytes()
            with zipfile.ZipFile(jar) as archive:
                assert [p for p in archive.namelist() if p.endswith(".tcz")] == [name]
                assert data and archive.read(name) == data
                assert "demo/Value.class" in archive.namelist()
            print(producer, run, digest(data), flush=True)
            if original is not None:
                assert data == original, "An unchanged repeat must not nest the previous TCZ"
            original = data
        for consumer in ("maven", "gradle"):
            app = work / f"{producer}-to-{consumer}"
            app.mkdir()
            shutil.copyfile(jar, app / jar.name)
            dep = ("<dependency><groupId>demo</groupId><artifactId>SampleLib</artifactId><version>1</version>"
                   "<scope>system</scope><systemPath>${project.basedir}/SampleLib.jar</systemPath></dependency>"
                   if consumer == "maven" else "implementation files('SampleLib.jar')")
            project(app, consumer, stage, sdk, sdk_version, dependency=dep)
            src = app / "src/main/java/demo/App.java"
            write(src, APP.replace("initUI() {}", "initUI() { new Value().value(); }"))
            output = build(app, consumer, "with-library", m2)
            verify(output, name, data)
            project(app, consumer, stage, sdk, sdk_version)
            write(src, APP)
            verify(build(app, consumer, "without-library", m2), name, None)
            print(producer, consumer, "package and incremental removal passed", flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for option in ("work", "stage", "sdk", "m2"):
        parser.add_argument("--" + option, type=Path, required=True)
    parser.add_argument("--sdk-version", choices=SDK_SHA, default="7.3.0")
    exercise(**{k: v.resolve() if isinstance(v, Path) else v for k, v in vars(parser.parse_args()).items()})
