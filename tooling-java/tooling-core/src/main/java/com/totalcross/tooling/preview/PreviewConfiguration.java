// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.preview;

import com.totalcross.tooling.internal.Json;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/** The project-owned settings used by the authenticated preview coordinator. */
public record PreviewConfiguration(String mainWindow, List<String> launcherArgs, List<Path> classpath) {
  public PreviewConfiguration {
    mainWindow = mainWindow == null ? "" : mainWindow;
    launcherArgs = List.copyOf(launcherArgs == null ? List.of() : launcherArgs);
    classpath = List.copyOf(classpath == null ? List.of() : classpath);
  }

  public static PreviewConfiguration empty() { return new PreviewConfiguration("", List.of(), List.of()); }

  public static PreviewConfiguration read(Path file, Path project) throws IOException {
    if (file == null || !Files.isRegularFile(file)) return empty();
    try {
      Map<String, Object> settings = Json.readObject(Files.readString(file, StandardCharsets.UTF_8));
      if (!(settings.getOrDefault("mainWindow", "") instanceof String mainWindow)) {
        throw new IllegalArgumentException("expected a string for mainWindow");
      }
      LinkedHashSet<Path> entries = new LinkedHashSet<>();
      for (String key : List.of("classpath", "additionalClasspath", "classOutputPaths", "resourcePaths", "dependencyPaths")) {
        for (String value : array(settings, key)) {
          if (!value.isBlank()) entries.add(project.resolve(value).toAbsolutePath().normalize());
        }
      }
      return new PreviewConfiguration(mainWindow, array(settings, "launcherArgs"), List.copyOf(entries));
    } catch (IllegalArgumentException invalid) {
      throw new IOException("Invalid Preview configuration " + file + ": " + invalid.getMessage(), invalid);
    }
  }

  private static List<String> array(Map<String, Object> settings, String key) {
    return settings.containsKey(key) ? Json.strings(settings, key) : List.of();
  }
}
