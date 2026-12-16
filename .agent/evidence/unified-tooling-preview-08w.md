<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->
# Phase C.1 verification

Paths below are relative to $HOME/repos/totalcross-recovery-ab.
P is phase-c, X is phase-c-evidence and Y is phase-c1-evidence. Read
deliveries/totalcross-vscode-0.1.0-preview.7.md for installation and rollback.

## Installed preview 5

Source fddfa1c194a7247ea538a41f161927aee72281ed. VSIX SHA-256
c4d2f5dd74143217c1241e3d734de84780be41dbb0f634271849bd23f8ff947d.
The companion matches preview 4. The Central SDK 7.3.0 digest matches 08V.
Luna changes eb2f878 and 740751f were reviewed and adapted locally. The
latter's message exceeded the validator length on its private branch.
Integration replaced status string matching with explicit failures and
restores interaction on actual draw. It also checks OS-specific launcher
availability, active Maven bindings and a bounded nested project search.

In Y, use bash install.sh five jdt with the delivered VSIX as third argument
and a fresh label in place of five. Run bash run LABEL mv RUN in background.
Run bash check RUN mv, ../py/bin/python rpc.py RUN suite and
../py/bin/python ux.py RUN mv, then touch RUN/stop. Use unique names.
The installed five-smoke run passed. See logs/suite-five (45 passed),
logs/smoke-five-smoke, logs/ux-five, five-smoke/pixels.jsonl and
logs/package-five (node package.cjs, installed JS with a simulated VS Code
task and selection API). No device connection. The stale canvas retained
its generation and color, blocked a real browser pointer and regained input
after a new color. First failure, thrown constructor, other file errors,
component changes and bursts were exercised. No manual theme audit yet.

The four examples live in deliveries/examples-5. See logs/examples-maven.log
and logs/examples-gradle.log. The staged plugins produced both ARM variants.
Y/arm/run.log shows a missing ARM64 asset after 32-bit output. Y/arm2/run.log
shows both. Maven reported an asynchronous SDK telemetry class failure.
These were early results. The following sections supersede that checkpoint.

## Final local candidate

Keep all builds private. Only use preview 7 for new tests. Local iterations
share VSIX version 0.1.0. Logs in Y/logs/delivery-{five,six,seven} list the
source, file hash, companion hash and size. All seven archives passed CRC
and sidecar checks. See Y/verified-results.json and the 08R manifest at
dddfc35b3d7d3fde27062b5404b8067416fc8272.

- Preview 6 at cffa2908b797aa5de250ed90c594e09129ee1ea7 added native
  postconditions and stopped sending images to a hidden panel. SHA-256
  7255a3bdd654747502f52e8e6be79e00ee5e61a890cb6bf82c658949e21296db.
- Preview 7 at 94160423955232efea7b5ec4e3946ff3865bda3a removed the
  embedded registration value and refreshed Central discovery and the
  offline SDK catalog. The generator leaves registration blank. File
  deliveries/totalcross-vscode-0.1.0-preview.7.vsix is 1,263,048 bytes.
  SHA-256 d3a98191ea511fecc9e246202a7f0b232ad0adf95ba3e3d0ad341c34e8c0cc40.
  The last two companions match staged tooling-cli:all, SHA-256
  58da2136edf6d8087178e334c86e43e7a9162b3ae854653fe811915959779342.
- deliveries/examples-7/{maven,gradle} require no TotalCross build plugin.
  packaging-maven and packaging-gradle use local staged plugins and machine
  paths. Keep the stage and auxiliary VM assets private. No public resolution
  of these beta plugins is implied.

## Commands and project resolution

All 16 IDs survive. Create New Project is always visible. Preview and Package
require a trusted folder. Deploy to Device requires trust. Stop Preview
requires an active session. Conversion actions require matching project
context and trust. Maven reminders default off. Keep explicit confirmation
and rollback. Build, refresh, configuration, MainWindow and diagnostics are
panel actions. Run is a Preview alias. Both refresh IDs are callable. The
old transfer-and-run and reminder IDs stay hidden. Obsolete login and
registration triggers and the unused framePollInterval setting are gone.

Previously Package and Deploy started in folder zero and equated Gradle
with a wrapper of either OS. Now resolve the explicit URI or editor module,
the owning workspace, session and bounded search or user choice. Discovery
reads files without executing the build. See src/project-discovery.ts in
vscode-extension, Y/logs/discovery (10 tests) and Y/logs/seven-package
(installed JavaScript, simulated selection and task execution).

