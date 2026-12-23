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

## Tasks
| Task                   | Description                                                                                  |
|------------------------|----------------------------------------------------------------------------------------------|
| totalcross:retrolambda | Uses retrolambda to make project new byte code versions, i.e., 1.8 compatible with java 1.6. |
| totalcross:package     | Executes the package process required to make totalcross applications.                       |
|                        |                                                                                              |

### Coordinated distribution

The source of the coordinated version is `tooling-java/gradle.properties`.
Run `python3 tools/tooling-version.py --write` from the repository root after
changing it. CI checks the generated Maven revision and extension default.
The Gradle implementation and markers share the same version. The Maven
tooling dependencies follow revision. For a plugin-only patch pin the tested
core separately, update the compatibility record and rerun both consumers.
The extension has an independent Marketplace version.
