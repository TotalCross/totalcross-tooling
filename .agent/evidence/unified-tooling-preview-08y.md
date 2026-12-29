<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->
# 08Y • Preview 9 local evaluation

December 28, 2026. Stop for manual review. T is
$HOME/repos/totalcross-recovery-ab. The isolated branch codex/preview9
is in T/preview9. E is T/preview9-evidence. Start with
E/kit/totalcross-vscode-0.1.0-preview.9.md. The review archive is
$HOME/Downloads/TotalCross-Tooling-Phase-C.2-preview.9.zip.
Its digest is in the adjacent .sha256 file. Use E/RESUME.md for the final
checkpoint and E/kit/evidence for selected results. Keep T/phase-c2,
T/manual-preview-8 and the original profiles, evidence and recovery worktrees.
No publication, signing, remote Deploy, tag or Phase D is authorized.

## Provenance

Local iteration 9 keeps the 0.1.0 pre-release extension and Java tooling,
Maven and Gradle 3.0.0-beta.1. Use isolated caches and profiles even though
the coordinates match. The 08R JSON manifest in .agent/reports and the kit
pins all 42 repository files, including Gradle markers, plus SDK and artifact
digests. Worker classes match the companion. Both installed extensions
match the VSIX content after accounting for the installer metadata.

| Item | Git revision or SHA-256 |
| --- | --- |
| Preview 8 base | 31f6f9bc3f95d0fde28131c025be7617703b22a5 |
| Previous VSIX | 5fd1af311cd9f5025281142f3b61bdc303107320279dbcbfeb400c43b503ad13 |
| Java build | 23cce16351eb2e1ad057302d5c7083c04c3fdc7f |
| Final production tree | ee17381cac7fbaf137b730603f572e2ce139d36f |
| 08R commit | bedefa647acb7f43e6e3188952de7d8b688ad652 |
| Central com.totalcross:totalcross-sdk:7.3.0 | c742dfb2093c57a99ca3adc126077883d98b71809acdad4e7f920c2a0fa08bc6 |
| Worker | 5d15db4512376a0074ffe602d197e9145123956833f4f8a13627398f3982c56e |
| Companion | 5d5c04738379c442ba15bbc50cdcec57bbd61b2b711214b37bb30864eefe2a29 |
| VSIX | e26df511d0ed3eed88d5d0285d40e4c020e6cb226f19139291cabda0604b38c5 |
| 08R file | 5ab7e11587cc2b7ebe8cdf2b94730836934d5ca7725b2878141044d7a9e0894b |

## Manual findings reproduced and checked

Baseline sources are T/manual-preview-8-evidence/journal.json, issues and
runs. E/field8 reran the old VSIX. E/repro8 replayed G, I1 and I2 using the
previous extension and SDK. The new per-channel checks are in E/logs under
stable-* and insiders-*. E/field9 and E/confirm9 contain the server scenarios.
The archive includes headless workbench captures and raw pixel observations.

- **H2.** Poster.initUI threw at line 24 yet the old canvas hash changed from
  -1014993048 to 1679413154. The prior comparison localized 1,045 pixels
  to the missing stamp. The SDK catches the exception inside its event loop
  and continues painting. The worker temporarily wraps System.err, observes
  the typed Throwable only in the SDK reportFailure call on the simulator
  thread and checks the requested class or its nested classes on the stack.
  The render fence rejects this request before releasing partial pixels.
  Text printed by application code cannot trigger this check. The wrapper
  restores the stream on close. This is specific to SDK 7.3.0 internals.
  Recheck if the SDK changes its reporting or the application replaces stderr.
  Failures outside the active request or without the expected stack frame
  are outside this safeguard. The host checks revision and project model.
  A failed save now keeps the same dimmed image with input disabled, shows
  Postcard unavailable and Poster.java:24, and opens Preview diagnostics.
  First-open failure had no valid image. Repair restored the original hash
  automatically. Late acknowledgements and old input were tested separately.
- **I1.** App startup uses a timer. All four immediate 320 × 240 trials on
  Preview 8 showed App before Poster. All four delayed controls showed
  Poster. On a new worker the bridge reads Container.started on the SDK
  event loop before rendering. Backoff only while unready ranges from 0.1
  to 5 ms under a 12 s deadline. Each installed package passed four immediate
  and four delayed cases. Across six server rotations the first valid and
  settled hashes matched for each orientation (1200705872 landscape and
  1887547168 portrait). The portrait center is the yellow sun, so the probe
  compares full canvas content as well as orientation-specific colors.
  Rapid navigation ended at Badge. Changing the profile still recreates
  the session and resets application state. SDK issue #607 concerns resizing
  a running session and is outside this fix.
