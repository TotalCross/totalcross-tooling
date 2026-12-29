<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->
# 08Z • Preview 10 local evaluation

December 29, 2026. Stop at human evaluation on the official Central SDK
7.3.0. Keep pre-release TotalCross.vscode-totalcross 0.1.0, Java tooling
and both plugins 3.0.0-beta.1, KnowCodeXML 2.0.0. Keep all previous
profiles and worktrees. Publication, signing, uploads, remote changes
and Phase D remain suspended.

T is $HOME/repos/totalcross-recovery-ab. The isolated checkout
is T/preview10 on codex/preview10. E is T/preview10-evidence.
Start with E/deliver/totalcross-vscode-0.1.0-preview.10.md and E/RESUME.md.
The local archive is
$HOME/Downloads/TotalCross-Tooling-Phase-C.2-preview.10.zip.
Use the adjacent .sha256, then SHA256SUMS inside. E/deliver/evidence holds
the shareable subset. E/private is restricted to the local review.

## Inputs and failure attribution

All 44 checks in E/kit/Preview-10 passed. Base b34f566b1e56621522b36e7038a324372b1c6570
uses Java 23cce16351eb2e1ad057302d5c7083c04c3fdc7f and extension
ee17381cac7fbaf137b730603f572e2ce139d36f. The original P9 VSIX
e26df511d0ed3eed88d5d0285d40e4c020e6cb226f19139291cabda0604b38c5
passed all three direct cases. All three inherited cases incorrectly
returned FRAME and SHOW_READY, losing 1,045 stamp pixels. Both checks
exited 1. The supplied second CLI trace corroborates this. Both old
companions are excluded.

The old mentionsClass filter required the selected class in the trace.
The inherited initUI only names FailBase. Java revision
a3ae1f4b8137137f5d86bf5e2970b0a7ff0f7414 scopes PresentationFailures
to each serialized start or show. ReflectiveRuntimeBridge records the
loaded component and its application ancestors up to the SDK boundary.
Class and named disposable loader identities distinguish late errors
even on same-name reloads. Only the SDK event-loop failure signal feeds
this check. It ignores arbitrary log text and unrelated frames. The
scope ends with the operation and keeps no class cache. A failed revision
cannot commit its image. Tests cover initial failure, prior good image,
repair, rapid changes, delayed callbacks and unrelated events.

The closed VSIX passed 6/6 protocol and 2/2 host checks, both exit 0.
FailBase.java:24 and Poster.java:24 are preserved. There was no frame
for the rejected revision. Original and repaired image hashes match.
Compare E/negative and E/final. Disposable development builds are excluded.

## Single distribution

The Java handoff preceded extension work. The local distribution agent
ran the central scripts from $HOME/repos/tc-kc200/tooling at
7170203100d11824ec1f3ed987445f8e0e45085c with JDK 17.0.12, Maven
3.9.9 and Gradle 9.6.1. See E/distribution/build10/EVIDENCE.md.
E/AGENT-2.md contains the separate session handoff. No independent
confirmation from that session is assumed.

KnowCodeXML revision 139042e830d854e9f20fd08171d38d3d0b523147 came from
the existing candidate repository. The P9 freeze remains
f232d1e6f48ff5727214368426963f0d8779e4f1e45672b75e5ab09e9b76513f.
All four files are byte-identical. Of 42 tooling files, 38 match and
four changed, namely worker binary, sources, module metadata and the all
CLI. See E/distribution/assembly10/tooling-differences.md. Nine runtime
JARs include LICENSE and NOTICE. The assembly includes 11 coordinates,
46 primaries and 184 checksum files. Both resolvers passed. Test counts
were Java 99, Maven 11 plus one invoker case, Gradle 20, bundle 5,
extension 50 and governance 17. See E/verified-results.json and E/logs.

Extension 3b507570b9423180de482e6e34ed542722826dea verifies the explicit
companion pin at packaging time, in staging and after closure. The
packager omits cpu-features and ssh2 build trees and the unused Windows
Pageant helper. This deployment path uses password or keyboard authentication.
The universal VSIX has zero build entries, native modules or developer
paths in the alignment check. The npm audit found zero vulnerabilities.
E/scan.py checks historical generator content, selected credential patterns,
local prefixes and native binary markers inside archives. This bounded
check cannot establish absence of all secrets. Ask the issuer to confirm
status and rotate or revoke the historical value if operational.
No history sanitization was performed.

08R commit 458ec8d8441b1b633e385e90a96e2fa61aeb89e9 records the local
artifacts. SHA-256 identities follow.

