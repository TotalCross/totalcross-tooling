// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.sdk;

import com.totalcross.tooling.store.ChecksumVerifier;
import com.totalcross.tooling.store.FileLockManager;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.Optional;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Installs managed releases separately from development SDKs and older unchecked caches. */
public final class SdkDistributionResolver {
  /** Retained for source and binary compatibility. */
  @FunctionalInterface public interface ReleaseLocator { Optional<URI> githubArchive(String version) throws IOException; }
  private final Path cache;
  private final SdkReleaseDownload releases;

  public SdkDistributionResolver(Path cacheRoot) {
    this(cacheRoot, new SdkReleaseDownload());
  }

  SdkDistributionResolver(Path cacheRoot, SdkReleaseDownload releases) {
    this.cache = cacheRoot.toAbsolutePath().normalize().resolve("verified-v1");
    this.releases = releases;
  }

  public Path resolve(String version, Path configuredHome) throws IOException {
    return resolve(version, configuredHome, false);
  }

  /** Offline callers may select a local home or a previously verified, unchanged SDK. */
  public Path resolve(String version, Path configuredHome, boolean offline) throws IOException {
    if (configuredHome != null) {
      Path home = configuredHome.toAbsolutePath().normalize();
      if (!Files.isDirectory(home.resolve("etc")) && !Files.isDirectory(home.resolve("dist"))) {
        throw new IOException("Local TotalCross SDK home must contain etc or dist: " + home);
      }
      return home;
    }
    if (version == null || !version.matches("[0-9]+\\.[0-9]+\\.[0-9]+")) {
      throw new IOException("Managed SDK requires a release version. Set totalcrossHome for local or prerelease SDKs.");
    }
    Path target = cache.resolve(version);
    Path lock = cache.resolve(version + ".lock");
    rejectLink(cache.getParent());
    rejectLink(cache);
    Files.createDirectories(cache);
    rejectLink(lock);
    try (FileLockManager.Lock ignored = new FileLockManager().acquire(lock)) {
      SdkReleaseDownload.checkInterrupted();
      rejectLink(target);
      Path ready = target.resolve("TotalCross");
      if (complete(target, version)) return ready;
      if (offline) {
        throw new IOException("Offline: no intact verified SDK " + version
            + ". Retry online to verify the release or set totalcrossHome.");
      }

      Path pending = cache.resolve(version + ".pending");
      // Only this version's lock owner may clear an interrupted private staging area.
      delete(pending);
      Files.createDirectory(pending);
      try {
        Path archive = pending.resolve("release.zip");
        String zipDigest = releases.download(version, archive);
        Path replacement = Files.createDirectory(pending.resolve("install"));
        Path sdk = replacement.resolve("TotalCross");
        SdkZip.extract(archive, sdk);
        prepare(sdk);
        Files.writeString(replacement.resolve("receipt"), version + "\n" + zipDigest + "\n" + treeDigest(sdk, version, zipDigest)
            + "\n", StandardOpenOption.CREATE_NEW);
        SdkReleaseDownload.checkInterrupted();
        // No previous file is moved until the replacement is complete.
        Path previous = pending.resolve("damaged");
        if (Files.exists(target, NOFOLLOW_LINKS)) Files.move(target, previous, StandardCopyOption.ATOMIC_MOVE);
        try {
          Files.move(replacement, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException failed) {
          if (Files.exists(previous, NOFOLLOW_LINKS)) Files.move(previous, target, StandardCopyOption.ATOMIC_MOVE);
          throw failed;
        }
        return ready;
      } finally {
        delete(pending);
      }
    }
  }

  private static void rejectLink(Path path) throws IOException {
    if (Files.isSymbolicLink(path)) throw new IOException("Refusing symbolic link in managed SDK cache: " + path);
  }

  private static boolean complete(Path target, String version) throws IOException {
    Path receipt = target.resolve("receipt");
    Path home = target.resolve("TotalCross");
    if (!Files.isRegularFile(receipt, NOFOLLOW_LINKS) || Files.size(receipt) > 256
        || !Files.isDirectory(home, NOFOLLOW_LINKS)) return false;
    String[] lines = new String(Files.readAllBytes(receipt), StandardCharsets.US_ASCII).split("\n", -1);
    return lines.length == 4 && lines[0].equals(version) && lines[1].matches("[a-f0-9]{64}")
        && lines[3].isEmpty() && lines[2].equals(treeDigest(home, version, lines[1])) && layout(home);
  }

  private static String treeDigest(Path home, String version, String zipDigest) throws IOException {
    MessageDigest digest;
    try {
      digest = MessageDigest.getInstance("SHA-256");
    } catch (NoSuchAlgorithmException impossible) {
      throw new AssertionError(impossible);
    }
    digest.update(version.getBytes(StandardCharsets.US_ASCII));
    digest.update(zipDigest.getBytes(StandardCharsets.US_ASCII));
    try (var paths = Files.walk(home)) {
      for (Path item : paths.sorted().toList()) {
        SdkReleaseDownload.checkInterrupted();
        if (Files.isDirectory(item, NOFOLLOW_LINKS)) continue;
        if (!Files.isRegularFile(item, NOFOLLOW_LINKS)) {
          throw new IOException("Refusing link or special file in managed SDK: " + item);
        }
        digest.update(home.relativize(item).toString().getBytes(StandardCharsets.UTF_8));
        digest.update((byte) 0);
        digest.update(ChecksumVerifier.sha256(item).getBytes(StandardCharsets.US_ASCII));
      }
    }
    return HexFormat.of().formatHex(digest.digest());
  }

  private static boolean layout(Path home) {
    return Files.isRegularFile(home.resolve("dist/totalcross-sdk.jar"), NOFOLLOW_LINKS)
        && Files.isDirectory(home.resolve("dist/vm"), NOFOLLOW_LINKS);
  }

  private static void prepare(Path home) throws IOException {
    if (!layout(home)) throw new IOException("Incompatible SDK ZIP: expected dist/totalcross-sdk.jar and dist/vm");
    if (!Files.isDirectory(home.resolve("etc"))) {
      Path fonts = Files.createDirectories(home.resolve("etc/fonts"));
      Path icons = home.resolve("dist/vm/Material Icons.tcz");
      if (Files.isRegularFile(icons)) Files.copy(icons, fonts.resolve("Material Icons.tcz"));
    }
  }

  private static void delete(Path path) throws IOException {
    if (!Files.exists(path, NOFOLLOW_LINKS)) return;
    try (var paths = Files.walk(path)) {
      for (Path item : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(item);
    }
  }
}
