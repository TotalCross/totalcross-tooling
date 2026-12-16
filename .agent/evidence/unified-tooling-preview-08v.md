<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->
# Phase C local qualification, December 16, 2026 UTC

## Anchor and decision

Local evaluation approved by the supervisor. Public release is on hold.
No push, publication, CI dispatch, SDK edit, credential change or Phase D
action was performed. The branch release/0.1.0-beta.1-phase-c in
$HOME/repos/totalcross-recovery-ab/phase-c is an independent
candidate. T denotes its parent. X denotes T/phase-c-evidence.

- Base 3f1886618a7d7c7104d20ea355522f1e67c60880.
- Final executable source ff46aba891ea345916c1fab4476949b3cfd15dab.
  Later commits only reconcile evidence and documentation. In particular
  the conversion wording in the packaged README predates c52432f.
- [Manifest](../reports/unified-tooling-preview-pre-ir-beta-1-manifest.json)
  records exact hashes for stage-h, both markers, companion and preview 4.
  It replaces the old 08R snapshot. No SDK source commit is asserted.
- [Plan and earlier builds](../plans/unified-tooling-preview/08v-phase-c.md).
  See T/deliveries/totalcross-vscode-0.1.0-preview.4.vsix, its .sha256,
  adjacent .md and examples-4. Keep all four packages. They share numeric
  version 0.1.0, so compare on separate profiles. Reserve 0.2.0 for stable.

## Implementation and failure boundaries

In the extension, Red Hat Java supplies Standard-mode readiness, production
roots, per-entry outputs, test flags, runtime dependencies and project JVM.
The companion is on the worker JVM classpath. The extension hosts the V1
connection on loopback. It reads the Java model again on configuration
and import changes. Modulepath entries join the runtime classpath. Strict
JPMS isolation has not been established.

An IDE save invalidates the current intent. Watchers and temporary 5 ms
checks on saved names cover the JDT build window, followed by backoff.
There is no continuous high-rate reconciliation at rest. Directory events,
nested classes, changing stamps, diagnostics and ECJ error markers inform
the decision to try a render. This is conservative for direct references
and cannot prove arbitrary transitive or delayed diagnostics are complete.
The worker uses child-first application loaders and a session-bound SDK.
A synchronous SDK repaint fence precedes promotion. The worker coalesces
animation frames separately from commands. The webview retains one posted
frame and one replaceable frame and checks the revision before painting.
Binary RGBA is the measured path. PNG remains available for compatibility.
The ordinary V1 limit is 4 MiB. Negotiation permits bounded 32 MiB frames.
No shared memory or additional compiler was introduced.

Container and Control selection and ordinary class reload reuse the worker.
Changing or reloading MainWindow and replacing runtime archives may require
a new JVM because the session owns their classes. A superseded discovery
result used to open App while Panel was active. The final cold-switch run
showed blue first. During a later save, switching to Tile produced no
obsolete Panel color. Two-file edits and deletion/recreation passed.
A failed generation held the previous color. A distinct repair in final13
arrived after 489.3 ms in one trial. Do not use rich6 repair timings since
status updates can repeat an old color. Its four invalid-source cases and
one dependent-class error did retain the prior image.

SDK 7.3.0 from Maven Central matches the manifest in the direct download,
isolated Maven consumer and Gradle cache. The annotations relocation also
resolved from Central. The SDK lacks PreviewSession.show(String). Bind the
capability once and isolate the simulator fallback. Public invocation errors
propagate. Future API tests use doubles. Neither preserved SDK 8b386279 nor
Tooling 12208aad was used for qualification.

## Performance evidence

macOS 27.2.1 ARM64, Zulu 17.0.12, VS Code Server 1.150.0, Red Hat Java
1.59.0, isolated private profiles and headless Chromium. The installed
VSIX ran in the official server. Browser automation sampled getImageData
at the actual webview canvas center on frame/status events. The harness
serves official webview bootstrap assets locally. This detects distinctive
sentinels, without certifying every pixel, the compositor or desktop Electron.

Use X/timing-results.txt, startup-results.json, RUN/samples.jsonl,
RUN/pixels.jsonl and X/logs. Values below are median / nearest-rank p95
in milliseconds. Discard two warmups in series larger than ten. Standard
deviations are in the text summary. Compile is the interval from immediately
before document.save to class mtime. It includes IDE scheduling, writes and
compilation. Post includes settling, rendering, transport and presentation.
Clocks use local wall time. Percentiles are independent.