| Case | Local evidence and boundary |
| --- | --- |
| Maven, Gradle Groovy and Kotlin | Identify descriptors independently of SDK, tool and plugin. SDK alone can preview. |
| Nested, multiple roots, multi-module | Ancestor wrapper and selected module, picker for ambiguity. Search depth 3, 32 candidates. Mixed descriptors in one directory require disambiguation. |
| Tooling | Executable OS-specific script and wrapper properties, Gradle wrapper JAR, local PATH alternative. Windows branches simulated. |
| Package | Maven package binding or Gradle plugin and usable runner. No extra IDE build extensions. Literal output overrides supported. Dynamic scripts and inherited bindings may require manual execution. |
| Deploy | Existing complete Linux ARM or ARM64 package usable without compiling. Check executable, matching ELF VM, TCZ and safe paths. Missing or stale packages prompt before action. |

The SSH client uses the named NodeSSH export. Transfer and transfer with launch
are explicit choices. Verify the host fingerprint with the operator. Mocks
covered local selection and refusal paths. No connection to a device, live
transfer or remote execution was attempted.

Installed tests Y/logs/suite-seven-{smoke,gr} passed 46 each. See
logs/smoke-seven-smoke, logs/gr-seven, logs/accept-fresh-pointer-seven and
logs/ux-seven-smoke. JDT uses bin/main for this Gradle project. A prior
probe assumed build/classes. Another harness opened source over the panel
after a click. Reproduction in editor group one separated hidden-panel state
from a failure to recover. Current, waiting, error and unavailable states use
theme variables. CSS dims only stale content, reports the retained generation,
offers Show Problems and clears held input. Browser input was blocked until
a newer draw. The first failure had no old image. Manual light, dark,
high-contrast and assistive technology review remains open.

## Deployment and independent windows

SDK 7.3.0 treated mainwindow.jar containing sample.MainWindow as a library.
The diagnostic asks for a class named mainwindow. The case-sensitive name
mismatch caused TCZ-only output with SDK status zero. App.jar containing
demo.App produced native files. Changing a superclass alone did not reliably
make the SDK reject a fixture. Commit 0ef31c2 checks actual output, including
/n naming, nonempty regular files and changes in file identity, size or
mtime. Only a fixed VM matching the SDK byte for byte may remain unchanged.
File metadata alone cannot prove build provenance.

Y/logs/native-2 covers two invocations each for Linux, Windows, macOS,
Linux ARM (both widths), TCZ-only and the mismatched JAR. The latter failed
twice as required. A first attempt incorrectly rejected reused VM files.
Y/logs/pkg-c2 has positive builds. Its "stale" variant regenerated outputs.
Use logs/negative and negative-{maven,gradle} for real stale failures,
exit 1 in both plugins. Gradle TestKit expected earlier TCZ-only success
and was corrected in f07beab. VS Code runs the build task. CLI has no
independent native deploy command. Android and iOS output naming was
inspected in Y/{Android,IPhoneIPA}.javap only.

Y/desktop/windows-repeat.log and standalone-evidence/{maven,gradle}
show actual Java windows in an isolated Ubuntu ARM64 guest on Xvfb.
Both resized from 480 by 620 to 660 by 720, accepted input, changed on
external compilation, retained valid pixels after failure, recovered and
updated resources. Stop and restart left zero hosts and workers. Allow
10 to 13 polls of 100 ms for shutdown in this test. A 700 ms check was early.
Y/desktop/electron/README.md records VS Code Electron 1.151.0 with preview 5
and Red Hat 1.59.0. Palette launch drew dd3322, then a click drew 7711aa.
This complements the maintainer's Insiders preview 4 test. Preview 7 used
Server 1.150.0 and Chromium. No desktop preview 7 claim.

Y/desktop/native/README.md records a separate ARM64 native launcher test.
It returned 110 without a frame. A second run on display 77 with local
library lookup read the VM and TCZ but timed out without a visible image.
See native/trace77-summary. The role of missing /dev/dri remains uncertain.
No native platform has a qualified launch. The guest is stopped.

## Hygiene and release controls

