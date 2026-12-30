<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->
# 08ZB · Preview 12 SDK compatibility and qualification

December 30, 2026. Phase C.2, local manual evaluation only.
Branch codex/preview12 starts at eb94224ea6b1970cb546eb29bfc5c97fe3577b17.
The extension change is 5fbe2c361682972ce0ed935bf19b3b2c12c7c6ee.
Build from ca45c1cde2984bbf223d710bef38a0d24e91bb1f. Release record 08R
is at 2d7cfbd55a92bb38fedad74b6671ba119eea52b4. Use the sibling
$HOME/repos/totalcross-recovery-ab/preview12-evidence (E).
Its deliver directory contains all review paths below. Preserve Preview 11,
its profiles and all previous SDK homes. No Phase D action is authorized.

## Origin and boundaries

The earlier JDT output experiment afaddea333e543611a8efff31fdab6f43717e623
and report 08W lines 295–299 required a verified SDK. Inspect
`git show 33df2e3c60579af0253f9b00ea82fca9e9d7a80b:vscode-extension/src/ide-model.ts`.
That change brought a filename match and Central 7.3.0 SHA-256 check into
production model discovery. Keeping qualification free of local substitutions
is a plausible motivation. The record does not establish a permanent security
requirement. In 08ZA the first P11 distribution passed alignment but the IDE
blocked 7.3.1. Commit 83c81cf5080f51c9d6f743cec7cb1636277ff2bd admitted the
second digest. The tests then excluded working development builds. Even the
two pins applied before additional configured paths joined the classpath.

| Layer reviewed | Decision |
| --- | --- |
| ide-model.ts and preview-commands.ts | Replace the dependency byte list. Inspect the same merged paths as preview-worker.ts. |
| ToolingCli, PreviewWorkerSession, ReflectiveRuntimeBridge | No equivalent digest gate. Keep the real runtime adapter unchanged. |
| TotalCrossMojo and TotalCrossPackageTask | Coordinate, selected version, Java target and distribution resolution serve packaging. Keep them intact. |
| project-generator.ts and migration/gradle-renderer.ts | Emit the selected coordinate and target. No digest admission rule. |
| JavaCompatibilityPolicy and SdkVersionCatalog | Target policy, stable metadata selection and cache checks are separate from accepting a project's runtime. |
| ArtifactInstaller, ChecksumVerifier and JDK downloads | Keep expected download digests. SdkDistributionResolver separately checks HTTPS archive paths and layout without a pinned ZIP digest. Review this existing limitation separately. |
| verify-vsix.js, 08R, agent 2 gates and tools/test-tcz-libraries.py | Keep exact hashes for packaging, known inputs, licenses and regression fixtures. |

## Runtime decision

Workspace trust remains required. Java Standard mode supplies project outputs,
classpath and module path. Merge configured entries, resolve aliases, reject
shadowing markers and require one SDK. An unrelated archive with a plausible
filename cannot establish identity. Match com.totalcross:totalcross-sdk in
embedded Maven POM or properties, or a recognized SDK implementation title
with version. Reject contradictory versions. Cross-check reported Maven
attributes against the selected file when available. The observed Gradle
model supplied paths and scope, so artifact metadata matters. An unversioned
classes directory alone cannot qualify. Use a versioned JAR for local builds.

The numeric base must be at least 7.3.0. Optional development qualifiers,
including SNAPSHOT and release candidates, are accepted on that base. There
is no upper version list, remote lookup or new dependency. A later SDK
must still implement the contract. The JDK 17 helper PreviewSdkProbe ships
inside the extension. One headless process at discovery reads paths via stdin
on a private classpath with a 15 s timeout and 128 MiB heap. It validates
archive entries, CRCs and a 256 MiB expanded bound. XML external access and
document types are disabled. A platform-parent loader resolves SDK types
without initialization, ignoring manifest classpaths during inspection.

