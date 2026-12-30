// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.sdk;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SdkDistributionResolverTest {
  private static final String VERSION = "7.10.0";
  private static final String ZIP = "TotalCross-" + VERSION + ".zip";
  private static final String GH = "/gh/v" + VERSION + "/" + ZIP;
  private static final String S3 = "/s3/7.10/" + ZIP;
  private final Map<String, byte[]> content = new ConcurrentHashMap<>();
  private final Map<String, Integer> statuses = new ConcurrentHashMap<>();
  private final ConcurrentLinkedQueue<String> hits = new ConcurrentLinkedQueue<>();
  private volatile String slow;
  private volatile String s3Metadata;
  private HttpServer server;
  private URI root;
  private byte[] archive;
  private SdkDistributionResolver resolver;
  @TempDir Path temp;

  private SdkDistributionResolver resolver(int timeout) {
    return new SdkDistributionResolver(temp, new SdkReleaseDownload(
        root.resolve("gh/"), root.resolve("s3/"), timeout));
  }

  @BeforeEach void start() throws Exception {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/", exchange -> {
      try (exchange) {
        String path = exchange.getRequestURI().getPath();
        hits.add(path);
        if (path.equals(slow)) {
          try { Thread.sleep(500); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }
        byte[] body = content.get(path);
        if (path.equals(S3) && s3Metadata != null) {
          exchange.getResponseHeaders().set("x-amz-meta-sha256", s3Metadata);
        }
        exchange.sendResponseHeaders(statuses.getOrDefault(path, body == null ? 404 : 200),
            body == null ? -1 : body.length);
        if (body != null) exchange.getResponseBody().write(body);
      }
    });
    server.start();
    root = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/");
    archive = zip("dist/totalcross-sdk.jar", "dist/vm/Material Icons.tcz");
    publish(GH, archive);
    publish(S3, archive);
    resolver = resolver(5000);
  }

  @AfterEach void stop() { server.stop(0); }

  private static byte[] zip(String... files) throws IOException {
    var output = new ByteArrayOutputStream();
    try (var zip = new ZipOutputStream(output)) {
      for (String file : files) {
        zip.putNextEntry(new ZipEntry(file));
        zip.write(42);
        zip.closeEntry();
      }
    }
    return output.toByteArray();
  }

  private static String sha(byte[] bytes) throws Exception {
    return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
  }

  private void publish(String path, byte[] bytes) throws Exception {
    content.put(path, bytes);
    content.put(path + ".sha256", (sha(bytes) + "  " + path.substring(path.lastIndexOf('/') + 1) + "\n").getBytes());
  }

  private Path install() throws IOException { return resolver.resolve(VERSION, null); }

  private void reject(String fragment) {
    IOException e = assertThrows(IOException.class, this::install);
    assertTrue(e.getMessage().contains(fragment), e::getMessage);
    assertFalse(Files.exists(temp.resolve("verified-v1/" + VERSION + ".pending")));
    assertFalse(Files.exists(temp.resolve("verified-v1/" + VERSION + "/receipt")));
  }

  @Test void checks_first_then_reuses_offline_and_preserves_unverified_home() throws Exception {
    Path legacy = Files.createDirectories(temp.resolve(VERSION + "/dist"));
    Path sdk = install();
    assertTrue(Files.isDirectory(legacy));
    assertFalse(Files.exists(legacy.getParent().resolve("etc")));
    assertTrue(Files.isRegularFile(sdk.resolve("etc/fonts/Material Icons.tcz")));
    assertEquals(sdk, resolver.resolve(VERSION, null, true));
    assertEquals(List.of(GH + ".sha256", GH), List.copyOf(hits));
  }

  @Test void local_override_and_offline_miss_never_touch_network() throws Exception {
    Path home = Files.createDirectories(temp.resolve("árvore de testes/dist")).getParent();
    assertEquals(home, resolver.resolve("7.4.0-SNAPSHOT", home, true));
    assertThrows(IOException.class, () -> resolver.resolve(VERSION, null, true));
    for (String invalid : List.of("../7", "/tmp", "7.3.1.zip", "7.4.0-SNAPSHOT")) {
      assertThrows(IOException.class, () -> resolver.resolve(invalid, null));
    }
    assertTrue(hits.isEmpty());
    assertFalse(Files.exists(home.resolve("etc")));
  }

  @Test void corruption_and_incomplete_cache_fail_offline_and_recover_online() throws Exception {
    Path sdk = install();
    Path jar = sdk.resolve("dist/totalcross-sdk.jar");
    Files.write(jar, new byte[]{43});
    assertThrows(IOException.class, () -> resolver.resolve(VERSION, null, true));
    assertEquals(2, hits.size());
    content.put(GH, new byte[]{0});
    assertThrows(IOException.class, this::install);
    assertArrayEquals(new byte[]{43}, Files.readAllBytes(jar));
    publish(GH, archive);
    assertEquals(sdk, install());
    assertArrayEquals(new byte[]{42}, Files.readAllBytes(jar));
    Files.delete(jar);
    assertThrows(IOException.class, () -> resolver.resolve(VERSION, null, true));
    assertEquals(sdk, install());
  }

  @Test void corrupt_receipt_or_extra_file_invalidates_offline_cache() throws Exception {
    Path sdk = install();
    Path receipt = sdk.getParent().resolve("receipt");
    Files.writeString(receipt, Files.readString(receipt).replace(sha(archive), "0".repeat(64)));
    assertThrows(IOException.class, () -> resolver.resolve(VERSION, null, true));
    install();
    Files.writeString(sdk.resolve("dist/unexpected.jar"), "extra");
    assertThrows(IOException.class, () -> resolver.resolve(VERSION, null, true));
  }

  @Test void unsafe_cache_link_cannot_redirect_writes() throws Exception {
    Path other = Files.createDirectory(temp.resolve("outside"));
    try {
      Files.createSymbolicLink(temp.resolve("verified-v1"), other);
    } catch (UnsupportedOperationException | java.nio.file.FileSystemException unsupported) {
      org.junit.jupiter.api.Assumptions.abort("Symlink creation unavailable");
    }
    assertThrows(IOException.class, this::install);
    assertTrue(hits.isEmpty());
    try (var paths = Files.list(other)) { assertEquals(0L, paths.count()); }
  }

  @Test void mismatched_valid_zip_never_falls_back() throws Exception {
    content.put(GH, zip("dist/totalcross-sdk.jar", "dist/vm/other"));
    reject("SHA-256 mismatch");
    assertFalse(hits.contains(S3));
  }

  @Test void truncated_download_fails_before_extraction() {
    content.put(GH, Arrays.copyOf(archive, archive.length - 20));
    reject("SHA-256 mismatch");
  }

  @Test void missing_checksum_refuses_both_downloads() {
    content.remove(GH + ".sha256");
    content.remove(S3 + ".sha256");
    reject("missing published SHA-256");
    assertFalse(hits.contains(GH) || hits.contains(S3));
  }

  @Test void malformed_ambiguous_or_unbound_digests_are_fatal() throws Exception {
    String line = sha(archive) + "  " + ZIP;
    for (String text : List.of("bad", " ", line + ".other", line + "\n" + line)) {
      content.put(GH + ".sha256", text.getBytes());
      reject("SDK integrity failure");
    }
    assertFalse(hits.contains(GH) || hits.contains(S3));
  }

  @Test void selects_exact_filename_in_sums() throws Exception {
    content.put("/gh/v" + VERSION + "/SHA256SUMS",
        ("0".repeat(64) + "  another.zip\n" + sha(archive) + " *" + ZIP).getBytes());
    content.remove(GH + ".sha256");
    install();
    assertFalse(hits.contains(S3));
  }

  @Test void requires_matching_metadata_and_mirror_after_github_archive_outage() throws Exception {
    statuses.put(GH, 503);
    publish(S3, zip("other"));
    reject("disagree");
    publish(S3, archive);
    s3Metadata = "0".repeat(64);
    reject("metadata");
    s3Metadata = sha(archive);
    install();
    assertTrue(hits.contains(S3));
  }

  @Test void rejects_unexpected_http_status() {
    statuses.put(GH, 206);
    statuses.put(S3, 500);
    reject("HTTP 206");
  }

  @Test void preserves_both_version_components_for_s3() throws Exception {
    for (String version : List.of("7.10.0", "10.2.0")) {
      String prefix = version.substring(0, version.lastIndexOf('.'));
      String path = "/s3/" + prefix + "/TotalCross-" + version + ".zip";
      publish(path, archive);
      statuses.put("/gh/v" + version + "/TotalCross-" + version + ".zip.sha256", 503);
      resolver.resolve(version, null);
      assertTrue(hits.contains(path));
    }
  }

  @Test void timeout_has_no_partial_install() {
    slow = GH + ".sha256";
    resolver = resolver(80);
    reject("Cannot download verified");
  }

  @Test void interrupted_request_leaves_no_install_and_stale_work_is_collected() throws Exception {
    Path stale = Files.createDirectories(temp.resolve("verified-v1/" + VERSION + ".pending"));
    Files.write(stale.resolve("partial"), new byte[]{1});
    Thread.currentThread().interrupt();
    try {
      assertThrows(IOException.class, this::install);
    } finally {
      Thread.interrupted();
    }
    install();
    assertFalse(Files.exists(stale));
  }

  @Test void concurrent_installers_share_one_verified_download() throws Exception {
    var pool = Executors.newFixedThreadPool(6);
    try {
      List<Future<Path>> results = new ArrayList<>();
      for (int i = 0; i < 6; ++i) results.add(pool.submit(() -> resolver(5000).resolve(VERSION, null)));
      for (var result : results) assertEquals(results.get(0).get(), result.get(10, TimeUnit.SECONDS));
      assertEquals(List.of(GH + ".sha256", GH), List.copyOf(hits));
    } finally { pool.shutdownNow(); }
  }

  @Test void refuses_corrupt_archives_and_incompatible_layout() throws Exception {
    publish(GH, Arrays.copyOf(archive, 16));
    assertThrows(IOException.class, this::install);
    publish(GH, zip("etc/wrong"));
    reject("Incompatible SDK");
  }

  @Test void rejects_unix_zip_symlink() throws Exception {
    byte[] bytes = archive.clone();
    int index = 0;
    while (bytes[index] != 'P' || bytes[index + 1] != 'K' || bytes[index + 2] != 1 || bytes[index + 3] != 2) ++index;
    bytes[index + 41] = (byte) 0xa0;
    publish(GH, bytes);
    reject("link");
  }

  @Test void rejects_absolute_traversal_and_windows_paths() throws Exception {
    for (String path : List.of("../escape", "/tmp/escape", "C:/escape", "a\\b", "a/../../out")) {
      publish(GH, zip(path));
      reject("Unsafe ZIP");
    }
  }
}