- **I2.** At 1.5×, stock and CSS-only Preview 8 sent a narrow Notes click
  near (450,845), outside 360 × 592. Preview 9 displays a 540 × 888 buffer
  at 360 × 592 or proportionally smaller. A 280 px panel sent (299,564)
  and the tab color changed. Both packages exercised RGBA and PNG at 1,
  1.5 and 2× with 720 and 280 CSS px, corners and press/release. Position
  uses the actual displayed rectangle and clamps to logical bounds. Movement
  updates the release location. The SDK pointer API only delivers down/up.
  Native display zoom and continuous drag behavior need human review.
- **G.** Code 8 left Porto unchanged twice. SDK Backspace -1011 produced Port.
  For each installation, browser keyboard events replayed through SDK Edit
  passed typing, selection, cursor start, deletion, repeat and blur. The
  existing key-code path produced PORTO for Porto. Physical keyboard,
  layout, IME and case handling remain outside this automated result.
- **H1.** Preview 8 sent an unregistered command. Both desktop builds contain
  workbench.action.problems.focus. The allowlist distinguishes Java Problems
  from runtime Output. The server showed missingColor on both clicks starting
  with Problems closed and then open. Repair cleared it. Isolated tests also
  covered command rejection, stale callbacks and untrusted folders.

## Editor experience

The dedicated editor attempts a lock only on the first activation of its
new, exclusive group. It preserves source focus, shared groups and explicit
unlocks. Workbench restoration remains native. A trial autoLockGroups
default replaced unrelated defaults and was discarded. In confirm9 a new
untitled file opened centrally after interaction and beside the preview
after unlock and Refresh. Explorer behavior after native restore is a manual
check. Use View → Lock Editor Group when needed.

The toolbar shrank from 107 to 36 CSS px at about 313 px width. Light, dark
and forced-color checks exercised labels, keyboard navigation and overflow.
A manual Refresh shows Refreshed for about 1.5 s after a successful draw,
including an identical postcard. The architecture, wire protocol, folder
trust requirements and product credential storage remain unchanged.

## Paired timings

macOS ARM64, JDK 17.0.12, published SDK 7.3.0, VS Code Server 1.150.0 with
Red Hat Java 1.59.0 Standard, automatic builds and headless Chromium.
Both versions used equivalent small source fixtures at 360 × 592, fresh
editor profiles and separate warmed dependency caches. Samples start at
the driver request and end at the expected canvas pixel. This excludes
physical display scanout. Class file mtime estimates the build boundary,
including editor scheduling. It cannot isolate compiler CPU time.

Each entry is median / nearest-rank p95 in milliseconds. The first series
retained 200 alternating selections and 18 saves per cell, then the reverse
version order retained 100 and 12. Both dropped 10 selections and two
saves. The first series also sampled the worker with forced collections.
The repeat skipped these probes. Compare within each series. See paired.json
for standard deviation, builds, bursts and full counts.

| Run | Selection 8 | Selection 9 | Save 8 | Save 9 |
| --- | --- | --- | --- | --- |
| Maven first | 73.68 / 115.47 | 83.92 / 443.12 | 737.20 / 759.40 | 739.40 / 1707.00 |
| Maven repeat | 64.70 / 88.91 | 50.96 / 77.06 | 732.80 / 865.20 | 738.65 / 757.80 |
| Gradle first | 36.43 / 80.98 | 56.92 / 88.41 | 739.45 / 856.80 | 737.55 / 753.10 |
| Gradle repeat | 50.61 / 67.50 | 45.27 / 55.33 | 730.15 / 738.40 | 733.25 / 743.30 |

Save medians differed by at most 6 ms. The first Maven run included a
985.62 ms post-build outlier in Preview 9. In the repeat the post-build
median / p95 was 22.62 / 34.05 ms for Maven and 18.03 / 23.34 ms for Gradle.
Selection changed direction between runs. Host contention was uncontrolled.
No claim of speedup, regression attribution or tail parity is justified.

Five cycles per build tool covered App, Refresh, Stop and restart. Refresh
median / p95 went from 698 / 793 to 538 / 1180 ms for Maven and 744 / 1642
to 698 / 1162 ms for Gradle. Restart went from 755 / 887 to 451 / 633 ms
and 657 / 1044 to 792 / 896 ms respectively. Stop is command time. A final
process check found zero lab workers. One post-run collector failed when
a helper shadowed Python select. The samples were intact and process
inspection was repeated after renaming that helper.

In matched six-second Maven windows distinct sampled colors per second
went from 28.33 to 28.00 for a 33 ms timer and 48.67 to 42.33 for 16 ms.
The 16 ms result prompted a longer repeat. Twelve pointer-to-color
samples per candidate gave 31.3 / 101.9 and 39.4 / 78.3 ms respectively
using a 400 ms marker after an earlier short marker was missed. Timer
instrumentation includes paint logging. These are brief headless observations.

