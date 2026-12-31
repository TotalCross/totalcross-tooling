<!--
Copyright (C) 2019-2021 TotalCross Global Mobile Platform Ltda.
Copyright (C) 2022-2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->

# TotalCross for Visual Studio Code

Preview TotalCross screens as you edit Java, create projects, package
applications and transfer Linux ARM builds to a device over SSH.
Development takes place in the
[TotalCross tooling repository](https://github.com/TotalCross/totalcross-tooling).

## Install from a local VSIX

Use a separate VS Code profile and choose **Extensions: Install from VSIX**.
Select the supplied VSIX after verifying its SHA-256. Keep one build per
review profile. To update a local installation, install the verified new
VSIX in that profile and reload the window when prompted. Open a project
you have reviewed and trust. In Restricted Mode the commands may be absent.
Install **Language Support for Java by Red Hat** for Live Preview, select
Standard mode and wait for Java project import to finish. Configure JDK 17
for the project. The Java extension may use its own runtime.

## Requirements

- Java JDK 17
- Visual Studio Code 1.85 or newer
- TotalCross SDK 7.3.0 minimum for Live Preview (com.totalcross:totalcross-sdk)
- Node.js and npm compatible with this extension's dependencies when building from source

## Use

In a trusted workspace, use **TotalCross: Preview**, **Package**,
**Deploy to Device** or **Create New Project**. **Stop Preview** appears
during a session. The preview toolbar includes refresh, build, configuration,
MainWindow selection and diagnostics. Existing command IDs remain available
to keybindings. The old Run command is a Preview alias.

## Live Preview

Open the MainWindow source and run
`TotalCross: Preview`. The extension starts its bundled Java companion.
Maven, Gradle and plain Java projects can use Preview without a TotalCross
build plugin. Closing the panel stops the worker.

Open a production Java editor to select a MainWindow, Container or Control
with an accessible no-argument constructor. Preview keeps the last image
while it waits for new classes or reports errors. MainWindow replacement
starts a fresh worker. Other controls use disposable class loaders.

Click an Edit control to type. Use Shift and the arrow keys to select text,
Backspace to delete and Tab to leave the preview. The webview forwards
committed text in NFC form to the SDK. Characters that require a UTF-16
surrogate pair, including many emoji, are unsupported. Input method
behavior may differ by operating system and keyboard layout. After an
initialization error, fix the reported source and save to recover. The
previous image is inactive while the error is visible.

The `totalcross.livePreview.compilationMode` setting defaults to `auto`.
Preview follows compiled files and never runs a compiler on save. When
Gradle Build Server or disabled autobuild leaves outputs unchanged, choose
**Build project** to request a Java build, or compile separately and use
**Refresh**. To follow an externally owned Gradle build, run
`./gradlew classes --continuous` and choose `continuous`. Use `manual` to
disable automatic refreshes. Preview leaves your importer, compiler and
running builds under your control.

An open preview follows changes to the project root's
`totalcross-preview.json`, including external edits and atomic replacements.
Removing it restores project defaults. A broken configuration disables the
last image and stops the worker. Correct the file to resume in automatic
or continuous mode. In manual mode, use **Refresh** after changing the
configuration. **Refresh** also reads the file from disk if a file event
was missed. Formatting alone leaves a running preview intact.

The project-owned `totalcross-preview.json` contains the canonical fields below;
unknown fields are preserved when the extension edits the file:

    {
      "mainWindow": "",
      "launcherArgs": [],
      "classpath": []
    }

The generated `project-model.json` remains authoritative for class output,
resources, and dependencies. `classpath` adds project-relative or absolute
entries. The reader also accepts `additionalClasspath`. Supply a JSON object
with unique keys, optionally preceded by one UTF-8 BOM. Use strings for
all path entries and launcher arguments. Restore missing JARs before
refreshing Preview. Older `classOutputPaths`, `resourcePaths`, and `dependencyPaths` are
read as compatibility additions; HTTP-only fields are ignored. Configure
`totalcross.livePreview.jvmArgs` for extra JVM options. Preview always adds
headless mode, and on macOS also adds `-Dapple.awt.UIElement=true`.

Use `Select Preview MainWindow` to persist an explicit choice. On startup,
Preview prefers the configured class, then an active MainWindow, a unique
application entry point or the only MainWindow. A restored panel remembers
the workspace and selected class.

New projects use the Gradle Wrapper included in the generated project, so a
separate Gradle or Maven installation is not required. Package a project with
`TotalCross: Package` or from the project directory with:

    ./gradlew totalcrossPackage

On Windows, use `gradlew.bat totalcrossPackage --console=plain`. Generated
output is rooted at `build/totalcross`. Maven projects use `mvn package`
and `target/install` when the TotalCross package goal is bound to the package
phase. Gradle requires the TotalCross application plugin. Use a complete
project wrapper or make the build tool available on PATH. Select a module
by opening its source. Dynamic plugin configuration may require a manual
build.

**Deploy to Device** transfers an existing Linux ARM or ARM64 package over
SSH. Choose transfer alone or transfer and launch. Verify the device host key.
Only the launcher, shared libraries and TCZ files are sent. A separate package
folder can be used without an IDE Java extension or local build system.

## Migrating a Maven project

Use **TotalCross: Convert Maven Project to Gradle** in an eligible project
and confirm the operation. Maven remains supported. Suggestions on workspace
open are off by default. Enable `totalcross.suggestGradleConversion` to opt in.
Dismissing the suggestion defers it for 24 hours in that workspace folder.

`Convert Now` reads the TotalCross SDK and plugin configuration from the POM,
creates a marked Groovy Gradle project and Wrapper, and runs `./gradlew tasks
--console=plain`. The Java source tree is unchanged. The POM becomes
`pom.xml.maven-backup` only after that validation succeeds. If the configured
release plugin cannot be resolved, the generated Gradle files and original POM
remain so that selecting an available released version and retrying is safe.
The validation also checks that the installed plugin exposes the
`totalcrossPreview` and `totalcrossRun` tasks for standalone use.
Integrated Live Preview runs independently of these tasks.

When `totalcross-preview.json` already exists, conversion updates its build
command and Gradle output paths while preserving the selected MainWindow and
other preview preferences. Maven compiler excludes and additional active Maven
dependencies are carried into the generated `build.gradle`.
Legacy Eclipse/Maven metadata (`.classpath`, `.project`, and the generated
`.settings` entries) is removed after successful validation so the VS Code Java
extension imports the Gradle model instead of retaining the old Maven classpath.

The conversion writes activation keys only to project-local `gradle.properties`,
which it adds to `.gitignore`; it does not put the key in `build.gradle` or
`.totalcross/project.json`. A root with unrelated Maven and Gradle files is
deliberately not packaged or deployed automatically, because the extension
cannot know which build is authoritative.

For a project configured with the `linux_arm` platform, the Gradle plugin writes
the SSH deployer's install directory beneath
`build/totalcross/install/linux_arm`, so `TotalCross: Deploy to Device` uses that output
after packaging.

## Gradle plugin version

New projects contain no default registration key. The default plugin version
is `3.0.0`. Until it is published, use the local packaging examples.
To use another available version, set
`totalcross.gradlePluginVersion` to that published version before creating or
converting the project. Generated projects never add Maven Local implicitly.

## Offline packaging

Use JDK 17 and cache all dependencies and the SDK before going offline.
If the managed JDK cache is empty, pass the local JDK path explicitly.
Setting `JAVA_HOME` alone does not select the JDK for packaging.

```sh
mvn -o -Dtotalcross.jdkPath="$JAVA_HOME" package
gradle --offline -Ptotalcross.jdkPath="$JAVA_HOME" totalcrossPackage
```

When using KnowCodeXML 2.0.0, declare the SDK directly in the application.
For example, use the Maven dependency below or the equivalent Gradle
declaration. Keep exactly one compatible SDK version on the runtime
classpath. The library does not choose the application SDK.

    <dependency>
      <groupId>com.totalcross</groupId>
      <artifactId>totalcross-sdk</artifactId>
      <version>7.3.0</version>
    </dependency>

    implementation 'com.totalcross:totalcross-sdk:7.3.0'

## Development

From the repository root, run:

    npm ci
    npm run audit
    npm run compile
    python3 tools/check-repository-governance.py
    python3 -m unittest tests.test_repository_governance

`npm test` runs the extension integration tests after compilation. It may
download and start a compatible VS Code test instance.

See [CONTRIBUTING.md](CONTRIBUTING.md) for contribution and validation rules.

## Authors and maintenance

The original creator is [Italo Yeltsin](https://github.com/ItaloYeltsin).
[Fabio Sobral](https://github.com/flsobral) is the sole current maintainer.
Historical contributors are listed in [AUTHORS.md](AUTHORS.md).

## License and transition

The repository's current license is [Apache License 2.0](LICENSE). Versions
and source distributions released before this governance change may remain
available under the MIT License terms that accompanied them. From this
governance change onward, project work controlled by the current copyright
holder is licensed under the Apache License, Version 2.0, unless a file states
otherwise.

Historical TotalCross source files retain their MIT notices and licensing.
See [NOTICE](NOTICE) for attribution and provenance details.

## SDK compatibility

Version 1.0.0 ships tooling-cli 3.0.0. Its generated Gradle
projects use the coordinated 3.0.0 plugin. Install Red Hat Java
in Standard mode for integrated preview.

Use one **com.totalcross:totalcross-sdk** runtime JAR on the 7.3.0 or
later release line. Compatible local, SNAPSHOT and release candidate
builds are welcome. The minimum compares the three numeric components
before the qualifier. New releases do not need a new extension digest.
Use a JAR with versioned embedded Maven metadata or an implementation
title of TotalCross SDK or totalcross-sdk and an implementation version.
If Maven reports a different coordinate, reload the Java project and
restore the correct artifact. Remove duplicate SDKs from dependencies
and totalcross-preview.json. For an invalid JAR, restore it from a trusted
source. Use Refresh after rebuilding, or reopen Preview after reimporting.

Preview uses the project JDK to inspect the resolved local runtime
during discovery. There is no online compatibility lookup. Keep project
dependencies available when working offline. An isolated Java process
checks the archive and the preview APIs without initializing SDK classes.
It limits inspection to 256 MiB of expanded SDK content. The companion
then starts the actual simulator and checks the presentation path.
An older or incompatible runtime can fail at either stage.

Trust only workspaces, JDKs and dependencies you have reviewed. Preview
executes project and SDK code locally. Version, CRC and API checks cannot
establish the publisher or safety of a dependency. Verify provenance
separately. Release qualification still uses exact artifact checksums.

Changing the preview device profile starts a fresh worker and restores
the selected component. Transient application state resets. Narrowing
the editor panel scales the canvas and maps clicks to the original device.
This avoids resizing a live SDK 7.3.0 component in place (SDK issue 607).
