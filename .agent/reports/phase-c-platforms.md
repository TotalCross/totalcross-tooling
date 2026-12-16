<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->

# Platform validation procedure

The hosted `tooling-java-platforms` workflow runs the shared Java tooling tests
on macOS ARM64 (`macos-15`), macOS x64 (`macos-15-intel`), Windows x64, and Linux
x64. It uses standard GitHub-hosted runner labels and runs Gradle tests only;
it does not publish artifacts or download a TotalCross SDK. Normal Gradle
wrapper and dependency resolution still requires network access unless the
runner has a populated Gradle cache.

Linux ARM64, Windows ARM64, and non-hosted Unix systems are not covered by this
matrix. Mobile device packaging and execution are also not covered: these
checks validate the shared Java tooling, not native SDK toolchains, emulators,
or physical devices.

To check an unsupported desktop architecture, install a JDK 17 and run from
`tooling-java`:

    ./gradlew test --no-daemon --max-workers=2 --console=plain

On Windows use `gradlew.bat` with the same options. To validate the Maven or
Gradle adapter against a local sibling-tooling repository, first publish the
Java modules to a disposable file repository:

    ./gradlew --no-daemon --max-workers=2 -PtoolingVersion=0.1.0-beta.1 \
      -PstagingRepo=file:///absolute/path/tooling-java/build/staging-repository publish

Then run the relevant consumer's release-mode tests using that repository.
Maven accepts `-DreleaseMode=true` and
`-Dtooling.repository=file:///absolute/path/tooling-java/build/staging-repository`;
Gradle accepts `-PreleaseMode=true` and
`-PtoolingRepository=file:///absolute/path/tooling-java/build/staging-repository`.
These commands validate local consumption only and must not be replaced with
registry upload tasks.
