<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->

> [!IMPORTANT]
> This project has moved to the
> [`TotalCross/totalcross-tooling`](https://github.com/TotalCross/totalcross-tooling)
> repository under [`gradle-plugin/`](https://github.com/TotalCross/totalcross-tooling/tree/main/gradle-plugin).
> Development continues there. This repository is retained for historical
> issues, pull requests, releases, and links and is intended to be archived.

# TotalCross Gradle Plugins

The `com.totalcross.application` and `com.totalcross.library` plugins package Java
TotalCross applications and libraries with `tc.Deploy`.
It finds the `totalcross-sdk` runtime dependency, first looks for the matching SDK
archive in the `TotalCross/totalcross` GitHub release, and falls back to the historic
S3 release URL when GitHub does not have it or is unavailable. It resolves the
required tooling JDK from the reviewed immutable catalog, respecting an explicit
`jdkPath`. SDK 7.3.0 and newer use JDK 17. Earlier SDKs use JDK 11, matching the
historic Maven-plugin behavior.
Retrolambda 2.5.7 is used only for an earlier SDK with Java 8 bytecode, where it
converts the application to Java 7 before deployment.

## Runtime requirement

Gradle must run on Java 17 or newer to load either TotalCross plugin. This is
separate from the application's bytecode target and from the catalog-selected
JDK used by `tc.Deploy`. Legacy SDK packaging can still select JDK 11.

## Local development and the example

Run the bundled example from the gradle-plugin directory. Use the same
file repository as the plugin build when testing unpublished tooling.

    ./gradlew -p examples/basic-app totalcrossPackage -PreleaseMode=true \
        -PtoolingRepository=file:///absolute/path/to/repository-8 \
        -PtestTotalcrossHome=/absolute/path/to/TotalCross

For published dependencies and automatic SDK selection use

    ./gradlew -p examples/basic-app clean totalcrossPackage --info

The first run downloads the SDK and JDK into Gradle's user home. It produces
`examples/basic-app/build/totalcross/MainWindow.tcz`.

The example uses a composite build (`includeBuild('../..')`) so no publication is
needed for the plugin itself. Its shared modules must be resolvable. To also publish it locally, run:

    ./gradlew publishToMavenLocal

This publishes `com.totalcross:totalcross-gradle-plugin:3.0.0-beta.1` and the
markers for `com.totalcross.application` and `com.totalcross.library`.

## Applying the plugin

    plugins {
        id 'java'
        id 'com.totalcross.application' version '3.0.0-beta.1'
    }

    repositories {
        mavenCentral()
    }

    java {
        toolchain {
            languageVersion = JavaLanguageVersion.of(17)
        }
    }

    dependencies {
        implementation 'com.totalcross:totalcross-sdk:7.3.0'
    }

    totalcross {
        applicationName = 'MainWindow'
        platforms = ['linux']
        activationKey = providers.gradleProperty('totalcrossActivationKey').orNull
        // totalcrossHome = file('/path/to/TotalCross-7.3.0')
        // deploySdkJar = file('/path/to/totalcross-sdk.jar')
        // jdkPath = file('/path/to/jdk-17')
        // certificates = file('/path/to/certificates')
        // externalResources.from('assets')
        // totalcrossLib = true
        // logLevel = 'debug'
        // deployArguments = ['/log-level', 'verbose']
    }

`totalcrossPackage` depends on the standard `jar` task and is attached to
`assemble`. `com.totalcross.library` has the same configuration, but enables
`totalcrossLib` by default and embeds the resulting `*Lib.tcz` in the JAR.
Both plugins accept the same core packaging concepts as the Maven plugin:
application name, platforms, activation key, certificates, a supplied SDK/JDK,
external resources, and TotalCross libraries. External resources and `*Lib.tcz`
libraries are added to the generated `all.pkg` file.

Use the same version for the library marker and implementation. Set a
stable applicationName when producing a library. Inspect the JAR after
totalcrossPackage, then check the extracted library and its installed
copy after building the consumer. A repeated package must keep one root
library entry. An Android APK contains it under assets/tcfiles.zip.
Run the cross-build check documented in the Maven plugin README.

Run `./gradlew totalcrossPreview` to build the initial classes and runtime
dependencies and open a separate window on a graphical desktop. On headless
hosts the coordinator writes preview frames without opening a window.
Use `./gradlew classes --continuous` separately to keep compiling. When a
subproject supplies a runtime JAR, include its JAR task in the continuous
build, for example `./gradlew :model:jar classes --continuous`.

Use `./gradlew totalcrossPreviewStop` to end the preview. Stop the continuous
build separately. The VS Code webview uses its bundled companion and follows
the Java project outputs directly. Neither workflow requires a second compiler.
The versioned project model and frame protocol isolate SDK implementation
details. The coordinator keeps the last valid image during a failed rebuild.

`logLevel` accepts `quiet`, `normal`, `verbose` and `debug`. SDK 7.3.0 or newer
receives `/log-level <level>`; for earlier SDKs, only `verbose` is honored and
is translated to `/v`. Other configured levels are ignored for those SDKs.

Declare platform names without a prefix, such as `platforms = ['linux']`; the
plugin passes them to `tc.Deploy` as `-linux`. A value already starting with `-`
is preserved.

## Testing a rebuilt deployer JAR

Set `deploySdkJar` to run `tc.Deploy` from a rebuilt `totalcross-sdk.jar` ahead
of the JAR inside `totalcrossHome`. This does not publish the JAR or require a
new SDK distribution; `totalcrossHome` still supplies the SDK files such as
`etc` (including `etc/security` for Android) needed by the deployer.

    totalcross {
        deploySdkJar = file('/path/to/totalcross-sdk-7.3.0.jar')
    }

The bundled example accepts the same setting through a Gradle property:

    ./gradlew -p examples/basic-app clean totalcrossPackage \
        -PtestDeploySdkJar=/path/to/totalcross-sdk-7.3.0.jar

The sample targets Java 17. To supply a full distribution and select a
specific deployer JDK, pass both test paths.

    ./gradlew -p examples/basic-app clean totalcrossPackage \
        -PtestTotalcrossHome=/path/to/TotalCross \
        -PtestDeploySdkJar=/path/to/totalcross-sdk-7.3.0.jar \
        -PtestJdkPath=/path/to/a/working-jdk-17

## SDK and Java-target compatibility

- SDK `7.3.0` or newer accepts classfile targets through Java 17 and fails above Java 17. It runs `tc.Deploy` with cached JDK 17.
- Earlier SDKs fail above Java 8. At Java 8 the plugin runs Retrolambda 2.5.7 with cached JDK 11 and deploys the resulting Java 7 bytecode with that same JDK.
- Other accepted combinations proceed without Retrolambda.

When a full SDK is supplied instead of the Maven-resolved distribution, set `sdkVersion` to identify its compatibility level:

    totalcross {
        sdkVersion = '7.3.0'
        totalcrossHome = file('/path/to/TotalCross')
    }

The SDK resolver first queries the GitHub release tag `v<version>` and uses its
`TotalCross-<version>.zip` asset. If that release or asset is unavailable, it keeps
the Maven-plugin-compatible S3 URL as fallback. The SDK cache lives in
`<GRADLE_USER_HOME>/caches/totalcross/sdk/<version>`. Tooling JDKs are concrete,
checksum-verified catalog installations in the shared store. Supply `jdkPath`
when a supported catalog entry is unavailable; that path is capability-probed
before use.

The normal test suite is offline and deterministic. To verify the external source
selection without downloading an SDK archive, run:

    ./gradlew sdkSourceNetworkTest --console=plain

This opt-in check confirms the GitHub release and starts a one-byte range request for
`7.2.0`; it then confirms that missing GitHub release `5.8.4` starts the same partial
request through the S3 fallback.

## Verifying a newer SDK artifact with Java 17 classfiles

The default resolver continues to use the official TotalCross release URL. To test a
full SDK distribution built elsewhere, pass its extracted root only to the example:

    ./gradlew -p examples/basic-app clean totalcrossPackage \
        -PtestTotalcrossHome=/path/to/TotalCross

This opt-in test compiles the example to Java 17 classfile format and prioritizes the
selected SDK's `dist/totalcross-sdk.jar` for `tc.Deploy`. It does not change normal
SDK resolution or inject ASM into the deployer classpath.
The bundled test marks the Actions artifact as `sdkVersion = '7.3.0'`.

## Validation

Validate first-party license metadata without modifying files:

    python3 tools/check-license-headers.py

Run its dependency-free regression tests with:

    python3 tests/license_headers/test_check_license_headers.py

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) for local validation, SPDX requirements,
and contribution guidance.

## Maintainer

Created and maintained by [Fabio Sobral](https://github.com/flsobral).

Copyright © 2026 Amalgam Solucoes em TI Ltda.

Licensed under the [Apache License 2.0](LICENSE).