| Operation | Adapted historical | Preview 1 | Preview 4 |
| --- | ---: | ---: | ---: |
| Editor selection | 54.1 / 70.8 | 46.0 / 53.1 | 46.7 / 50.8 |
| Save to output | 714.3 / 725.7 | 647.6 / 706.9 | 710.5 / 727.1 |
| Output to pixels | 19.9 / 23.5 | 78.4 / 123.8 | 20.9 / 27.1 |
| Save to pixels | 733.2 / 749.2 | 687.1 / 825.0 | 732.1 / 750.4 |

Historical and preview 1 are from timing1 with the same IDE and Maven
fixture. Historical uses T/original at 2fa518fdb7edfd4336e9f3493686a8b8c2df2542
and an explicit show plus HTTP PNG pixel polling every 4 ms. It lacks the
original webview. The historical 39.51 ms persistent-javac control in 08S
cannot predict JDT save latency. Preview 4 uses final13 on the same machine,
sources, JDK, SDK and 360x592 viewport. Counts for selection were 22, 238
and 80. Counts for spaced edits were 12, 22 and 30. The post-output median
is within 6% of this historical control. The change from preview 1 aligns
with the targeted observation experiment timing2 (19.8 / 22.9). Build
scheduling dominates total time. The proposed 100/150 ms median/p95 user
targets were missed. No end-to-end historical speedup is established.

- Eight five-save bursts finished in 616.2 / 625.8 from final save and
  20.9 / 23.3 after final output. The intermediate rich6 Auto Save test
  measured 817.2 / 834.5 from the IDE saved event, 21.1 / 26.1 after
  output (eight edits). These trials are descriptive.
- final13 pointerdown to changed pixel was 15.8 / 25.3 (12). Ignore mv8
  clickToPixel because its start included browser dismissal automation.
- Five warm cycles measured 516.9 / 687.2 start, 525.9 / 543.5 stop,
  491.4 / 503.3 current MainWindow refresh and 512.6 / 522.6 return
  from a component. Two distinct MainWindows on rich6 took 518.1 / 548.1
  across ten measured switches. Initial requests on fresh profiles after
  serverReady took 4583.5 ms on mv12 and 5193.3 on gr12. The cold target
  is missed. The first Java API probe in discovery14 took 4332.6 ms.
  Subsequent queries took 51.5 / 54.6. This probe includes harness I/O.
  Its early reader missed file creation and the timestamp was recovered
  directly from the request and canvas. Repeat with discovery15.
- final13 worker CPU was 4.83% during selection and 1.12% while editing,
  ending at 93.2 and 71.2 MiB RSS. Discard its idle interval spanning two
  PIDs. discovery14 measured 1.13% idle and 64.0 MiB over eight seconds.
  These are worker-only figures using one core as 100%.
- anim13 ran a 45 ms SDK timer. There were 123 distinct visible changes
  in six seconds, then 46 in five seconds with a synthetic 100 ms browser
  stall per frame. Final Panel selection remained correct. Worker RSS
  reached 184 MiB. This is an animation sample, not maximum capacity.
  The earlier update-listener-only experiment produced one change then
  stopped. Its behavior without a timer remains unresolved.
- The earlier preview 2 sustained run mv8 verified 205 distinct pixels and
  increasing generations in one PID. After warmup, save 956.4 / 971.1,
  compile 933.3 / 947.8, post 22.4 / 27.5. Worker CPU averaged 1.62%
  over 210 seconds including probes. RSS peaked at 123.1 MiB at sampled
  checkpoints, ending at 106.0. After 32/96/160/205 edits, three application
  loader entries, 33 threads, one WinTimer stack and 46 descriptors remained
  at each checkpoint. After explicit GC, used heap went from 12801 to
  12988 KiB and used metaspace from 8169 to 8610 KiB. Reserved metaspace
  was 1114112 KiB. Final jstat recorded 42 young collections (28 ms)
  and five full collections (37 ms), including diagnostic GCs.
  X/mv8/jfr-summary.json covers edits 32–96. Weighted allocation samples
  totalled 482 MB, including 277 MB in int arrays. These are estimates.
  Four loaders remained after final13 selections and edits. Retention,
  sockets and native allocations merit longer profiling. This is no proof
  of leak freedom. Raw JFR and process logs stay private.
- discovery15 repeated the API measurement cleanly. First model 4068.0 ms,
  warm queries 51.4 / 197.6, first canvas after priming 707.6 ms, idle
  1.97% and 80.6 MiB. Priming shifts work and would require a separate
  UX decision. Avoid starting a redundant compiler or warming every project.

## Qualification by component

