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
  private final java.util.Set<Path> roots = new java.util.HashSet<>();
  private final java.util.Set<Path> activeRoots = new java.util.HashSet<>();
  private final java.util.Set<Path> archives = new java.util.HashSet<>();
  private final Consumer<Path> changed;
  private final ScheduledExecutorService debounce = Executors.newSingleThreadScheduledExecutor(task -> {
    Thread thread = new Thread(task, "totalcross-preview-output-debounce");
    thread.setDaemon(true);
    return thread;
  });
  private ScheduledFuture<?> pendingChange;
  private Path pendingPath;
  private volatile boolean running;
  private Thread thread;

  ProjectOutputWatcher(ProjectModel model, Consumer<Path> changed) throws IOException {
    this.watcher = FileSystems.getDefault().newWatchService();
    this.changed = changed;
    roots.add(model.classOutput().path().toAbsolutePath().normalize());
    model.resourceRoots().forEach(root -> {
      roots.add(root.path().toAbsolutePath().normalize());
    });
    for (Path entry : model.dependencies().entries()) {
      if (Files.isDirectory(entry)) roots.add(entry);
      else if (entry.toString().endsWith(".jar") && Files.isDirectory(entry.getParent())) {
        // Watch exact artifacts, including atomic replacement, without walking caches.
        archives.add(entry);
        registerDirectory(entry.getParent());
      }
    }
    for (Path root : roots) {
      if (Files.isDirectory(root)) {
        registerTree(root);
        activeRoots.add(root);
      }
    }
  }

  void start() {
    running = true;
    thread = new Thread(this::watch, "totalcross-preview-output-watcher");
    thread.setDaemon(true);
    thread.start();
  }

  private void registerTree(Path root) throws IOException {
    if (!Files.isDirectory(root)) return;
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
        checkRoots();
        if (key == null) continue;
        Path directory = directories.get(key);
        for (var event : key.pollEvents()) {
          Path changedPath = directory == null || !(event.context() instanceof Path path) ? null : directory.resolve(path);
          if (changedPath != null && relevant(changedPath)) {
            scheduleChange(changedPath);
            if (event.kind() == StandardWatchEventKinds.ENTRY_CREATE && Files.isDirectory(changedPath)) {
              registerTree(changedPath);
            }
          }
        }
        if (!key.reset()) {
          Path removed = directories.remove(key);
          if (removed != null) registered.remove(removed);
        }
      } catch (InterruptedException interrupted) {
        Thread.currentThread().interrupt();
        return;
      } catch (IOException | RuntimeException ignored) {
        // A directory may disappear during a compiler clean or atomic replace.
      }
    }
  }

  private synchronized void checkRoots() throws IOException {
    for (Path root : roots) {
      boolean exists = Files.isDirectory(root);
      if (exists && activeRoots.add(root)) {
        registerTree(root);
        scheduleChange(root);
      } else if (!exists) {
        if (activeRoots.remove(root)) {
          for (var entry : java.util.List.copyOf(directories.entrySet())) {
            if (entry.getValue().startsWith(root)) {
              entry.getKey().cancel();
              directories.remove(entry.getKey());
              registered.remove(entry.getValue());
            }
          }
        }
      }
    }
  }

  private boolean relevant(Path changedPath) {
    Path normalized = changedPath.toAbsolutePath().normalize();
    return archives.contains(normalized) || roots.stream().anyMatch(normalized::startsWith);
  }

  private synchronized void scheduleChange(Path path) {
    if (pendingChange != null) pendingChange.cancel(false);
    // A later class event in the same build must not hide a changed archive.
    if (pendingPath == null || !archives.contains(pendingPath)) pendingPath = path;
    pendingChange = debounce.schedule(this::deliver, 120, TimeUnit.MILLISECONDS);
  }

  private void deliver() {
    Path path;
    synchronized (this) {
      path = pendingPath;
      pendingPath = null;
    }
    if (running && path != null) changed.accept(path);
  }

  @Override public void close() throws IOException {
    running = false;
    if (thread != null) thread.interrupt();
    debounce.shutdownNow();
    watcher.close();
  }
}
