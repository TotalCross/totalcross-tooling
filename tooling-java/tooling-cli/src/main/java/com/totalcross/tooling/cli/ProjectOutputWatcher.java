// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.cli;

import com.totalcross.tooling.build.ProjectModel;
import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardWatchEventKinds;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.function.Consumer;
import java.util.stream.Stream;

/** Watches compiled classes and runtime resources for external build updates. */
final class ProjectOutputWatcher implements AutoCloseable {
  private final WatchService watcher;
  private final Map<WatchKey, Path> directories = new HashMap<>();
  private final java.util.Set<Path> registered = new java.util.HashSet<>();
  private final Consumer<Path> changed;
  private final ScheduledExecutorService debounce = Executors.newSingleThreadScheduledExecutor(task -> {
    Thread thread = new Thread(task, "totalcross-preview-output-debounce");
    thread.setDaemon(true);
    return thread;
  });
  private ScheduledFuture<?> pendingChange;
  private volatile boolean running;
  private Thread thread;

  ProjectOutputWatcher(ProjectModel model, Consumer<Path> changed) throws IOException {
    this.watcher = FileSystems.getDefault().newWatchService();
    this.changed = changed;
    registerTree(model.classOutput().path());
    model.resourceRoots().forEach(root -> {
      try { registerTree(root.path()); } catch (IOException ignored) { }
    });
  }

  void start() {
    running = true;
    thread = new Thread(this::watch, "totalcross-preview-output-watcher");
    thread.setDaemon(true);
    thread.start();
  }

  private void registerTree(Path root) throws IOException {
    if (!Files.isDirectory(root)) {
      Path ancestor = root.toAbsolutePath().normalize();
      while (ancestor != null && !Files.isDirectory(ancestor)) ancestor = ancestor.getParent();
      if (ancestor != null) registerDirectory(ancestor);
      return;
    }
    try (Stream<Path> paths = Files.walk(root)) {
      for (Path path : paths.filter(Files::isDirectory).toList()) registerDirectory(path);
    }
  }

  private void registerDirectory(Path path) throws IOException {
    Path normalized = path.toAbsolutePath().normalize();
    if (!registered.add(normalized)) return;
    WatchKey key = normalized.register(watcher, StandardWatchEventKinds.ENTRY_CREATE,
        StandardWatchEventKinds.ENTRY_MODIFY, StandardWatchEventKinds.ENTRY_DELETE);
    directories.put(key, normalized);
  }

  private void watch() {
    while (running) {
      try {
        WatchKey key = watcher.poll(250, TimeUnit.MILLISECONDS);
        if (key == null) continue;
        Path directory = directories.get(key);
        for (var event : key.pollEvents()) {
          Path changedPath = directory == null ? null : directory.resolve((Path) event.context());
          if (changedPath != null && event.kind() == StandardWatchEventKinds.ENTRY_CREATE
              && Files.isDirectory(changedPath)) registerTree(changedPath);
          if (changedPath != null) scheduleChange(changedPath);
        }
        if (!key.reset()) directories.remove(key);
      } catch (InterruptedException interrupted) {
        Thread.currentThread().interrupt();
        return;
      } catch (IOException | RuntimeException ignored) {
        // A directory may disappear during a compiler clean or atomic replace.
      }
    }
  }

  private synchronized void scheduleChange(Path path) {
    if (pendingChange != null) pendingChange.cancel(false);
    pendingChange = debounce.schedule(() -> changed.accept(path), 120, TimeUnit.MILLISECONDS);
  }

  @Override public void close() throws IOException {
    running = false;
    if (thread != null) thread.interrupt();
    debounce.shutdownNow();
    watcher.close();
  }
}
