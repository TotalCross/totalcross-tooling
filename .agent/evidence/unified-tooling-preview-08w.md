<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->
# Phase C.1 verification

Paths below are relative to $HOME/repos/totalcross-recovery-ab.
P is phase-c, X is phase-c-evidence and Y is phase-c1-evidence. Read
deliveries/totalcross-vscode-0.1.0-preview.5.md for installation and rollback.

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
The deployment postcondition and provider experiments are still pending.
