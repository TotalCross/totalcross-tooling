// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.cli;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Incrementally reads complete newline terminated commands from an append-only file. */
final class ControlFileTailer {
  private final Path file;
  private long position;

  ControlFileTailer(Path file, boolean startAtEnd) throws IOException {
    this.file = file;
    if (startAtEnd) position = Files.size(file);
  }

  List<String> readAvailable() throws IOException {
    List<String> lines = new ArrayList<>();
    try (RandomAccessFile input = new RandomAccessFile(file.toFile(), "r")) {
      if (input.length() < position) position = 0;
      input.seek(position);
      long lineStart = position;
      java.io.ByteArrayOutputStream line = new java.io.ByteArrayOutputStream();
      int value;
      while ((value = input.read()) >= 0) {
        if (value == '\n') {
          byte[] bytes = line.toByteArray();
          int length = bytes.length > 0 && bytes[bytes.length - 1] == '\r' ? bytes.length - 1 : bytes.length;
          lines.add(new String(bytes, 0, length, StandardCharsets.UTF_8));
          line.reset();
          lineStart = input.getFilePointer();
        } else {
          line.write(value);
        }
      }
      position = lineStart;
    }
    return lines;
  }
}
