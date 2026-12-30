// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.sdk;

import com.totalcross.tooling.store.ChecksumVerifier;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Checks managed release bytes against publisher-supplied SHA-256 metadata. */
final class SdkReleaseDownload {
  private static final int MAX_CHECKSUM_BYTES = 1024 * 1024;
  private static final Pattern LINE = Pattern.compile("([0-9a-fA-F]{64})[ \\t]+\\*?([^\\r\\n]+)");
  private final URI github;
  private final URI s3;
  private final int timeout;

  SdkReleaseDownload() {
    this(URI.create("https://github.com/TotalCross/totalcross/releases/download/"),
        URI.create("https://totalcross-release.s3.amazonaws.com/"), 120_000);
  }

  SdkReleaseDownload(URI github, URI s3, int timeout) {
    this.github = github;
    this.s3 = s3;
    this.timeout = timeout;
  }

  // Only availability failures may move on to a second independently checked mirror.
  private static final class Rejected extends IOException {
    Rejected(String reason) { super("SDK integrity failure: " + reason); }
  }

  String download(String version, Path archive) throws IOException {
    String file = "TotalCross-" + version + ".zip";
    URI first = github.resolve("v" + version + "/" + file);
    URI second = s3.resolve(version.substring(0, version.lastIndexOf('.')) + "/" + file);
    String expected = null;
    try {
      expected = checksum(first, file, true);
      transfer(first, archive, expected);
    } catch (Rejected rejected) {
      throw rejected;
    } catch (IOException unavailable) {
      checkInterrupted();
      Files.deleteIfExists(archive);
      try {
        String mirror = checksum(second, file, false);
        if (expected != null && !expected.equalsIgnoreCase(mirror)) {
          throw new Rejected("GitHub and S3 disagree on SHA-256 for " + file);
        }
        expected = mirror;
        transfer(second, archive, mirror);
      } catch (Rejected rejected) {
        throw rejected;
      } catch (IOException failure) {
        checkInterrupted();
        IOException both = new IOException("Cannot download verified " + file + ". GitHub: "
            + unavailable.getMessage() + ". S3: " + failure.getMessage()
            + ". Check network or configure totalcrossHome with a local SDK.", failure);
        both.addSuppressed(unavailable);
        throw both;
      }
    }
    checkInterrupted();
    String actual = ChecksumVerifier.sha256(archive);
    if (!actual.equalsIgnoreCase(expected)) {
      throw new Rejected("SHA-256 mismatch for " + file + ", expected " + expected + ", got " + actual);
    }
    return actual;
  }

  private String checksum(URI archive, String file, boolean primary) throws IOException {
    String sidecar = text(archive.resolve(file + ".sha256"));
    if (sidecar == null && primary) {
      String sums = text(archive.resolve("SHA256SUMS"));
      if (sums != null) return parse(sums, file, true);
    }
    if (sidecar == null) throw new IOException("missing published SHA-256 for " + file);
    return parse(sidecar, file, false);
  }

  private static String parse(String text, String file, boolean list) throws IOException {
    String hash = null;
    for (String line : text.lines().toList()) {
      if (line.isBlank()) continue;
      Matcher match = LINE.matcher(line);
      if (!match.matches()) throw new Rejected("malformed SHA-256 entry for " + file);
      if (list && !file.equals(match.group(2))) continue;
      if (!file.equals(match.group(2)) || hash != null) {
        throw new Rejected("incorrect or duplicate SHA-256 filename for " + file);
      }
      hash = match.group(1);
    }
    if (hash == null) {
      if (list) throw new IOException("SHA256SUMS missing " + file);
      throw new Rejected("empty SHA-256 for " + file);
    }
    return hash;
  }

  private HttpURLConnection request(URI uri) throws IOException {
    checkInterrupted();
    HttpURLConnection connection = (HttpURLConnection) uri.toURL().openConnection();
    connection.setConnectTimeout(Math.min(30_000, timeout));
    connection.setReadTimeout(timeout);
    connection.setUseCaches(false);
    connection.setRequestProperty("User-Agent", "totalcross-tooling");
    return connection;
  }

  private String text(URI uri) throws IOException {
    HttpURLConnection connection = request(uri);
    try {
      int status = connection.getResponseCode();
      if (status == 404) return null;
      if (status != 200) throw new IOException("SHA-256 lookup HTTP " + status);
      try (InputStream input = connection.getInputStream()) {
        byte[] bytes = input.readNBytes(MAX_CHECKSUM_BYTES + 1);
        if (bytes.length > MAX_CHECKSUM_BYTES) throw new Rejected("oversized SHA-256 response");
        checkLength(connection, bytes.length);
        return new String(bytes, StandardCharsets.US_ASCII);
      }
    } finally {
      connection.disconnect();
    }
  }

  private void transfer(URI uri, Path target, String hash) throws IOException {
    HttpURLConnection connection = request(uri);
    try {
      int status = connection.getResponseCode();
      if (status != 200) throw new IOException("archive download HTTP " + status);
      String metadata = connection.getHeaderField("x-amz-meta-sha256");
      if (metadata != null && !hash.equalsIgnoreCase(metadata)) {
        throw new Rejected("S3 metadata and published checksum disagree");
      }
      try (InputStream input = connection.getInputStream(); var out = Files.newOutputStream(target)) {
        byte[] buffer = new byte[64 * 1024];
        long count = 0;
        for (int n; (n = input.read(buffer)) >= 0; ) {
          checkInterrupted();
          count += n;
          if (count > Integer.MAX_VALUE) throw new Rejected("SDK ZIP exceeds 2 GiB");
          out.write(buffer, 0, n);
        }
        checkLength(connection, count);
      }
    } finally {
      connection.disconnect();
    }
  }

  static void checkInterrupted() throws InterruptedIOException {
    if (Thread.currentThread().isInterrupted()) throw new InterruptedIOException("SDK installation interrupted");
  }

  private static void checkLength(HttpURLConnection connection, long actual) throws Rejected {
    long expected = connection.getContentLengthLong();
    if (expected >= 0 && actual != expected) throw new Rejected("incomplete download");
  }
}
