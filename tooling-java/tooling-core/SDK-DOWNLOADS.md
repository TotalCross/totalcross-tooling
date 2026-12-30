<!--
Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
SPDX-License-Identifier: Apache-2.0
-->

# Managed SDK distributions in Maven and Gradle

An SDK JAR on the project classpath supplies Java classes. Packaging can also need native VMs, templates, fonts and tools. The managed resolver handles this second input. To use a development distribution, configure `totalcrossHome` explicitly. That branch uses your directory in place, without writing a managed receipt or fetching a release. The consumer separately checks the capabilities required by the operation. Use only trusted local inputs.

## Release selection

For a numeric version such as 7.10.0, the resolver constructs the exact filename `TotalCross-7.10.0.zip` and requests its named SHA-256 sidecar from the official GitHub release under tag `v7.10.0`. It requires one SHA-256 entry with the exact filename. If the sidecar returns HTTP 404, it selects that filename from the same release's `SHA256SUMS`. The resolver never picks a version by date or partial prefix.

If GitHub is unavailable or has no checksum, the resolver tries the versioned sidecar in the official S3 bucket under `7.10/TotalCross-7.10.0.zip.sha256`. The prefix takes both complete numeric components. The S3 SHA-256 must match any checksum already obtained from GitHub. Any `x-amz-meta-sha256` supplied with the S3 ZIP must agree as well. A malformed sidecar, duplicate entry, conflicting digest or detected mismatch stops installation. Archive size and SHA-256 checks finish before extraction.

The GitHub release API digest and both release manifests provide additional data for an independent release audit. The runtime uses the named text checksums to avoid API quotas and an additional JSON parser. The release assets [on GitHub](https://github.com/TotalCross/totalcross/releases) and the versioned manifests on S3 can be compared with the checksums during qualification. For example, see the [7.3.1 release manifest](https://github.com/TotalCross/totalcross/releases/download/v7.3.1/release-manifest.json) and the [S3 copy](https://totalcross-release.s3.amazonaws.com/7.3/TotalCross-7.3.1-manifest.json).

The expected digest comes from the publisher over HTTPS. This detects mismatched bytes. Someone able to replace both the metadata and the archive could supply matching files. There is no independent signature verification. No fixed SDK hashes are embedded in the resolver.

## Installation and recovery

The cache root defaults to `~/.totalcross/sdk` for Maven and `$GRADLE_USER_HOME/caches/totalcross/sdk` for Gradle. Under it, `verified-v1/<version>/TotalCross` contains the extracted files and its sibling `receipt` contains the requested version, archive SHA-256 and a digest covering the version, archive hash, filenames and file contents. A lock coordinates installations of the same version. The resolver uses a private pending directory on the same filesystem and promotes the complete installation by an atomic move. The next online attempt clears interrupted work for that version under the same lock. Existing unverified caches and explicitly selected homes remain separate.

The installer supports standard single-disk ZIP files with fewer than 65,535 members, compressed size below 2 GiB and total expanded data up to 4 GiB. It rejects ZIP64, traversal, absolute paths, links and special Unix file types. It checks member sizes and CRCs and requires the SDK JAR and the VM directory. These envelope checks supplement the checks performed by the caller for specific package targets.

Use Maven `-o` or Gradle `--offline` after an online run has populated the new managed cache and all other dependencies are available. A valid receipt and an unchanged installation allow offline reuse. The receipt detects accidental changes to local files. Keep the cache writable only by trusted users. A local attacker with write access could rewrite the receipt too.

If a release is unavailable, check connectivity or supply a trusted local distribution. If published checksums are missing, use an explicitly selected local distribution after independent verification. For mismatches, stop and investigate the release and mirror. If a managed installation is incomplete, retry online. A failed download never replaces a working installation. A symlink in the managed directory must be investigated and removed by its owner before retrying. The filesystem must support atomic moves and file locks.

## Repeating the checks

From `tooling-java` with Java 17, run the following tests. They use disposable local HTTP servers and require no credentials.

    bash gradlew :tooling-core:test --tests '*SdkDistributionResolverTest' --warning-mode all --no-daemon

For a live test, use a new SDK cache with one numeric release, compare the receipt with the versioned checksum and rerun offline. For development versions or a pre-release from CI, always select an explicit extracted distribution. Never copy development builds into the managed cache.
