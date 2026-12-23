<!--
Copyright (C) 2020-2021 TotalCross Global Mobile Platform Ltda.
Copyright (C) 2022-2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->

> [!IMPORTANT]
> This project has moved to the
> [`TotalCross/totalcross-tooling`](https://github.com/TotalCross/totalcross-tooling)
> repository under [`maven-plugin/`](https://github.com/TotalCross/totalcross-tooling/tree/main/maven-plugin).
> Development continues there. This repository is retained for historical
> issues, pull requests, releases, and links and is intended to be archived.

# TotalCross Maven Plugin

Use Maven with JDK 17, plugin version `3.0.0-beta.1` and the published
`com.totalcross:totalcross-sdk:7.3.0` dependency. Once the plugin is
configured, start the standalone preview with `mvn compile totalcross:preview`.
It opens a separate window on a graphical desktop. On headless hosts the
coordinator writes frames without opening a window.

Compile subsequent changes from the IDE or run `mvn compile` again.
Preview follows the compiled output and resources. A failed build keeps
the last valid image. Stop the session with `mvn totalcross:preview-stop`.
The VS Code webview uses its own bundled companion and can start directly
from a Java project without installing this plugin.

The versioned project model and frame protocol isolate SDK implementation
details. Deployment uses a separate JVM. The packaging JDK comes from the
catalog or an explicit `totalcross.jdkPath` override. SDK 7.3.0 uses JDK 17.

## Migrating from 2.0.4

Pin `com.totalcross:totalcross-maven-plugin:3.0.0-beta.1`. The older local
2.0.4-beta.1 sorts below the published 2.0.4. Check `mvn -v` first. The
plugin now loads Java 17 classes (major 61, previously 52). A Maven JVM
on Java 11 fails before the plugin can select a deployer. Changing
`jdkPath` cannot fix that. Select JDK 17 for Maven and use the separate
catalog JDK 17 or a compatible override for SDK 7.3.0. The application's
compiler release remains independent. Both release 8 and 17 were tested.

Keep the package binding and existing editable parameters. Use platform
names such as linux, linux-arm, macos, win32, ios and android. Unsupported
names fail the build. Specify name for an application output override.
For a library, configure `<totalcrossLib>true</totalcrossLib>`, use the
SDK with provided scope and omit name. The artifactId determines the
root entry (for example KnowCodeXMLLib.tcz). A trailing Lib is preserved.
finalName controls the Java archive. A missing TCZ or failed insertion
fails the goal. The consumer declares the SDK directly and resolves the
library normally. Do not copy TCZ files into source resources.

The retrolambda goal remains available. With the published SDK 7.3.0 the
new goal skips conversion. A release 8 lambda fixture stayed at major 52,
where 2.0.4 produced major 51. Check any downstream Java 7 assumptions.
The run, preview and preview-stop goals are additional entry points.

## Cross-build library check

Use a fresh work directory, isolated GRADLE_USER_HOME and Maven cache,
Maven 3.9.9 on PATH, JDK 17, a local staging repository with both plugins,
and a full 7.3.0 installation matching the published SDK. From the root run

    python3 tools/test-tcz-libraries.py --stage /absolute/repository-8 \
        --sdk /absolute/TotalCross --work /absolute/new-run --m2 /absolute/cache

Both producers package twice. Their Maven and Gradle consumers check
the all.pkg entry and both Linux ARM payloads, then drop the dependency
and rebuild without cleaning. Inspect the per-build logs in the work tree.

## Coordinated distribution

The source of the coordinated version is `tooling-java/gradle.properties`.
Run `python3 tools/tooling-version.py --write` from the repository root after
changing it. CI checks the generated Maven revision and extension default.
The Gradle implementation and markers share the same version. The Maven
tooling dependencies follow revision. For a plugin-only patch pin the tested
core separately, update the compatibility record and rerun both consumers.
The extension has an independent Marketplace version.