- SDK c742dfb2093c57a99ca3adc126077883d98b71809acdad4e7f920c2a0fa08bc6
- VSIX a872f129df48a20b7aa696988bd34e6834a46367115284059e2f907f1416eda6
- CLI and extracted companion 523516a2391a4c130bb1c5ab7ab725fd6e897b6fae9240ef4d4f988fd25397f2
- Worker c52438d4ff18f7e6a4fab580708264e1fbfba3ae3ff29773589ffd015e99f0f4
- Manifest 1d89c200d9eb710730d16154710f3d4ef739a4290715d654451a6da417e52243
- Unsigned bundle 025e2497e026c7f3ff81e1886a887f9590d4c4c43670d7e266a1a24cbbd1c39b

The worker classes and companion bytes match the assembly. Both alignment
and gate.py returned 0. Missing VSIX, a divergent P9 VSIX and incorrect
digest each returned 1. See E/logs/gates and gate-*.json.

## Integrated qualification

The candidate manifest was pinned before FINAL=1 in E/private/candidate10.json.
The official rehearsal passed on SDK 7.3.0. Ten consumers passed, eight
public and two restricted. The probe checked 134 mapped controls with
101 visible and event results per consumer. It did not click every control.
All 32 package rows passed. Five Linux ARM64 runs on an isolated guest
produced matching Maven and Gradle images within each library version.
The swapped case matched the candidate and differed from the old baseline.
The guest was stopped. Only the public summary and synthetic proofs are
in the kit. See E/private/sdk730.log for local diagnostics.

KnowCodeXML JAR 71a1542ca2d1ebc1dd25460660c09d1213234025dec8bf76abdc3aa301570640
contains one 12,282-byte KnowCodeXMLLib.tcz with SHA-256
c262ce2031bb1c9720a32d6f69637742b32af671a4d5744f061f55282cc822d5.
All inspected installed copies matched. The XML probe started at the
extension profile /scr 512x384x32. The button at (32,48), 128 by 64,
responded at (96,80), invoked its callback and returned to the initial
image. A preliminary probe resized an already started session and found
different geometry. Keep the requested size at startup. Three portable
package examples also built offline with separate caches.
SSH/SFTP used the closed package on loopback with ephemeral keys. Both
transfer modes passed. Three files were verified. The launch command was
captured only. Real credentials and device execution are outside this test.

## Interaction coverage

The server 1.150.0 with Red Hat Java 1.59.0 and headless Chromium
exercised direct and inherited startup errors, dimmed and disabled
previous image, initial unavailability, automatic repair, six rotations,
navigation, dedicated group lock, explicit unlock, repeated Show Problems
and Refresh feedback. See field10, inherited10 and confirm10 in E.
Stable 1.150.0 and Insiders 1.152.0-insider have separate CLI installs
and editable projects. Installed module tests combined SDK 7.3.0 with
synthetic browser input. Each channel covered both orientations, immediate
and delayed first frames, PNG and RGBA, densities 1, 1.5 and 2, wide
and narrow layouts, corner bounds, drag, Notes and Trip, keyboard,
Backspace, selection, repeat, blur and toolbar checks. Typing Porto
produces PORTO in the probe. Track casing separately. No native desktop
window was opened. Physical keyboard, display, focus and trust remain
human checks. Other desktop platforms have not been qualified here.

## Headless comparison

Same Mac, JDK 17, Central SDK 7.3.0, RGBA 360 by 592, offline project
imports and warmed dependency caches. Each series uses a fresh server
profile. Order was Maven 9/10, Gradle 10/9 then Maven 10/9 and Gradle
9/10. Each row drops ten selection and two save warmups. Measure RPC
open to expected canvas color and save start to the new unique color.
Output is class file modification time relative to save start, including
scheduling. Post is time from output to color. Neither isolates compiler
CPU or physical display latency. Milliseconds, nearest-rank p95. With
12 saves the p95 equals the maximum. See paired.json for population SD.

| Run | Select n=100 median / p95 / max | >200 | Save n=12 median / p95 / max | Output / post medians |
|---|---|---:|---|---|
| nine-mv | 36.18 / 39.72 / 42.77 | 0 | 732.45 / 737.70 / 737.70 | 716.18 / 16.75 |
| ten-mv | 37.04 / 40.58 / 77.10 | 0 | 733.30 / 753.00 / 753.00 | 714.34 / 18.93 |
| ten-gr | 36.57 / 40.90 / 79.46 | 0 | 727.65 / 742.40 / 742.40 | 709.98 / 17.67 |
| nine-gr | 37.09 / 40.85 / 42.58 | 0 | 731.70 / 743.80 / 743.80 | 713.73 / 17.04 |
| ten-mv-b | 36.70 / 41.67 / 76.56 | 0 | 733.85 / 745.20 / 745.20 | 713.43 / 19.30 |
| nine-mv-b | 36.93 / 39.70 / 45.44 | 0 | 731.80 / 743.90 / 743.90 | 713.56 / 18.24 |
| nine-gr-b | 36.96 / 40.59 / 44.73 | 0 | 729.60 / 740.30 / 740.30 | 709.96 / 17.85 |
| ten-gr-b | 37.41 / 40.57 / 42.28 | 0 | 730.30 / 743.50 / 743.50 | 713.06 / 17.22 |