The restricted recovery inventory covers historical and local objects,
including unreachable data. It cannot establish that all hits were public.
Y/triage.py and triage2.py reviewed 193 pattern records (133 literals,
50 key markers, 8 XML, 2 URL). Of the key markers, 46 involved dependency
tests, two runtime matching or self-test code and two generator or parser
markers. No operational access token was confirmed. A separate exact
comparison in Y/logs/final-key found a fixed generator registration value
in source v0.0.16 at e6fdae94e814437d0f7cf0746d8042dcce1f1164, the original
preview, release base and local previews 1 to 6. It was removed at c166ab0.
Zero matches in preview 7 and the checked staged Java archives. The issuer
must confirm public-default versus operational status. Revoke or rotate if
operational. Keep affected artifacts quarantined and do not disclose values.

Historical binary inventory includes 347 classes, 21 non-wrapper build
JARs, two legitimate wrapper JARs and Windows binaries from a VS Code
test tree. Keep the runtime SSH helper separate. Dependency test keys
alone do not justify rewriting. Retain source, notices and backups. Before
any separately approved cleanup, freeze references, verify private backups,
map affected reachable objects and paths, review an explicit removal list,
validate a clean mirror and block old refs and objects from reintroduction.
Require fresh clones after any rewrite. No history or remote changes here.

From Y with T set to the recovery root, P to its phase-c, X to its
phase-c-evidence and Y to its phase-c1-evidence, use a new tag for rebuilds.

    bash qualify NEWTAG
    bash nativecheck NEWID
    ../py/bin/python manifest7.py
    ../py/bin/python verify-release.py

The last two check retained stage-c2 and the current installed files.
Do not reuse existing run names. Logs java-c2, gradle-c2, invoker-c2,
consumer-c2, more-c2 and release-check cover 94 Java, 19 Gradle, three
Maven unit tests, one Invoker integration, plugin validation and Portal
metadata. Isolated consumers matched the staged artifacts and exited
without survivors. Maven was seeded without com.totalcross. Gradle reused
isolated public dependencies. Published Central SDK 7.3.0 SHA-256
c742dfb2093c57a99ca3adc126077883d98b71809acdad4e7f920c2a0fa08bc6
matched Maven and Gradle caches. Annotations 1.0.0, classifiers, marker
POMs and 42 staged files passed the metadata and hash checks. No local
paths or snapshots in verified metadata. Local signing rehearsal only
(logs/signatures). Header tests passed 20. npm audit reported zero known
vulnerabilities. Seven dependency test inputs from xml-js, safer-buffer
and cpu-features were excluded. See logs/verify-seven for runtime checks.

Review of tooling-validation.yml and publish-vscode-extension.yml was
static. No workflow was dispatched. Check tag, ref, prerelease flag,
publisher rights, namespace, real signing and clean public consumption
at the authorized release step. Eight JDK digest files matched in 08V.
Only both macOS ARM64 catalog JDK archives were locally hashed and run.
The guest used a separate Linux ARM64 JDK. Windows, Linux x64 and Intel
Mac remain open. Keep SDK 7.3.0 and the cached public-first bridge with
fallback only on absence. Requalify show(String) against a published
7.3.1 before dropping any compatibility path.

## Comparison with preview 4

Use Y/paired.json and Y/metrics.json. The order was 4, 7 then 7, 4 after
stopping the VM. The fresh-* and reverse-* directories contain samples.jsonl,
pixels.jsonl and JVM probes. Each ran the same Maven source, 360 by 592
canvas, JDK, SDK, Red Hat Java and headless VS Code Server. Observe center
RGBA changes using the browser clock. Times include editor automation.
The output boundary is Panel.class mtime. The browser probe cannot measure physical display latency. Exclude two warmups in series above ten observations
per run. Times are median and nearest-rank p95 in ms. The JSON adds
population standard deviation. Use new run names for reproduction.

    cd $HOME/repos/totalcross-recovery-ab/phase-c1-evidence
    export Y="$PWD"
    bash perf control NEWCONTROL
    bash perf seven NEWSEVEN
    ../py/bin/python stats.py NEWCONTROL NEWSEVEN
    ../py/bin/python aggregate.py

The last command checks the four retained series for pixel and time matches.
Each burst saves five times. Restarts include starting a fresh worker.