Check PreviewBootstrap.start, the sink interface and present method, frame
dimensions, stride, density and pixel copy, session resize, pointer, key and
close, window access and repaint, Control and Container. Check public method
shapes including static status and return types. The worker does not dispatch
pumpEvents in this path. The actual session determines show(String) support.
The frozen bridge discovers the method once per session. Only absence
selects the legacy adapter. A thrown public call must propagate. Both SDKs
used the legacy route. Separate doubles passed both paths and the thrown-call
case. Private launcher, event loop, synchronization and window internals
remain runtime dependencies even with public show. Binary shape alone
cannot guarantee future behavior.

Watch model and runtime changes, including the selected external SDK.
Refresh compares device, inode, size and modification and change times.
Manual mode can rediscover explicitly. Normal paint and input do no archive
inspection. A failed SDK model now stops the previous worker and leaves the
old image disabled. Recovery can proceed on another change. Early trials
caught a surviving worker before this correction.

The retired pins proved byte identity for two dependencies. A forged JAR can
satisfy the replacement policy. Trust the project, its JDK and dependency
source before execution. The probe is no sandbox and cannot prevent deliberate
replacement races or control the real loader's transitive manifest entries.
See publication/preflight.md for residual risks and release checks.

## Inputs and results

One VSIX, 0.1.0 pre-release, SHA-256
4b9b38a91ef1adf4421b12142d034bb62f70150caf16cd85d297eddc72ab51ce.
A clean offline rebuild matched byte for byte. The 390 entries contain two
additions and seven replacements against P11. No lockfile change. The CLI
3.0.0-beta.1 SHA-256 remains
523516a2391a4c130bb1c5ab7ab725fd6e897b6fae9240ef4d4f988fd25397f2.
All 46 primaries match, including KnowCodeXML 2.0.0. The joint set adds four
SDK files. Both distribution gates passed. Deliberately incorrect companion
and VSIX hashes failed. See AGENT-2.md and evidence/checks.

- Central SDK 7.3.0 SHA-256
  c742dfb2093c57a99ca3adc126077883d98b71809acdad4e7f920c2a0fa08bc6.
- Definitive SDK 7.3.1 from Packages run 52668610488, artifact 18207580816,
  commit 7dfbfc93fa6123dd651dcdc997927595c0066c27. JAR SHA-256
  ebda1853b99d9fd9a240d35af4189f8f032f2a870b8496be4c4d9e4c8cee8241.
  The distribution and nested ZIP were checked against local release evidence.
- Existing local 7.3.1 build from sdk731-approved611, SHA-256
  4cfa901496e20101d79ba78e73580f865bddb157a78ff7b685eed4ffc6e789a2.
  No SDK source or published binary was changed.

The packaged extension passed 17 direct matrix cases. A single running
Gradle project also exercised 19 transitions using a neutral runtime.jar
and a configured conflict. Seven compatible inputs rendered the expected
current canvas pixel dd3322ff in new worker generations. These were the three
real inputs and test fixtures 7.3.2, 7.4.0, 7.4.1-SNAPSHOT and 7.4.0-rc.1.
The fixtures only exercise a retained contract. They stay in E/matrix-inputs,
outside normal caches and the review ZIP. Six failures stopped the worker
and blocked the stale image. All six repairs restored output.

| Rejection | Evidence in evidence/matrix |
| --- | --- |
| 7.2.9, truncated JAR, foreign JAR, missing session, wrong key signature, multiple SDKs | cases.jsonl and sealed-contract.json |
| Renamed foreign JAR, bad CRC, inconsistent metadata, XML document type, wrong project coordinate | sealed-contract.json |

On each official SDK the server suite passed 63/63. Each also passed 19
browser Edit checks, 15 simulated input checks, six installed keyboard
checks, six H2 protocol and two host recovery checks, eight orientation
checks and 12 PNG/RGBA density and interaction combinations. Covered
composition, failure suppression, refresh and restored content. KnowCodeXML
returned the expected semantic press callback. Five focused TypeScript tests,
four parameterized probe tests per SDK and 17 governance tests passed.
Offline Maven and Gradle imported and rendered. Fresh Package builds
recompiled two Maven projects and forced all 14 Gradle tasks across four
builds. Twelve ARM and ARM64 App.tcz outputs passed verification. The initial
cache replay is excluded. SSH transfer and launch used loopback only.