No selection exceeded 200 ms. Three P10 cases exceeded 65 ms. The
open call took 64–67 ms and the remaining interval was 12–13 ms.
No corresponding class file event or nearby worker/JDT GC pause was
observed. Renderer CPU ranged from 45 to 108 percent in the bracketing
samples. See spikes.json for delivery timestamps and 100 ms process
samples. The observations cannot identify a root cause. P10 has higher
maxima. The medians and p95 show comparable responsiveness in this test.

Six-second animated segments used 33 and 16 ms timers. The table shows
distinct observed canvas colors per second, followed by process CPU
for the 16 ms active and hidden segments. Triples are extension host,
worker and aggregate Chromium renderers as percent of one core, including
instrumentation. Hidden means another tab active in the same group.

| Project | FPS 33 / 16 / hidden / restored | Active CPU | Hidden CPU | Hidden worker frames | Pointer median ms |
|---|---|---|---|---:|---:|
| ten-mv | 27.33 / 46.5 / 0.0 / 46.5 | 59.1 / 6.42 / 228.33 | 37.76 / 7.22 / 4.81 | 578 | 17.75 |
| nine-mv | 27.17 / 46.33 / 0.0 / 47.0 | 60.38 / 6.58 / 215.0 | 37.61 / 7.42 / 4.86 | 575 | 18.45 |
| nine-gr | 27.5 / 46.33 / 0.0 / 47.17 | 61.76 / 6.74 / 233.09 | 36.33 / 7.67 / 7.63 | 578 | 18.35 |
| ten-gr | 27.33 / 46.33 / 0.0 / 46.0 | 60.63 / 6.29 / 244.39 | 37.3 / 7.72 / 4.93 | 575 | 13.65 |

The hidden webview received no delivery messages. The worker continued
producing frames and the host still consumed CPU in both versions. Keep
this as a follow-up. These short instrumented observations do not
establish a sustained FPS guarantee or a performance improvement.

## Replay and next decision

Use E/AGENT-2.md for the exact CLI, pinned inputs and gate commands.
Use a new output label for each replay. From E in the prepared local
lab, with the existing isolated profiles and server license acceptance,
the following commands exercise the closed candidate.

    V="$PWD/deliver/totalcross-vscode-0.1.0-preview.10.vsix"
    python3 -B kit/Preview-10/check_alignment.py distribution/assembly10 "$V" "$(cat vsix-sha)"
    bash h2 review-h2 "$V"
    bash runfield review-field
    bash scenario ten field review-rotations extra.py
    bash scenario ten field review-inherited inherited.py
    bash series nine mv series-review-nine-mv
    bash series ten mv series-review-ten-mv
    bash scenario ten gr motion-review-ten-gr animation9.py
    ../py/bin/python workers.py

E/cycle and E/cycle-gr record the series. Substitute new output labels
in a scratch copy for further runs. Run python3 summarize10.py inside
a copy of evidence/benchmark to recalculate the tables. The kit retains
only class file notifications from the event logs. E/compose, E/qualify,
E/check-install and E/profile-xml document the fixed-output steps. Use
fresh scratch paths and an isolated guest before repeating them.

Only after human approval of these 46 files on 7.3.0, set FROZEN_SHA256
to the approved P10 manifest digest above, TC_FROZEN_INPUTS to
E/private/sdk730/consumers/proof/inputs.json and BASELINE_VISUAL to
run-sdk730-private in E/private/visual/private. Check the SDK 7.3.1
JAR, distribution and native VM against one SDK commit. Reuse all 46
files byte for byte, add four actual SDK primaries and repeat the matrix.
A single upload remains pending separate authorization.

Keep worker replacement on resize for 7.3.0. The SDK team's partial
7.3.1 RC1 (323bba14b), synchronous SCREEN_CHANGE fix for issue #607
(1cfcdcc5d) and scaled Graphics.getPixel RC2 work are external context.
Evaluate same-session resizing for transient state preservation later.
No 7.3.1 binary was used. Close only the review window for rollback.