- Java tooling and CLI passed 90 tests on the local host. Gradle passed
  19 tests, validatePlugins and local validatePluginPortalMetadata with
  both marker links. Maven passed three tests and one Invoker build.
  Logs are X/logs/{java,gradle,maven,invoker}-h. Some Gradle tasks used
  up-to-date outputs. X/verified-results.json enumerates suites.
- X/logs/consumer-h, more-h and processor-h prove initial red, external
  change, selection, resource reads, failed compile, distinct repair and
  termination with zero surviving host/worker processes. Maven uses
  mvn compile totalcross:preview and subsequent mvn compile. Gradle uses
  totalcrossPreview then classes. A subproject JAR must be built as well,
  for example :model:jar classes --continuous. A deliberately failing
  annotation processor retained the frame before recovery. Older extra
  and more-g logs reproduce missing and stale JARs. 36130ce, 0f6720a
  and ff46aba address task ordering and session ownership. Maven reactor
  permutations and IDE annotation processor diagnostics remain partial.
  These tests sampled PNG output headlessly. The separate AWT window
  needs a graphical runner.
- Installed VSIX 4 passed 38/38 tests in each of mv12 and gr12, including
  conversion and rollback. The probe loads test files from the checkout.
  Extension activation, runtime and companion come from the installed
  archive. X/logs/smoke-{mv12,gr12}, suite-{mv12,gr12}, jar12 and multi10
  cover Maven, Buildship, plain Java with JAR replacement, and IDE output
  from a sibling module. jar12 measured a new color. Its immediate PID
  lookup could still see the retiring worker. Earlier smoke-plain7 used
  custom output. Seven focused TypeScript tests and 17 governance tests
  passed. npm-final recorded zero reported advisories on this lockfile.
  X/logs/profiles7 verified the 320x240, 360x592, 720x1280, 800x1280,
  1080x1920, 1920x1080 and logical 360x592 at 2x (720x1184) configurations.
  PNG fallback, keyboard transitions and all pixel formats have less
  end-to-end coverage than the RGBA/pointer path.
- The Build Server control X/logs/modes reproduced no changed class on
  ordinary save. Explicit Build project and an existing continuous build
  produced changed pixels. Preview left the external build alive. The
  extension never switches importers or starts continuous builds itself.
  User-started builds stay user-owned. Manual mode held the old image
  until refresh. IDE editing uses no Maven or Gradle subprocess in the
  extension save handler. Independent IDE builds can still happen.
- LegacyDeployService uses a separate JVM, explicit working directory,
  classpath and JDK, bounded capture (1 MiB), ten-minute default timeout,
  interruption and descendant termination. X/logs/deploy-h verified two
  TCZ successes, bad input exit 1 and Linux exit 1 with a TCZ but no
  installer. The Maven SDK JAR alone lacked the distribution etc tree.
  Native installation, Android toolchain discovery across machines and
  cancellation of arbitrary descendant trees remain unqualified.
- Java artifacts, source and Javadoc archives, Gradle metadata, marker
  POMs and the Maven plugin were staged locally. Maven used its source
  POM with the revision default. The SDK was never staged. The Gradle
  cache reused isolated Central downloads. Maven used fresh consumer
  caches seeded without com.totalcross. No effective SNAPSHOT or machine
  paths were found in staged metadata. Validate again on the actual
  release channel. Test signatures verified for all 42 files using an
  ephemeral local GPG identity. No official keys or signatures were used.
  Portal checks were local. Account ownership, remote validation and
  actual publication jobs remain unverified.
- The manual VSIX workflow builds the companion. The package was opened,
  checked against installed files and compared with the staged fat JAR.
  No bundled test trees, private-key files, source maps or workstation
  paths were detected. Required runtime files and license entries passed
  the package check. ssh2 retains its upstream public Ed25519 capability
  test vector in source. The scan cannot establish historical sanitization
  or provide a legal opinion. Retain the restricted 08S inventory privately.
- All eight Temurin checksum files matched. macOS ARM64 archives for
  11.0.28+6 and 17.0.16+8 were hashed, unpacked and both java and javac
  probed. Product tests used Java 17. No qualification is inferred for
  macOS Intel, Linux x64 or Windows x64. The Java CI matrix covers these
  targets in configuration only. Also rerun plugin, desktop, VSIX and
  native tests on each target. No remote execution was requested.

## Reproduction from the preserved private workspace

