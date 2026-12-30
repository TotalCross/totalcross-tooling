<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->
# 08ZA • Preview 11 extension qualification

December 30, 2026. Local manual gate. Keep Phase D, signing, uploads,
publication and remote changes suspended. SDK approval is independent.
The extension remains TotalCross.vscode-totalcross 0.1.0 pre-release.
See the [plan](../plans/unified-tooling-preview/08za-preview-11.md) and
[08R](../reports/unified-tooling-preview-pre-ir-beta-1-manifest.json).

T is $HOME/repos/totalcross-recovery-ab. P is T/preview11
on codex/preview11. E is T/preview11-evidence. Start with E/RESUME.md,
E/MANUAL-RESULTS.md and E/deliver/totalcross-vscode-0.1.0-preview.11.md.
The two Open-Preview-11-*.command launchers in E are for the maintainer.
Use $HOME/Downloads/TotalCross-Tooling-Phase-C.2-preview.11.zip
and its .sha256. Compare SHA256SUMS inside. The restricted lab directories
remain outside the archive. Preserve earlier worktrees, profiles and packages.

## Identity

- Base a7f287a96cbe03361564f19139fa0f4782c76451 and P10 VSIX
  a872f129df48a20b7aa696988bd34e6834a46367115284059e2f907f1416eda6.
  The P10 download passed its sidecar again. See evidence/P10-hashes.json.
- Lab ZIP 2c1afd9e41700aec83cc77dc8ee990281433cbb67bd3a880cb1436bd70240b44.
  All 26 checks passed. Both diffs applied cleanly to the P10 base.
  Preserve E/logs/lab.patch separately from the accepted implementation.
- Keyboard 4bfa609b3d3fc5135538015ec90acbf739f681ef, audit
  72218f6b14c99ba5bc7651a5655df6633156f8ce, documentation
  ca792ede7224cb1f272e379c95e1e0d8fa623e37 and final extension
  83c81cf5080f51c9d6f743cec7cb1636277ff2bd.
  The 08R checkpoint is bee36231aa7dc2929e3024e524a0ce09efab274b.
- Closed VSIX 7077ee9dd0a89ce2682c016cbdcd7108d38df2de674418fac997e334e452a1e3.
  Frozen CLI 523516a2391a4c130bb1c5ab7ab725fd6e897b6fae9240ef4d4f988fd25397f2.
  All 46 primaries match byte for byte. Both offline gates passed, including
  184 and 200 checksums. An intentionally wrong VSIX digest was rejected.
  See E/AGENT-2.md for exact commands and the two assemblies.
- Minimum Central 7.3.0 JAR c742dfb2093c57a99ca3adc126077883d98b71809acdad4e7f920c2a0fa08bc6.
  Packages 52668610488 artifact 18207580816, source
  7dfbfc93fa6123dd651dcdc997927595c0066c27, JAR
  ebda1853b99d9fd9a240d35af4189f8f032f2a870b8496be4c4d9e4c8cee8241.
  Verified outer and inner archives, SDK files and four additional primaries.
  Root manifest.json and central-preliminary.zip refer to the original 46.
  joint-50.json describes the complete repository-11.

## What failed and what changed

The installed P10 webview sent virtual key codes. The Java Edit returned
PORTO for porto and ORTO for Porto. Dead added Þ. Tab stayed trapped.
The lab patch corrected case and Tab. On real Chromium its canvas did
not receive composition updates. Plain and contenteditable canvases both
failed the browser control. A textarea received composition and input.
The lab SDK hash also differed from Central. Its hand-edited VSIX and SDK
are comparison inputs only. See evidence/keyboard and evidence/checks/dom.

Use a transparent editable target when a current preview has focus.
Keep pointer handling on the canvas. Map printable text by event.key and
hold key pairs by physical identity across Shift release. Use explicit
SDK special codes and modifier bits. Clear held keys on blur. Let Tab and
editor shortcuts pass. Deliver committed composition once in NFC form,
ignore preedit and handle insertText without a printable keydown. The
worker, transport, dimensions, compilation, hidden panel policy and SDK
are unchanged. The mask-only control rendered PORTO. The corrected
lowercase and shifted images read porto and Porto on both SDKs.

The first normal package still refused 7.3.1 at runtime. Static alignment
alone missed the 7.3.0-only check in ide-model.ts. Preserve E/pre-pin as
negative evidence. The final build accepts precisely the two verified
hashes and rejects the lab bytes, version strings and altered hashes.
Requalify different SDK bytes. The dev-only Mocha minimatch override
moved from 11.0.13 to 11.0.25 after an audit finding. Both audits then
reported zero findings. Of 388 entries, only two JS files, package.json,
README and changelog differ in content from P10. One generated
cpu-features buildcheck.gypi disappeared with lifecycle scripts disabled.
See publication/preflight.md for permissions, trust, CSP and provenance.
The historical generator credential remains a risk. Its value is absent
from the scanned delivery and tracked HEAD. Revocation is unknown.
No issuer access or history changes. Require owner confirmation and
authorized cleanup before public distribution.

## Validation

macOS 27.3.1 arm64, JDK 17, Node 25.2.1, npm 11.6.2. VS Code Server
1.150.0 on loopback with Red Hat Java 1.59.0 and headless Chromium.
The CLI installations are Stable 1.150.0 with 7.3.0 and Insiders
1.152.0-insider with 7.3.1. Each installed extension was compared against
the closed package allowing installer metadata. The editor suite ran
inside the server. The Electron npm test launcher would open windows.

