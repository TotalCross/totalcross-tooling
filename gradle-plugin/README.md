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

This publishes `com.totalcross:totalcross-gradle-plugin:3.0.0` and the
markers for `com.totalcross.application` and `com.totalcross.library`.

## Applying the plugin

    plugins {
        id 'java'
        id 'com.totalcross.application' version '3.0.0'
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

## Local development SDKs

Start with the application above and JDK 17. Keep the published SDK declaration
in the shared build. For a locally compiled JAR, set `totalcross.sdkJar` on the
command line or in your private Gradle properties. Use an absolute path in a
multi-project build. This option excludes the Maven SDK module, including
transitive requests, and supplies one file for compilation, the runtime model
and deployment. The other options configure the native distribution, tooling
JDK or deployer separately. Those options supply defaults for the corresponding
DSL settings, so an explicit value in the build script takes precedence.

    SDK_JAR="/path with spaces/SDK local ç/totalcross-sdk.jar"
    TC_HOME="/path/to/TotalCross"
    ./gradlew --offline classes totalcrossProjectModel "-Ptotalcross.sdkJar=$SDK_JAR"
    ./gradlew --offline clean assemble totalcrossProjectModel \
        "-Ptotalcross.sdkJar=$SDK_JAR" "-Ptotalcross.home=$TC_HOME" \
        "-Ptotalcross.jdkPath=$JAVA_HOME"

The first command needs the SDK classes and the application's dependencies.
Preview and run also need the simulator's runtime dependencies. A file dependency
does not bring in a Maven POM. With the command-line override and a supplied
home, the plugin includes supporting JARs from `dist/libs` and excludes duplicate
SDK classes. With no home, add required libraries to your project explicitly.
For packaging, point `totalcross.home` at the extracted root containing `dist`
and the platform resources. The equivalent DSL key is `totalcrossHome`.

For a PR distribution, use its own JAR and native resources together.

    PR_HOME="/path/to/extracted/TotalCross"
    ./gradlew --offline clean assemble totalcrossProjectModel \
        "-Ptotalcross.sdkJar=$PR_HOME/dist/totalcross-sdk.jar" \
        "-Ptotalcross.home=$PR_HOME" "-Ptotalcross.jdkPath=$JAVA_HOME"

For a development SDK such as `7.3.2-SNAPSHOT` and an intentional test against
7.3.1 native resources, use the first packaging command with the development
JAR and a trusted 7.3.1 home. This selects the development deployer. Check
the SDK version and origin in the log and the path in
`build/totalcross/project-model.json`. An identity difference is reported.
Different compatibility generations, incomplete distributions and invalid
JARs require a corrected build or matching native resources. Keep the SDK's
embedded Maven version and build identity when rebuilding. Use
`-Ptotalcross.sdkVersion=7.3.2-SNAPSHOT` to supply missing version information.
A hint cannot repair conflicting metadata or missing converter provenance.

### Alternative dependency declarations

To depend directly on a file, replace the example's entire dependencies
block with the following. Supply `-Ptotalcross.home` for this example's
runtime dependencies. Use a single SDK source in the build.

    dependencies {
        implementation files('libs/totalcross-sdk.jar')
        runtimeOnly fileTree(dir: providers.gradleProperty('totalcross.home').get() + '/dist/libs',
                             include: ['*.jar'], exclude: ['totalcross-sdk*.jar', 'totalcross-runtime-java*.jar'])
    }

For a SNAPSHOT installed in your local Maven repository, replace the repository
and dependencies blocks with the following and supply the native home as above.

    repositories {
        mavenLocal()
        mavenCentral()
    }
    dependencies {
        implementation 'com.totalcross:totalcross-sdk:7.3.2-SNAPSHOT'
    }

For an independent Maven directory, replace `mavenLocal()` with
`maven { url = uri(providers.gradleProperty('sdkRepo').get()) }` and pass
`-PsdkRepo=/path/to/repository`. For a repository containing only the SDK,
the offline consumer in `tests/local_sdk/verify.py` shows the complete
configuration with transitive resolution disabled and helper JARs supplied
by the distribution.

### Offline verification

Gradle, plugin markers, dependencies, JDKs and platform tools must already be
available locally. In offline conversion APPLY mode, set `selectedSdkVersion`
on `totalcrossConvertProject` if the project has no evidence of an SDK version.
ANALYZE can still inspect it without a version.

From the plugin directory, use an existing local Maven repository containing
the plugin, markers and Java tooling. The following test creates a fresh
application, compiles and packages it twice, requires configuration cache reuse
with warnings enabled, and compares the selected JAR and installed ARM TCZs.
Use a new output path for each test.

    python3 tests/local_sdk/verify.py --repository "$REPO" --home "$TC_HOME" \
        --jar "$SDK_JAR" --version 7.3.2-SNAPSHOT --mode files --output "$OUT"

The other modes are `override`, `mavenLocal` and `repository`. The two repository
modes create isolated copies of the selected JAR and its embedded POM. The
`mavenLocal` mode sets `maven.repo.local` to the test directory.

## Testing a rebuilt deployer JAR

Set `deploySdkJar` to run `tc.Deploy` from a rebuilt `totalcross-sdk.jar` in place
of the runtime SDK during deployment. This does not publish the JAR or require a
new SDK distribution. `totalcrossHome` still supplies the SDK files such as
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

### Distribution cache and integrity

For an official release without an explicit native home, the shared resolver
checks the release ZIP against the published SHA-256 before extraction. It
prefers the GitHub release sidecar, then the release checksum list when the
sidecar is absent. If unavailable, it requires a verified S3 mirror. A digest
mismatch stops installation. A published checksum detects corruption and
does not independently authenticate the publisher.

The managed cache lives under
`<GRADLE_USER_HOME>/caches/totalcross/sdk/verified-v1/<version>/TotalCross`.
Offline builds need an intact verified cache entry or an explicit trusted
`totalcrossHome`. Old unchecked entries and development homes are separate.
When a release has no usable published checksum, supply a trusted local
distribution. For prereleases select the native home explicitly. Supply
`jdkPath` to select a local JDK, which is capability-probed before use.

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