Run from X. Use unique labels in place of NEW, RUN, TAG. Retain prior
runs. Use the same private 1.150.0 server, local browser runtime, test
profiles, JDK 17 and isolated caches. Host scripts require the existing
server license acceptance. No system installation is needed. Never put
raw process arguments, auth files or browser profiles in a handoff archive.

    cd $HOME/repos/totalcross-recovery-ab/phase-c-evidence
    source ./env
    ../py/bin/python verify-release.py
    ../py/bin/python manifest.py
    python3 report.py
    bash qualify TAG
    ../py/bin/python apt.py TAG processor-TAG

For the archived package, install the desired VSIX in a fresh private
server directory using install.sh with the archive path substituted.
For a rebuild, use an isolated clone at the executable source hash. Use
npm ci --ignore-scripts in vscode-extension and bash repack NEW mv RUN
from X. This compiles and installs the VSIX, then runs the server.
In a second shell from X, run one scenario per host at a time.

    bash final-run RUN
    ../py/bin/python lifecycle.py RUN mv
    touch RUN/stop
    bash run NEW gr RUN2
    # In the second shell
    bash check RUN2 gr
    ../py/bin/python rpc.py RUN2 suite
    touch RUN2/stop

For sustained reloads use a new Maven host, bash check RUN3 mv, then
../py/bin/python sustain.py RUN3 mv. Use original.py RUN3 mv only after
stopping integrated preview. For animation use projects/animation with
its 45 ms timer, start.py RUN4 and animation.py RUN4 animation. After
each run touch its stop file and confirm workers.py reports an empty list.
The complete lab is private. Selected scripts and redacted results in
Downloads supplement the workspace and require the same dependencies.

## Gate and follow-up

P0 for public release is unresolved historical hygiene and authorization.
Keep original clones and vault isolated. Follow 08S for rotation assessment,
verified backups, controlled remediation and fresh clones. No open P0
was reproduced for basic local preview on this host. P1 covers cold Java
resolution, slow IDE compilation, remaining graphical, platform and native
checks, release signing and remote channel validation. Recheck delayed
diagnostics, library removal outside the workspace, fallback presentation
and longer resource retention before broad claims.

Keep the three labs separate with pinned versions, fixture definitions and
safe data. Preserve the intermediate clone at its recorded base for replay.
For SDK 7.3.1 see T/c-pixels-final/phase-c/pixels/sdk731-final-proposal.md
at 8d0c93fb074ab361357c7d9285c5a8ec954af5c3 and X/sdk731/final.csv.
Each case keeps an immutable producer snapshot. Reusable copy reduced
modeled 360x592 allocation from 1705186 to 854359 bytes/frame. Read-only
bulk access used 852802. At 1080x1776 GC fell from 13/6 ms to 6/3 ms.
Prefer checked copyPixelsTo with explicit lifetime. No sustained speed
advantage was proved. Require timer retirement, loader release and safe
show before removing worker replacement. Keep the native ownership notes
for MDB. No SDK or MDB implementation work was performed.

After explicit Phase D authorization, resolve P0 first, requalify the exact
clean tree on supported hosts, verify signatures and channel ownership,
release shared Java artifacts first, then Maven and Gradle with markers,
then the Marketplace prerelease. Verify public consumption after each
step. Record checksums, release notes and rollback. Retire historical
material only after a separate authorized preservation review.

## Native packaging follow-up

The missing ancillary files were available in the existing Downloads
archive TotalCross-7.3.0.zip. Its SHA-256
dc5b9c9b479d80efdde32b66077eea939dbf8494bbe63f67994b18725ef5af46
matched the official v7.3.0 release asset digest in X/sdk-release.json.
Run from X with ../py/bin/python native-assets.py UNIQUE. The script
extracts only selected runtime assets, fonts, launchers and images into
private storage. It excludes distribution JARs and signing material.
The compiler and deploy process still use Central SDK 7.3.0.

X/logs/native-assets demonstrates an important negative control. An input
named mainwindow.jar containing sample.MainWindow returned 0 but produced
only TCZ files. X/logs/native-app uses the actual examples-4 demo.App and
App.jar. Linux x64, macOS ARM64 and Windows PE32 each returned 0 and
produced an executable, VM library and App.tcz with SHA-256
99fd5432000920e4f7d5b58eae8645c2967dd5ba461a2e62279a5a058fc6a7f6.
See X/assets-app/{LINUX,MACOS,WIN32}/install and X/logs/native-format.
The Mac executable passed codesign --verify. These are application
directories. No launch, install, notarization, publisher identity or
Windows x64 runtime is certified. A zero exit alone cannot establish
that a requested native deliverable exists. Keep output inspection
in the gate. The missing-etc negative result remains valid.
