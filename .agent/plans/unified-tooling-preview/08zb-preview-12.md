<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->
# Open Live Preview to compatible SDK builds


## Purpose / Big Picture


A developer should be able to select a later or locally built TotalCross
SDK, work offline and see the correct screen in the same extension.
Incompatible artifacts must give a recovery instruction before use.


## Progress


- [x] 2026-12-30. Inspect the P11 history, model and worker. Compile baseline.
- [x] Implement and test a local contract check on the resolved model.
- [x] Build once, exercise the matrix and compare P11 and P12.
- [x] Prepare the two isolated profiles and finish the editorial report.


## Context and Orientation


Use $HOME/repos/totalcross-recovery-ab/preview12 on codex/preview12
from eb94224ea6b1970cb546eb29bfc5c97fe3577b17. E is its sibling
preview12-evidence. Read 08ZA for the frozen binaries and server lab.
The runtime classpath is the set of files the Java worker can load.
vscode-extension/src/ide-model.ts obtains it from Red Hat Java.
preview-commands.ts adds project paths and starts preview-worker.ts.
ReflectiveRuntimeBridge.java in tooling-java/preview-worker invokes the
SDK at runtime. Keep that worker and the 46 frozen files intact.


## Plan of Work


First inspect both SDK archives and the original pin in 33df2e3. Confirm
embedded Maven identity and the worker methods. Next build a small local
inspector under vscode-extension with JDK 17, test it on the real archives,
then use it only when resolving the session model. Validate merged paths
and invalidate on classpath or archive changes. Finally package the VSIX
and exercise the same bytes on both releases, local and synthetic versions,
negative cases and SDK swaps. Repeat the previous headless tests, compare
canvas pixels and timing, prepare profiles and record the editorial report.


## Concrete Steps


From vscode-extension run npm ci --ignore-scripts and npm run compile.
Use E/build with the full CLI path, companion SHA-256 from E/cli-sha and
a new destination path. Run E/agent2-check after adapting it to P12.
Use E/run and E/scenario with new labels for headless server tests. Validate
the ZIP after extracting into a fresh directory. Commit focused changes
with the repository header and commit validators and git diff --cached --check.


## Validation and Acceptance


Expect a correct first frame for compatible inputs. For invalid archives,
identity, version, conflicts and API mismatches require an actionable
diagnostic. Replacing the SDK must retire the old runtime before accepting
new frames. Recheck both SDKs for keyboard, H2 failures, orientation,
density, XML and Package. Verify 46 frozen files and both offline gates.


## Idempotence and Recovery


Preserve P11 and older directories. Never write to the SDK. Generate
synthetic inputs in E only, outside all normal caches. Keep the previous
VSIX for rollback. No remote changes, publication, signing or Phase D.


## Surprises & Discoveries


The IDE checked the filename and hash before configured paths were added.
Both official JARs include a Maven POM. The current SDK has no public show
method and the worker also uses private simulator fields for rendering.


## Decision Log


Use the JDK already required for Preview to read archives and inspect
Java types without initialization. Keep strong release checks separate
from the workspace compatibility decision. Record costs and limitations.


## Outcomes & Retrospective


Baseline compilation passed. See E/history.md and E/bridge.md.
Commit 5fbe2c3 implements the extension-only check. Five focused tests and
two sets of four contract tests passed. The first swap trial exposed a
still-running previous worker on invalidation. E/dev-stop records all six
negative transitions with no remaining preview worker, and six repairs.
The final VSIX passed the independent checks. Read the 08ZB report
and E/RESUME.md before manual review. All earlier inputs remain intact.


## Editorial Report


### Editorial Summary

The same extension now previews released, local and compatible development
SDKs. Qualification still identifies exact release inputs.

### Original Plan versus Actual Outcome

Completed the extension-only path and repeated offline packaging after
detecting cached task outputs. Manual desktop evaluation remains pending.

### What Changed

Model discovery checks the actual runtime, identity, minimum version
and public API. Failed replacement retires the stale worker.

### Decisions and Trade-offs

Inspect archives on discovery with a short-lived JDK process. This adds
reopen cost while leaving normal rendering and input independent of JAR I/O.

### Unexpected Problems and Discoveries

The early negative case left a worker running. The closed candidate
passed all six failure and recovery transitions.

### Validation and Measurable Results

Two 63-test suites passed. Median switches took 41–43 ms. Median Maven
reopen rose from 433 to 575 ms. The 46 frozen primaries still match.

### Useful Evidence and Examples

Read .agent/evidence/unified-tooling-preview-08zb.md and the review ZIP
matrix cases, sealed-contract.json, paired.json and startup.json.

### Limitations, Remaining Work, and Open Questions

Inspect native input on both prepared profiles. Future simulator internals
can still break the runtime contract. Keep Phase D suspended.

### Possible Article Angles

Explain the different evidence needed for artifact integrity and runtime
compatibility. Show how a renamed file and an actual local build differ.

### Suggested Narrative

Start with the 7.3.1 rejection. Trace the merged runtime paths and show
one failed replacement, a repair and the observed panel reopen cost.

### Claims Requiring Human Review

Real desktop feel, SDK provenance outside controlled caches and future
release compatibility require individual review.