| Operation | n per build | Preview 4 | Preview 7 |
| --- | ---: | ---: | ---: |
| Component selection | 80 | 47.58 / 56.70 | 49.90 / 60.24 |
| Save to output | 32 | 708.68 / 720.42 | 711.71 / 718.55 |
| Output to canvas | 32 | 20.28 / 23.75 | 21.52 / 27.93 |
| Save to canvas | 32 | 728.55 / 742.30 | 733.15 / 740.90 |
| Last burst save to canvas | 16 | 617.40 / 632.70 | 618.05 / 630.30 |
| MainWindow refresh | 10 | 498.56 / 506.84 | 496.61 / 508.10 |
| Warm restart | 10 | 522.24 / 535.21 | 525.65 / 564.08 |
| Pointer with refresh between samples | 12 | 15.15 / 21.80 | 21.35 / 33.50 |
| Consecutive pointer events | 40 | 15.65 / 24.30 | 16.95 / 21.80 |

Y/steady.py alternates two colors on each click without a component refresh.
See steady-seven and steady-control. The extra median delay was 1.30 ms
in this test and 6.20 ms in the smaller interleaved test. The difference
requires further attribution before making a responsiveness guarantee.
Y/logs/final-check confirms 35 installed scripts match the VSIX in three
profiles and the final isolated sessions stopped.

The first selection p95 comparison was 59.82 vs 81.98. Reversing order
gave 52.49 vs 54.76. Selection standard deviation increased from 4.72 to
9.10 overall. Avoid claiming a speedup or statistical equivalence. The
earlier six-score run under VM memory pressure had 90.6 / 388.2 selection
and 29.4 / 130.6 after compile. Preserve that adverse result separately.
A direct companion starts the worker. No second companion JVM is needed.

Process data in metrics.json is [CPU percent of one core, end RSS MiB,
matched PIDs, initial count, final count]. The first paired runs show
idle host 0.53/157 vs 0.36/201, renderer 4.36/486 vs 3.97/549, JDT
0.25/780 vs 0.27/967 and worker 2.74/69 vs 2.03/94. Active host CPU
13.83 vs 13.62, renderer 26.81 vs 26.87 and JDT 27.75 vs 28.48.
The worker stopped before the final activity sample. Use logs/paired for
its within-session counters. During edits it used 1.34 to 1.70 percent
and 91 to 94 MiB on 4, 1.51 to 1.55 percent and 91 to 96 MiB on 7.
Hosting, browser probes, shared pages, GC and importer activity preclude
a reliable total incremental attribution. Do not sum these as extension cost.

Each active sequence made about 7,000 observed class stat calls. None were
observed during the five-second idle window. In phase-c1-lab at
ed9c7b53f568c0b69b676dcbf3de86c5d3d96bfd, adaptive observation reduced
7,004 calls to 3,872 and host CPU time from 6.400 to 6.174 seconds versus
preview 5. Output latency was 19.17 / 25.65 vs 21.89 / 23.64. Burst p95
rose to 49.07 from 20.64. Keep the bounded 220 by 5 ms strategy.

With server readiness and four seconds of import before preview, the two
first draws took 788 and 1,029 ms on 4 versus 966 and 1,010 ms on 7.
Y/logs/start-seven-smoke shows about 5.5 s when opening sooner. Earlier
X/discovery14 and discovery15 measured 4,333 and 4,068 ms to resolve the
first Java model and 45 and 44 ms to request it again. Continue progress
feedback and session reuse with structural invalidation. Do not eagerly
launch a JVM for an unrelated folder. Red Hat model preparation depends on
its import lifecycle. A longer-lived cache requires measured invalidation
tests across classpath and JDK changes.

## Java providers

See Y/providers/REPORT.md for release hashes, configuration and J02 to
J06 observations. J01 is the main installed suite. The Microsoft pack
0.31.2026101207 activates Red Hat 1.59.0 with API 0.14. The full installed
pack and preview 7 passed logs/smoke-fresh-pointer-ms. When Oracle was
disabled alongside Red Hat only the latter activated. A disabled Oracle
alone did not provide the expected capabilities. No simultaneous language
servers were required.

Oracle 27.0.1 needed Java 21 or newer to start. We used JDK 26 for the
server and 17 for the project. It exported version and apiVersion. Explicit
jdk.workspace.compile produced Maven target/classes and Gradle
build/classes/java/main with and without the TotalCross plugins. Plain
Maven and Gradle saves did not reliably emit classes. One plugin-backed
Maven fixture did. Invalid source and repair changed diagnostics. Explicit
builds copied resources. Maven test output was distinct. Gradle test
emission, generated sources, JPMS and equivalent classpath events remain
unproven. The production model needs Red Hat's public project API.

