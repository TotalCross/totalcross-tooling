// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.sdk;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** A managed SDK ZIP may only contain directories and ordinary files. */
final class SdkZip {
  private SdkZip() {}

  static void extract(Path archive, Path home) throws IOException {
    try (ZipFile zip = new ZipFile(archive.toFile())) {
      checkTypes(archive, zip.size());
      boolean wrapped = zip.getEntry("TotalCross/dist/totalcross-sdk.jar") != null;
      Files.createDirectory(home);
      Path base = home.toAbsolutePath().normalize();
      var names = new HashSet<String>();
      var entries = zip.entries();
      long total = 0;
      byte[] buffer = new byte[64 * 1024];
      while (entries.hasMoreElements()) {
        SdkReleaseDownload.checkInterrupted();
        ZipEntry entry = entries.nextElement();
        String name = entry.getName();
        if (!names.add(name) || name.isBlank() || name.startsWith("/") || name.contains("\\")
            || name.contains(":") || name.contains("//") || name.indexOf(0) >= 0
            || ("/" + name + "/").contains("/../") || ("/" + name + "/").contains("/./")) {
          throw new IOException("Unsafe ZIP entry or duplicate path");
        }
        if (wrapped) {
          if (!name.startsWith("TotalCross/")) throw new IOException("Unexpected file outside SDK directory");
          name = name.substring("TotalCross/".length());
        }
        Path target = base.resolve(name).normalize();
        if (!target.startsWith(base)) throw new IOException("Unsafe SDK ZIP path");
        if (entry.isDirectory()) {
          Files.createDirectories(target);
          continue;
        }
        Files.createDirectories(target.getParent());
        CRC32 crc = new CRC32();
        long size = 0;
        try (var input = zip.getInputStream(entry);
             var output = Files.newOutputStream(target, StandardOpenOption.CREATE_NEW)) {
          for (int n; (n = input.read(buffer)) >= 0; ) {
            SdkReleaseDownload.checkInterrupted();
            total += n;
            size += n;
            if (total > 4L * 1024 * 1024 * 1024) throw new IOException("SDK extraction exceeds 4 GiB");
            crc.update(buffer, 0, n);
            output.write(buffer, 0, n);
          }
        }
        if (size != entry.getSize() || crc.getValue() != entry.getCrc()) {
          throw new IOException("Corrupt SDK ZIP member");
        }
      }
    }
  }

  // JDK 17 ZipEntry omits Unix file type bits. Check them in the central directory
  // before extracting. Refuse split archives and ZIP64 rather than guess offsets.
  private static void checkTypes(Path archive, int count) throws IOException {
    try (RandomAccessFile file = new RandomAccessFile(archive.toFile(), "r")) {
      int size = (int) Math.min(file.length(), 22 + 65535);
      ByteBuffer tail = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
      file.seek(file.length() - size);
      file.readFully(tail.array());
      for (int i = size - 22; i >= 0; --i) {
        if (tail.getInt(i) != 0x06054b50 || i + 22 + tail.getChar(i + 20) != size) continue;
        long end = file.length() - size + i;
        int start = tail.getInt(i + 16);
        if (count >= 65535 || tail.getInt(i + 4) != 0 || tail.getChar(i + 8) != count
            || tail.getChar(i + 10) != count || start < 0 || end - start != tail.getInt(i + 12)) break;
        file.seek(start);
        ByteBuffer header = ByteBuffer.allocate(46).order(ByteOrder.LITTLE_ENDIAN);
        for (int n = 0; n < count; ++n) {
          file.readFully(header.array());
          if (header.getInt(0) != 0x02014b50) throw new IOException("Invalid SDK ZIP entry header");
          int type = header.getChar(40) & 0170000;
          if (type != 0 && type != 0100000 && type != 0040000) {
            throw new IOException("Refusing link or special file in SDK ZIP");
          }
          file.seek(file.getFilePointer() + header.getChar(28) + header.getChar(30) + header.getChar(32));
        }
        if (file.getFilePointer() == end) return;
        break;
      }
      throw new IOException("Unsupported or invalid SDK ZIP directory");
    }
  }
}