A second 16 ms test, Preview 9 first, measured three consecutive ten-second
windows per session. The first trial label omitted the motion instrumentation
flag and was excluded. The completed motion-long-eight series measured
52.1, 52.2 and 52.0 distinct updates/s versus 52.0, 52.5 and 52.1 for
motion-long-nine. The short-window drop did not recur. Pointer medians /
p95 were 19.80 / 48.00 and 19.45 / 28.60 ms with 12/12 hits each. These
windows share one session per build and cannot establish universal parity.

One worker handled successive selections per run. In Preview 9 the heap
after GC was 17.5 MiB for Maven and 17.7 MiB for Gradle at 100 and 200
selections and after edits. Without forced GC the repeat RSS ended at
419.6 and 421.4 MiB versus 418.4 and 411.7 MiB previously. RSS and live heap
measure different things. This bounded run cannot rule out a long-term leak.

## Qualification layers

- Java tooling 95/95, Maven 11/11 plus one Invoker case, Gradle 20/20,
  editor suite 50/50 and extension governance 17/17. The extension audit
  reported zero known vulnerabilities. This covers the audited dependency
  set only. The kit omits profiles, raw server logs, caches and recovery data.
- Stable 1.150.0 and Insiders 1.152.0-insider on macOS ARM64 were installed
  in separate CLI profiles. Registration checks used desktop bundle contents.
  Isolated browser and SDK probes used modules from each installation.
  End-to-end checks used the real server workbench on loopback. Its synthetic
  profile trusted the test workspace, with workspace trust disabled there.
  Neither desktop window was driven. Desktop trust, keyboard and native
  group behavior are pending human verification.
- E/matrix/worker-final contains the Java source archive, build logs, test
  XML and staged repository. Offline rehearsals exposed missing Surefire,
  annotation and SDK cache entries and a tool-version descriptor omitted
  from a copied harness. Earlier manual library runs lacked explicit Gradle
  cache evidence. Use the final E/unpacked validation below for consumption.
  The entire matrix wrapper has not been qualified as a single command.
- The portable test copied the exact six-project set and repository, a
  writable SDK distribution and dependency caches into private directories.
  Maven 3.9.9 used an isolated local repository with the current stage
  seeded for offline use. Gradle 9.6.1 used its own GRADLE_USER_HOME.
  The Maven and two Gradle packaging projects produced six App.tcz files
  for Linux ARM and ARM64. Gradle warned about future Gradle 10 compatibility.
  The other three examples support preview. No native executable was run.
- E/unpacked/offline reran the repository library helper with offline Gradle
  and Maven. All four producer/consumer pairings passed repeat packaging,
  byte comparison and incremental removal. Both tools packaged Central and
  rebuilt KnowCodeXML 1.14 fixtures. Both ARM payloads matched each source
  TCZ. XML execution, SDK 7.3.1, other OSes, signing, publication and remote
  services remain untested in this round.

## Reproduction on the preserved review Mac

Use fresh labels for every run. Execute sequentially with the private Java
17 install and E's existing tools. E/host.py only operates in the private lab.
The command scripts named Open-Preview-9-* are reserved for manual use.
The final ZIP contains raw samples and the summary generator. Run the latter
on a copy of evidence/benchmark to recalculate paired.json and metrics.json.

    cd $HOME/repos/totalcross-recovery-ab/preview9-evidence
    export JAVA_HOME="$PWD/../manual-preview-8/runtime/shared/zulu-17.jdk/Contents/Home"
    export PATH="$JAVA_HOME/bin:$PATH"
    python3 verify.py
    ../py/bin/python launch.py stable --check
    ../py/bin/python launch.py insiders --check
    bash replay8 review-baseline
    bash runfield review-postcard
    bash more nine field review-orientation extra.py
    bash paired eight mv review-eight-mv
    bash paired eight gr review-eight-gr
    P9_CACHE=yes bash paired nine gr review-nine-gr
    P9_CACHE=yes bash paired nine mv review-nine-mv
    for k in nine-mv eight-mv eight-gr nine-gr
    do
      bash controlrun "${k%-*}" "${k#*-}" "review-repeat-$k"
    done
    bash more eight mv review-motion-eight animation9.py
    P9_CACHE=yes bash more nine mv review-motion-nine animation9.py
    P9_CACHE=yes bash more nine mv review-motion-long-nine motionrepeat.py
    bash more eight mv review-motion-long-eight motionrepeat.py
    bash portable review-portable
    bash check-libs review-portable offline
    ../py/bin/python workers.py

The raw series names in summarize.py are explicit. Map new labels in a
scratch copy before recalculation. E/check-install records the per-channel
module commands. E/reject.cjs covers rejected commands. Use a copy when
rerunning checks that write to named logs. To review production changes
inspect production.diff and tests.diff separately. To roll back, close
only the review profile and return to the preserved Preview 8 installation.
