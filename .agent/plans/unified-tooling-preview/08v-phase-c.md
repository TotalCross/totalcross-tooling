<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->
# Implement and qualify the environment-owned preview

## Purpose / Big Picture

Deliver an installable VSIX for local testing first. The owner authorized
Phase C only. Open a Java project with the published SDK, select a component,
save and see the compiled result without an extra Tooling compiler.

## Progress

- [x] 2026-12-16 05:33 UTC Verify release 3f1886618a7d7c7104d20ea355522f1e67c60880
  and independent 08S, 08T and 08U evidence. Check the Central SDK digest.
- [ ] C1 Test the packaged extension and companion in isolated VS Code.
- [ ] C2 Measure real presentation, failures, replacement and retention.
- [ ] C3 Qualify standalone adapters and isolated deployment.
- [ ] C4 Inspect staged consumers, distribution and remaining platform gaps.

## Context and Orientation

The private parent directory is $HOME/repos/totalcross-recovery-ab.
Use phase-c on release/0.1.0-beta.1-phase-c. Preserve sibling supervision
478b4654d931e0e84064d0ee74b1c3f8b7ae4e10, ide-preview-lab a41b539 and
pixel-performance-lab 6ef1e7a. Read their plans 08S through 08U, RESULTS.md
and DECISION.md for the approved approach. Keep 08R historical.
The full owner requirements are in the local attachment
26586c18-dfc6-4d1e-aa9a-e4716f40a0f7/Pasted text.txt under ~/.codex/attachments.

## Plan of Work

The supervisor owns V1 transport, VS Code presentation, integration and
acceptance. Luna owns the worker in c-runtime, IDE model and observation
in c-java and VSIX packaging in c-packaging. Review individual local commits
before integration. Subsequent slices cover standalone and release tooling.

## Decision Log

Use one persistent Java worker from the companion JAR, with the extension
as V1 host. The IDE owns compilation. Keep PNG compatibility, negotiate
larger bounded frames, and replace the worker for MainWindow transitions.
Never switch a user's importer. No SDK changes or Phase D actions.

## Concrete Steps

    cd $HOME/repos/totalcross-recovery-ab/phase-c
    source ../phase-c-evidence/env
    (cd tooling-java && ./gradlew --max-workers=2 test :tooling-cli:fatJar)
    (cd vscode-extension && npm run compile && npm run verify:vsix)

## Validation and Acceptance

Inspect the actual package and run it headlessly against plugin-free
Maven, Gradle and plain Java projects. Confirm updated pixels, error
retention, explicit builds, control input and shutdown. Validate external
builds, outputs, consumers and release metadata before the final gate.

## Idempotence and Recovery

Use named worktrees and new delivery filenames. Keep originals and
unpublished work untouched. Use only private profiles and dependency caches.

## Artifacts and Notes

Use ../phase-c-evidence/logs and ../deliveries. No tester feedback yet.

## Interfaces and Dependencies

SDK 7.3.0 digest c742dfb2093c57a99ca3adc126077883d98b71809acdad4e7f920c2a0fa08bc6.
Java 17, V1 loopback, Red Hat Java API, canvas RGBA and native build adapters.

## Surprises & Discoveries

Gradle Build Server default requires explicit builds in the 08U controls.

## Outcomes & Retrospective

Baseline verified. Implementation and qualification are in progress.

## Editorial Report

Reconcile measured outcomes and unsupported claims before final approval.

Revision 1. Start the authorized implementation from the release baseline.