## Sequential comparison

Same Mac arm64, JDK 17, SDK 7.3.0, local VS Code Server 1.150.0,
Red Hat Java 1.59.0, headless Chromium and matching projects. Measure
editor open or source save to the expected canvas pixel. Alternate Panel
and Tile. Use a different color for each save. Exclude ten selections
and two saves per series. Values below are median / nearest-rank p95 in
milliseconds. Variability, maxima and process observations are in
evidence/benchmark. The scripts compute population standard deviation.

| Operation | P11 | P12 |
| --- | --- | --- |
| Maven switch, 100 | 42.06 / 46.05 | 41.19 / 44.68 |
| Gradle switch, 100 | 41.31 / 44.55 | 42.45 / 45.21 |
| Maven save, 12 | 731.90 / 740.00 | 731.85 / 739.30 |
| Gradle save, 12 | 728.60 / 739.80 | 731.45 / 737.70 |
| Maven reopen, 8 | 433.10 / 583.44 | 575.34 / 584.21 |

P12 median save to class mtime was 713.23 ms on Maven and 713.31 ms on
Gradle. From that proxy to canvas it was 19.47 and 17.01 ms. Medians are
independent. No switch exceeded 48 ms. The largest cost observed was
142.24 ms more at median warm panel reopen. New discovery starts a short
JVM and reads the archive. The measurement includes other startup work
and cannot assign the whole delta to the probe. Retain per-model validation
to avoid sharing stale decisions across sessions. There was no sustained
latency increase of that size while editing. Worker peak sampled RSS was
472.5 MiB on Maven and 495.9 MiB on Gradle for P12. Series sampling excludes
the short probe. Initial request times include Java setup and have only
one sample each. See startup.json. Tail estimates on 8 or 12 trials are
maxima. Canvas observation cannot measure native display scanout.

## Reproduction and handoff

In E use JDK 17 from ../manual-preview-8/runtime/shared/zulu-17.jdk/Contents/Home
and put its bin on PATH. Keep the original result directories read-only
during review. In vscode-extension after compile run the focused checks.

    node node_modules/mocha/bin/mocha.js --ui tdd out/test/suite/preview-sdk.test.js
    PREVIEW_SDK_JAR="$E/matrix-inputs/official730.jar" python3 -B tests/test_preview_sdk.py -v
    PREVIEW_SDK_JAR="$E/matrix-inputs/official731.jar" python3 -B tests/test_preview_sdk.py -v

From E the following verify or recreate independent outputs.

    bash -e repeat-build
    python3 verify12.py
    (cd package-lab && python3 validate-packages.py)
    ../py/bin/python launch.py stable --check
    ../py/bin/python launch.py insiders --check

In a fresh lab with the same server license, cache layout and private test
profiles, replay the recorded commands. Use fresh run labels to avoid
overwriting existing evidence. Run performance series alone.

    bash scenario twelve matrix closed-swap matrix.py
    bash flow12 twelve 730
    bash flow12 next 731
    bash replay
    bash check-install
    bash future/run
    bash cycle
    python3 startup.py

See evidence/package/COMMANDS.md for fresh builds. In a copy of the extracted
ZIP run `shasum -a 256 -c SHA256SUMS` and follow evidence/README.md to
recompute summaries independently. The server harness uses known fixtures
with trust prompts disabled. Restricted-workspace rejection was separately
tested. Desktop profiles keep trust enabled. Use the two Open-Preview-12
launchers in E only when ready. Stable 1.150.0 uses 7.3.0 and Insiders
1.152.0-insider uses 7.3.1. Both installations were checked by CLI.
Desktop interaction, physical keyboard and native IME, other OS versions
and device deployment remain unverified. No signing, publishing or upload.