Per SDK, 60/60 compiled tests, 19/19 Edit observations using a separate
instrumented dashboard and browser input, 15/15 simulated Edit cases,
six installed keyboard probes, six H2 protocol cases and two host cases
passed. Failing revisions produced no accepted frame. Recovery restored
the correct image. KnowCodeXML 2.0.0 rendered and handled a semantic click.
Eight deferred orientation cases matched the restored image. Twelve
PNG/RGBA density and orientation combinations checked the scaled frame
and selected tab at 1, 1.5 and 2. Also checked navigation, group locking
and unlocking, refresh, compilation errors, Problems and recovery from
FailBase.java. Harness corrections supplied the six helper JARs explicitly
and waited for Edit readiness. Earlier attempts remain in E/incomplete-probe.
The normal build passed 17 governance tests and required-entry checks.

One 7.3.1 opening showed the previously compiled image for 175 ms while
Java was compiling. The class event followed the image by 157 ms. The
error then disabled it. Retain confirm-731 and confirm-731-compiled.
Waiting for the failing class before opening returned unavailable without
a current frame. This test distinguishes SDK failure handling from the
delay before new bytecode exists. The latter remains visible to users.
One fixed-delay 7.3.0 density screenshot caught the waiting state.
The subsequent pixel trace and separate pointer tests verify the change.

Each SDK packaged App with Maven, Gradle and generated Gradle, producing
12 ARM and ARM64 TCZ outputs. Exclude E/package-lab/731 because it mixed
SDK components. The definitive 731-official home matched every file in
the complete nested archive. Maven compile path and both Gradle resolution
probes selected the pinned JAR. Deploy used ephemeral loopback SSH/SFTP.
The launch command was captured only. No physical device was exercised.

## Short P10 comparison

Sequential Maven P10, Maven P11, Gradle P11 and Gradle P10 on Central
7.3.0. The first overlapping run is excluded in E/contended. In the
repeat, final Maven diagnostics ended before the first measured action.
Use the same three-color project, RGBA, JDK and server. Measure to the
expected pixel in the canvas. Exclude 10 of 110 switches and 2 of 14 saves
as warmups. Report median and nearest-rank p95 in ms. With 12 saves the
p95 is the maximum. Compilation uses class file modification time as a
proxy. The browser trace excludes physical display scanout.

| Project | Build | Switch | Save | Class to frame median |
| --- | --- | --- | --- | --- |
| Maven | P10 | 41.01 / 44.64 | 733.55 / 737.10 | 18.66 |
| Maven | P11 | 41.16 / 44.67 | 735.95 / 794.00 | 19.22 |
| Gradle | P10 | 40.74 / 45.12 | 732.95 / 778.90 | 16.93 |
| Gradle | P11 | 41.04 / 45.40 | 732.75 / 748.10 | 17.81 |

Median differences were below 1%. Two P11 switches reached 82.20 and
83.83 ms. About 68 ms elapsed before open returned. No recorded nearby
GC pause explains either. P11 save-to-class medians were 716.75 and
715.77 ms. Do not infer a speedup, long-term stability or desktop latency
from this short sample. See evidence/benchmark for raw samples, pixel
traces, process samples, spikes and dispersion. CPU is aggregated by role,
RSS is the maximum individual process sample per role.

## Reproduction and gate

Use a clean checkout of the extension commit for a new build. Preserve
the sealed package. The first offline rebuild matched every entry but
a private copy of the CLI had mode 0600. The single differing external
attribute changed the VSIX hash. Restoring mode 0644 on the review copy
matched the frozen source permission. A second clean build reproduced
the complete VSIX byte for byte. See E/logs/rebuilt.

~~~bash
umask 077
T=$HOME/repos/totalcross-recovery-ab
E="$T/preview11-evidence"
P="$T/preview11"
R=$(mktemp -d "$E/rebuild.XXXXXX")
git -C "$P" archive 83c81cf5080f51c9d6f743cec7cb1636277ff2bd vscode-extension | tar -x -C "$R"
cd "$R/vscode-extension"
export TOTALCROSS_COMPANION_JAR="$E/deliver/repository-11/com/totalcross/tooling/tooling-cli/3.0.0-beta.1/tooling-cli-3.0.0-beta.1-all.jar"
export TOTALCROSS_COMPANION_SHA256=523516a2391a4c130bb1c5ab7ab725fd6e897b6fae9240ef4d4f988fd25397f2
npm ci --ignore-scripts --offline --cache "$E/npm"
npm run verify:vsix
cmp totalcross-preview.vsix "$E"/deliver/*.vsix
cd "$E"
python3 verify11.py
python3 validate-packages.py
bash agent2-check
../py/bin/python launch.py stable --check
../py/bin/python launch.py insiders --check
~~~

For a fresh local server replay use unique result labels, the dedicated
JDK and headless environment from E/run. Run sequentially in E.
Use eleven for 7.3.0 and next for 7.3.1. The ten and lab fixtures are
controls. Keep original labels immutable. Package commands are in
E/package-lab/reproduce.sh and 731-official/COMMANDS.md. Use copies.

~~~bash
bash scenario eleven keys typing-review full.py
bash runfield field-review eleven
bash scenario next field confirm-review compiled.py
bash scenario next field inherited-review inherited.py
bash series ten mv review-ten-mv
bash series eleven mv review-eleven-mv
bash series eleven gr review-eleven-gr
bash series ten gr review-ten-gr
~~~

Recalculate the supplied comparison with python3 summarize10.py in a
copy of evidence/benchmark. For new samples rename the four review
directories in a scratch copy to series-* before recalculating.
Keep physical PT-BR input, dead keys, native IME candidate placement,
Option, AltGr, editor shortcut effects and desktop focus for the manual
review. CDP supplied Option text and Ctrl+Alt insertion. True AltGraph
was simulated. Ctrl/Cmd checks established no text leakage. Characters
outside the BMP remain unsupported. No Windows or Linux desktop trial.
