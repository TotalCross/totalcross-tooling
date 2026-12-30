<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->

# Verify managed SDK archives before extraction

Keep this local ExecPlan current following .agent/PLANS.md.

## Purpose and orientation

Maven and Gradle call SdkDistributionResolver in tooling-java/tooling-core/src/main/java/com/totalcross/tooling/sdk. A remote SDK ZIP was extracted before checking any published digest. Require the publisher's current SHA-256 of the exact file before extraction and preserve offline use of installations whose contents still match.

## Progress

- [x] 23:45 UTC, 30 December 2026. Inspect production resolver, GitHub and S3 releases.
- [x] 23:50 UTC. Implement download, extraction and cache behavior. All 19 focused tests passed.
- [x] 23:51 UTC. Rehearse official releases in a disposable cache, compare public checksums and write the editorial report.

## Surprises & Discoveries

Both mirrors publish matching versioned sidecars for 7.3.0 and 7.3.1. Only 7.3.1 returned x-amz-meta-sha256 at S3. S3 has no per-directory SHA256SUMS. Both mirrors have the same manifest content under different names.

## Decision Log

Use named text checksums to avoid API quotas, authentication and JSON dependencies in the Java runtime. Keep integrity separate from signing. Allocate a separate managed namespace so unverified caches cannot become trusted or overwritten. Use atomic promotion and a lock per version.

## Milestones and validation

First build the resolver and permanent loopback HTTP tests in the corresponding test package. From tooling-java with JDK 17 run bash gradlew :tooling-core:test --tests '*SdkDistributionResolverTest' --no-daemon. Confirm wrong digests, unsafe extraction and damaged offline caches are rejected. Then check the public releases with private caches, leaving official SDK homes untouched. Run twice with network disabled on the second pass. On failure retain logs and retry in a fresh folder. Finish the report with both successes and limitations.

## Outcomes & Retrospective

The managed resolver now requires an independently recorded value from the release server before extracting the ZIP. The two official downloads loaded again offline. The former CLI reproduced the unchecked ZIP, empty cache and multi-digit prefix errors in an isolated directory.

## Editorial Report

### Editorial Summary

Maven and Gradle now share a check of each managed SDK download against current release metadata. Users can run offline after a verified installation. Local development distributions do not populate the managed cache.

### Original Plan versus Actual Outcome

The planned checks, cache isolation and offline mode were implemented. Runtime checks use GitHub and S3 text sidecars. JSON and GitHub API digests were compared separately during qualification.

### What Changed

Within tooling-java/tooling-core, the resolver coordinates the cache. SdkReleaseDownload validates the named checksum before extraction. SdkZip validates the central directory, disallows links, constrains paths and checks member sizes and CRC values. SDK-DOWNLOADS.md describes the contract.

### Decisions and Trade-offs

Hashing every file on warm access detects corruption beyond the SDK JAR and incurs disk reads. Unverified older caches remain unchanged. Migrating them requires one verified download or an explicit developer-selected home.

### Unexpected Problems and Discoveries

The previous S3 prefix logic produced 7.1 for 7.10.0 and 10. for 10.2.0. The old CLI also accepted a cache containing only an empty dist folder. The previous cache is deliberately isolated from the new namespace.

### Validation and Measurable Results

Gradle 9.6.1 and JDK 17 ran :tooling-core:test --tests '*SdkDistributionResolverTest' --warning-mode all with 19 passing tests. Two live installations of 7.3.0 and 7.3.1 matched official archive and SDK JAR checksums and loaded offline. Each checksum was compared to the GitHub API asset digest, SHA256SUMS, release manifest, GitHub ZIP sidecar, S3 ZIP sidecar and S3 versioned manifest. No performance benchmark was taken.

### Useful Evidence and Examples

SdkDistributionResolverTest uses a loopback server, disposable files, synthetic versions and six competing installers. The test for duplicate or unbound SHA-256 entries demonstrates how a valid checksum for a different file fails.

### Limitations, Remaining Work, and Open Questions

A checksum published by the same provider cannot independently authenticate that provider. A user who can rewrite the entire local cache can replace the receipt. The implementation assumes trusted cache ownership, file locking and atomic moves. Unsupported ZIP formats are documented.

### Possible Article Angles

Release engineers can compare textual checksums with remote metadata. Plugin developers can explore crash recovery and tamper detection with an offline cache.

### Suggested Narrative

Begin with the empty dist reproduction, trace download and verification, demonstrate concurrent installation and replay offline. Close with the limits of checksums and opportunities for signed metadata.

### Claims Requiring Human Review

Review any public claim about provenance or trust separately. The evidence covers integrity against published hashes and test behavior on the local Mac.

Revised 30 December 2026 after production downloads and focused tests, as required by .agent/PLANS.md.