Isolated worktree c1-outputs at afaddea333e543611a8efff31fdab6f43717e623
consumes an explicitly accepted .preview-lab.json with JDK, output directories,
source roots, resources, module path and runtime classpath. SDK digest is
mandatory. Y/models resolves Maven dependency:build-classpath and Gradle
printPreviewPaths once, including compilation (2.329 s and 5.125 s). No
TotalCross plugin or Java extension was needed. Y/external.py checks fresh
pixels, an invalid edit, repair and manual refresh. A failed external build
retained pixels in waiting state without automatic compiler diagnostics.

| Lab scenario | Selection median | Save to class | Class to frame | Save to frame |
| --- | ---: | ---: | ---: | ---: |
| nojava-mv, external Maven compile | 44.87 | 1644.06 | 27.83 | 1671.55 |
| nojava-gr, external Gradle continuous classes | 46.90 | 364.23 | 24.90 | 386.55 |

These are 14 selections and eight successful saves each in ms. Different
compilers and project import conditions limit comparisons. Gradle's first
frame took 1,134 ms. Maven was already open. See metrics.json for resource
windows. The lab does not start a build on save. With Oracle and this
explicit model, oracle-proof showed correct App and Panel colors, unchanged
class after 7.5 seconds and a new color 5,398 ms after jdk.project.compile
(one sample). Its first frame took 1,361 ms. An active Java process during
the idle window was still importing. No comparable Oracle idle claim.

Keep Red Hat Standard as the beta integration, standalone build plugins
independent, explicit outputs experimental and Oracle unqualified. Prefer
capability inspection and extension-change notification with a user choice
before activating any alternative. The lab can open the recommended listing
or defer, and offers existing outputs only with a model. No auto-install,
provider setting, provider interface or new BSP server. Revisit BSP only
with a supported existing server exposing the needed outputs and events.

Y/logs/more-profiles contains the J04 check with installed preview 7. With
no provider it reported Red Hat absent and an unavailable panel. In the
separate Oracle lab Y/modelchange.py added Commons Lang 3.17.0 to a Maven
fixture. Neither a save nor the observation one second after the explicit
compile returned showed StringUtils in the class. A Maven Classworlds
launcher was observed among server descendants during that window.
This does not attribute every compile to a specific compiler. An external
offline Maven compile, regenerated runtime classpath and new session
produced the expected 7799cc pixel. See changed-oracle/model.log and
changed-oracle/pixels.jsonl. A user-supplied model requires explicit
invalidation and refresh after structural edits.

## Animation under instrumentation

From Y, run bash motion7 NEWRUN with a unique run name and the isolated
fixture. See animate.py, probe/main.js, page.cjs and motion-seven for paint
timestamps, received worker frames, delivered messages and distinct sampled
canvas colors. Six seconds per timer, timestamp in RGB, six pointer events
per setting. No physical vsync measurement. Duplicate paints, coalescing
and different sampling boundaries prevent an exact obsolete-frame count.

| Interval | Paints | Worker | Delivered | Distinct | Changes/s | Age median / p95 ms |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 33 ms | 342 | 348 | 330 | 171 | 28.50 | 8.7 / 14.8 |
| 16 ms | 631 | 637 | 572 | 317 | 52.83 | 8.7 / 23.1 |

Pointer medians were 15.15 and 19.25 ms. The 33 ms test included a 90 ms
outlier. Worker CPU and RSS were 6.2 percent and 201 MiB then 11.2 percent
and 213 MiB. Host CPU reached 99 percent and the instrumented renderers
145 percent at 16 ms. Probe cost is included. Under VM pressure the earlier
motion-six run reached 26.83 and 36.83 changes/s. A 100 ms consumer saw
45 deliveries in five seconds on 7. During three hidden seconds 326 frames
reached the host, zero reached the panel, then 272 were delivered in three
visible seconds. Preview 5 had delivered 282 while hidden. Worker cost
remains. An inline weakly held UpdateListener produced zero further changes
in three seconds. Holding the listener strongly yielded 155 changes.
The SDK stores weak references. No specific collection event was traced.

## Gate disposition

P0 for publication is the issuer decision on the historical registration
value, followed by any required revocation. Reject any claim of native
support without a launch check. P1 includes target host and theme tests,
pointer and animation cost, independent release signing, channel ownership
and clean public installation. Java tooling and CLI, Maven, Gradle and
VSIX have local evidence only. Standalone and integrated preview passed
the scoped exercises. Native launch and SSH remain unqualified. Defer
new providers, BSP, SDK 7.3.1 integration and IR. No component is cleared
to publish. Return to the maintainer before further scope or Phase D.
