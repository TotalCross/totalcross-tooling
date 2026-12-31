<!--
Copyright (C) 2019-2021 TotalCross Global Mobile Platform Ltda.
Copyright (C) 2022-2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->

# Changelog
All notable changes to this project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

### 1.0.0

- Follow external creation, replacement and deletion of the Live Preview
  configuration. Refresh reads the current file in every compilation mode.

- Check explicit classpath entries and stop the previous worker when
  configuration fails. Reject duplicate keys in totalcross-preview.json.
- Accept an optional UTF-8 BOM and require a JSON object.

#### Tooling 3.0.0 integration

- Bundle the 3.0.0 companion and use the 3.0.0 Gradle plugin by default
  for project creation and Maven conversion. Existing builds retain
  their configured versions.

#### Preview 12 (0.1.0 pre-release)

- Recognize compatible SDKs from local metadata and required preview
  capabilities, including later releases and development builds.
- Check all resolved paths together, including configured dependencies.
  Reject conflicts and invalid archives with recovery instructions.
- Detect SDK replacement and stop a rejected runtime. Keep the previous
  image disabled until Preview can display a valid frame again.

#### Preview 11 (0.1.0 pre-release)

- Preserve letter case, punctuation, Option and AltGr text in Live Preview.
  Accept committed composition text through an editable browser target.
- Pair releases with the original press when Shift changes, clear held keys
  on focus loss and allow Tab to leave the panel.
- Accept the verified 7.3.1 SDK alongside the 7.3.0 minimum. Keep the
  Preview 10 Java companion and reject unknown SDK binaries.

#### Earlier previews

- Canonical `TotalCross: Preview` now follows the active compiled Java
  `MainWindow`, `Container`, or `Control` through the authenticated host/worker
  pipeline. Invalid selections blank the panel without replacing a healthy
  worker, and successful builds re-present the active class.
- Preview configuration is project-owned in `totalcross-preview.json`; MainWindow
  selection, explicit reload, panel-close shutdown, and serialized panel revival
  use the same lifecycle manager.
- `TotalCross: Preview` now runs its Java coordinator and worker headlessly,
  propagates the headless settings through the build launcher for compatibility
  with already published plugins, serializes overlapping start/stop requests,
  and confirms bounded process-tree shutdown before discarding the preview
  session.
- New projects now use the Gradle Wrapper and `com.totalcross.application`.
  The default released plugin version resolves from public repositories;
  existing Maven-only workspaces remain supported for packaging and deployment.
- Legacy TotalCross Maven projects can be converted through a one-day,
  per-workspace Gradle migration reminder or the `TotalCross: Convert Maven
  Project to Gradle` command. Conversion preserves the POM until Wrapper
  validation succeeds, keeps activation keys out of build scripts and metadata,
  and can be retried with an available released Gradle plugin version.
- Gradle packaging uses the project Wrapper. Mixed Maven/Gradle roots require a
  migration decision, while Gradle Linux ARM package output is deployed from
  `build/totalcross/install/linux_arm`.

## [0.0.15] - 2021-04-27
### Changed
- Use https instead of http when connecting to our repository to improve security.

## [0.0.14] - 2020-11-26
Updated README

## [0.0.13] - 2020-08-05
### Added
- Now uses the new `totalcross-core` function to get the latest version of `totalcross-maven-plugin`.

## [0.0.12] - 2020-08-05
### Changed
- Hotfix: changes totalcross-maven-plugin version to 1.2.0.
  - this version of totalcross-maven-plugin has a bunch of improvements such as capability of easily packaging totalcross libraries and import them to projects.

## [0.0.11] - 2020-07-14
### Changed
- Hotfix: change totalcross-maven-plugin version to 1.1.5

## [0.0.9] - 2020-07-14
### Added
- Ask to collect anonymous data.

## [0.0.8] - 2020-06-11
### Changed
- Removed Login and Register.
