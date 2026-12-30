#!/usr/bin/env python3
# Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
# SPDX-License-Identifier: Apache-2.0

"""Offline, disposable consumer of a file repository containing the plugin and its markers."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
from zipfile import ZipFile


def sha256(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def verify(args):
    if not re.fullmatch(r"[0-9]+\.[0-9]+\.[0-9]+(?:[-+][A-Za-z0-9][A-Za-z0-9.+-]*)?", args.version):
        raise ValueError("Expected a release version or qualified development version")
    work = args.output.resolve()
    work.mkdir(parents=True, exist_ok=False)
    sdk = args.jar.resolve(strict=True)
    home = args.home.resolve(strict=True)
    repo = args.repository.resolve(strict=True)
    jdk = Path(os.environ["JAVA_HOME"]).resolve(strict=True)
    (work / "settings.gradle").write_text("""
pluginManagement { repositories { maven { url = uri(providers.gradleProperty('pluginRepo').get()) } } }
rootProject.name = 'App'
""", encoding="utf-8")
    source = work / "src/main/java/demo/App.java"
    source.parent.mkdir(parents=True)
    source.write_text("""
package demo;
public class App extends totalcross.ui.MainWindow {
    public void initUI() { add(new totalcross.ui.Label("Teste"), LEFT, TOP); }
}
""", encoding="utf-8")
    args_gradle = ["-PpluginRepo=" + repo.as_uri(), "-Ptotalcross.jdkPath=" + str(jdk),
                   "-Ptotalcross.home=" + str(home), "-Psdk=" + args.version]
    script = "plugins { id 'com.totalcross.application' version '3.0.0' }\n"
    if args.mode == "override":
        # Deliberately absent to prove that compilation uses the override.
        script += "dependencies { implementation 'com.totalcross:totalcross-sdk:9.9.9-missing' }\n"
        args_gradle.append("-Ptotalcross.sdkJar=" + str(sdk))
    elif args.mode == "files":
        local = work / "libs/totalcross-sdk.jar"
        local.parent.mkdir()
        shutil.copyfile(sdk, local)
        script += "dependencies { implementation files('libs/totalcross-sdk.jar') }\n"
    else:
        local = work / "local repo ç"
        dest = local / "com/totalcross/totalcross-sdk" / args.version
        dest.mkdir(parents=True)
        stem = "totalcross-sdk-" + args.version
        shutil.copyfile(sdk, dest / (stem + ".jar"))
        with ZipFile(sdk) as jar:
            (dest / (stem + ".pom")).write_bytes(jar.read("META-INF/maven/com.totalcross/totalcross-sdk/pom.xml"))
        if args.mode == "mavenLocal":
            args_gradle.append("-Dmaven.repo.local=" + str(local))
            script += "repositories { mavenLocal() }\n"
        else:
            args_gradle.append("-PsdkRepo=" + local.as_uri())
            script += "repositories { maven { url = uri(providers.gradleProperty('sdkRepo').get()) } }\n"
        # The isolated repository has no third-party modules. Supply them from the SDK.
        script += """dependencies {
    implementation("com.totalcross:totalcross-sdk:${providers.gradleProperty('sdk').get()}") { transitive = false }
}
"""
    if args.mode != "override":
        script += """dependencies {
    runtimeOnly fileTree(dir: providers.gradleProperty('totalcross.home').get() + '/dist/libs',
                         include: ['*.jar'], exclude: ['totalcross-sdk*.jar', 'totalcross-runtime-java*.jar'])
}
"""
    script += "totalcross { platforms = ['linux-arm'] }\n"
    (work / "build.gradle").write_text(script, encoding="utf-8")
    wrapper = Path(__file__).resolve().parents[2] / "gradlew"
    command = ["bash", str(wrapper), "-p", str(work), "--offline", "--max-workers=1",
               "--configuration-cache", "--configuration-cache-problems=fail",
               "--warning-mode", "all", "--stacktrace", "--console=plain",
               "clean", "assemble", "totalcrossProjectModel", *args_gradle]
    for attempt, expected in enumerate(("stored", "reused"), start=1):
        log = work / f"build{attempt}.log"
        with log.open("w") as out:
            result = subprocess.run(command, cwd=work, stdout=out, stderr=subprocess.STDOUT)
        if result.returncode:
            raise RuntimeError(f"Gradle failed, see {log}")
        output = log.read_text(encoding="utf-8")
        if f"Configuration cache entry {expected}" not in output or "Invocation of Task.project" in output:
            raise RuntimeError(f"Unexpected configuration cache result, see {log}")
        build = work / "build/totalcross"
        model = json.loads((build / "project-model.json").read_text(encoding="utf-8"))
        jars = []
        for path in map(Path, model["dependencies"]):
            if path.is_file() and path.suffix == ".jar":
                with ZipFile(path) as candidate:
                    if "totalcross/ui/MainWindow.class" in candidate.namelist():
                        jars.append(path)
        if model["sdkVersion"] != args.version or len(jars) != 1 or sha256(jars[0]) != sha256(sdk):
            raise RuntimeError("Unexpected SDK identity or duplicate runtime JAR")
        arm = build / "install/linux_arm/App.tcz"
        arm64 = build / "install/linux_arm64/App.tcz"
        if not arm.stat().st_size or sha256(arm) != sha256(arm64):
            raise RuntimeError("Missing or divergent ARM packages")
        print(args.mode, args.version, expected, sha256(sdk), sha256(arm64), flush=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("repository", "jar", "home", "output"):
        parser.add_argument("--" + name, type=Path, required=True)
    parser.add_argument("--version", required=True)
    parser.add_argument("--mode", choices=("override", "files", "repository", "mavenLocal"), required=True)
    verify(parser.parse_args())
