// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.worker;

import com.totalcross.tooling.protocol.FrameData;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/** Binds the worker to the SDK through the stable {@code tc.preview} contract. */
public final class ReflectiveRuntimeBridge implements WorkerRuntime {
  private final ClassLoader parentLoader;
  private final java.net.URL[] applicationPaths;
  private ClassLoader applicationLoader;
  private ClassLoader selectedLoader;
  private Object session;
  private Object launcher;
  private Method publicShow;
  private Method showContainer;
  private Method showControl;
  private Object eventLoop;
  private Object screen;
  private Method repaint;
  private Method updateScreen;
  private Method invokeLoop;
  private WorkerRuntime.FrameSink frameSink;
  private final Object fenceMonitor = new Object();
  private boolean collectingFenceFrame;
  private boolean streaming;
  private Thread fenceThread;
  private FrameData fencedFrame;
  // One scope per serialized START/SHOW. A late writer can only affect its captured scope.
  private volatile PresentationFailures presentation;

  public ReflectiveRuntimeBridge(ClassLoader applicationLoader) {
    this.parentLoader = applicationLoader.getParent();
    this.applicationPaths = applicationLoader instanceof java.net.URLClassLoader urlLoader
        ? urlLoader.getURLs() : new java.net.URL[0];
    this.applicationLoader = applicationLoader;
  }

  @Override
  public void start(String mainClass, String[] args, FrameSink sink) {
    try {
      this.frameSink = sink;
      if (session == null && applicationLoader instanceof PreviewApplicationClassLoader) {
        applicationLoader = new PreviewApplicationClassLoader(applicationPaths, parentLoader);
      }
      presentation = new PresentationFailures(Class.forName(mainClass, false, applicationLoader));
      Class<?> bootstrapType = Class.forName("tc.preview.PreviewBootstrap", true, applicationLoader);
      Class<?> sinkType = Class.forName("tc.preview.PreviewFrameSink", true, applicationLoader);
      Object frameSink = Proxy.newProxyInstance(applicationLoader, new Class<?>[] { sinkType },
          (proxy, method, values) -> {
            if (method.getName().equals("present")) {
              captureFrame(values[0]);
            }
            return null;
          });
      Method start = bootstrapType.getMethod("start", String.class, String[].class, ClassLoader.class, sinkType);
      session = start.invoke(null, mainClass, args == null ? new String[0] : args.clone(), applicationLoader, frameSink);
      try { publicShow = session.getClass().getMethod("show", String.class); }
      catch (NoSuchMethodException absent) { publicShow = null; }
      bindSimulator();
      awaitMainWindowReady();
      renderFence();
    } catch (ReflectiveOperationException e) {
      throw commandFailure("unable to start TotalCross preview session", e);
    } finally {
      presentation = null;
    }
  }

  private void captureFrame(Object snapshot) throws ReflectiveOperationException {
    synchronized (fenceMonitor) {
      if (collectingFenceFrame && Thread.currentThread() == fenceThread) fencedFrame = toFrame(snapshot);
      else if (streaming) frameSink.accept(toFrame(snapshot));
    }
  }

  private static FrameData toFrame(Object value) throws ReflectiveOperationException {
    Class<?> type = value.getClass();
    int width = (int) type.getMethod("getWidth").invoke(value);
    int height = (int) type.getMethod("getHeight").invoke(value);
    int stride = (int) type.getMethod("getStride").invoke(value);
    double density = (double) type.getMethod("getDensity").invoke(value);
    int[] pixels = (int[]) type.getMethod("copyPixels").invoke(value);
    return FrameData.takeOwnership(width, height, stride, density, pixels);
  }

  private void invoke(String name, Class<?>[] types, Object... args) {
    if (session == null) {
      return;
    }
    try {
      session.getClass().getMethod(name, types).invoke(session, args);
    } catch (ReflectiveOperationException e) {
      throw commandFailure("preview session command failed", e);
    }
  }

  public void pump() {
    invoke("pumpEvents", new Class<?>[0]);
    renderCurrent();
  }

  public void resize(int width, int height, double density) {
    invoke("resize", new Class<?>[] { int.class, int.class, double.class }, width, height, density);
    renderCurrent();
  }

  public void pointer(int x, int y, int button, boolean pressed) {
    invoke("pointer", new Class<?>[] { int.class, int.class, int.class, boolean.class }, x, y, button, pressed);
    renderCurrent();
  }

  public void key(int keyCode, boolean pressed, int modifiers) {
    invoke("key", new Class<?>[] { int.class, boolean.class, int.class }, keyCode, pressed, modifiers);
    renderCurrent();
  }

  public void show(String className) {
    if (session == null) throw new IllegalStateException("preview session has not started");
    try {
      present(className);
    } finally {
      presentation = null;
    }
  }

  private void present(String className) {
    synchronized (fenceMonitor) { streaming = false; }
    if (publicShow != null) {
      try {
        presentation = new PresentationFailures(Class.forName(className, false, applicationLoader));
        publicShow.invoke(session, className);
        renderFence();
        return;
      } catch (ReflectiveOperationException failure) {
        throw commandFailure("public PreviewSession.show failed", failure);
      }
    }
    ClassLoader nextLoader = newApplicationLoader();
    try {
      Class<?> selectedType = Class.forName(className, false, nextLoader);
      Class<?> mainWindowType = Class.forName("totalcross.ui.MainWindow", false, applicationLoader);
      Class<?> containerType = Class.forName("totalcross.ui.Container", false, applicationLoader);
      Class<?> controlType = Class.forName("totalcross.ui.Control", false, applicationLoader);
      if (mainWindowType.isAssignableFrom(selectedType)) {
        throw new IllegalStateException("MAIN_WINDOW: selected class is a MainWindow");
      }
      if (!controlType.isAssignableFrom(selectedType)) {
        throw new IllegalArgumentException(className + " is not a TotalCross MainWindow, Container, or Control");
      }
      Constructor<?> constructor;
      try {
        constructor = selectedType.getDeclaredConstructor();
      } catch (NoSuchMethodException error) {
        throw new IllegalArgumentException(className + " does not have a no-argument constructor", error);
      }
      if (!constructor.canAccess(null)) {
        throw new IllegalArgumentException(className + " does not have an accessible no-argument constructor");
      }
      Method showMethod = containerType.isAssignableFrom(selectedType) ? showContainer : showControl;
      presentation = new PresentationFailures(selectedType);
      Object selected = constructor.newInstance();
      try {
        showMethod.invoke(launcher, selected);
      } catch (InvocationTargetException executionFailure) {
        throw commandFailure("public TotalCross preview show API failed", executionFailure);
      }
      renderFence();
      ClassLoader previous = selectedLoader;
      selectedLoader = nextLoader;
      if (previous != null && previous != applicationLoader) closeLoader(previous);
    } catch (ReflectiveOperationException e) {
      if (nextLoader != applicationLoader) closeLoader(nextLoader);
      throw commandFailure("unable to show " + className + " in the TotalCross preview", e);
    } catch (RuntimeException e) {
      if (nextLoader != applicationLoader && nextLoader != selectedLoader) closeLoader(nextLoader);
      throw e;
    }
  }

  @Override
  public void eventLoopFailure(Throwable failure) {
    PresentationFailures active = presentation;
    if (active != null) active.report(failure);
  }

  private ClassLoader newApplicationLoader() {
    if (applicationPaths.length == 0) return applicationLoader;
    java.net.URL[] roots = java.util.Arrays.stream(applicationPaths)
        .filter(url -> "file".equals(url.getProtocol()) && url.getPath().endsWith("/"))
        .toArray(java.net.URL[]::new);
    return new PreviewApplicationClassLoader(roots, applicationLoader);
  }

  private void renderCurrent() {
    if (session == null) return;
    try { renderFence(); }
    catch (ReflectiveOperationException e) { throw commandFailure("SDK render fence failed", e); }
  }

  // Only the SDK 7.3.0 adapter knows the nested launcher layout.
  private void bindSimulator() throws ReflectiveOperationException {
    launcher = simulatorLauncher();
    if (publicShow == null) {
      showContainer = launcher.getClass().getMethod("showContainer",
          Class.forName("totalcross.ui.Container", false, applicationLoader));
      showControl = launcher.getClass().getMethod("showControl",
          Class.forName("totalcross.ui.Control", false, applicationLoader));
    }
    screen = launcher;
    Field eventLoopField = findField(launcher.getClass(), "eventLoop");
    if (!eventLoopField.trySetAccessible()) throw new IllegalAccessException("SDK event loop is inaccessible");
    // SDK 7.3.0 exposes a facade. Its nested runtime owns the screen and event loop.
    if (eventLoopField.get(launcher) == null) {
      Field delegate = findField(launcher.getClass(), "launcher");
      if (!delegate.trySetAccessible()) throw new IllegalAccessException("SDK runtime is inaccessible");
      screen = delegate.get(launcher);
    }
    eventLoop = eventLoopField.get(screen);
    updateScreen = screen.getClass().getMethod("updateScreen");
    repaint = Class.forName("totalcross.ui.Window", false, applicationLoader).getMethod("repaintActiveWindows");
    invokeLoop = eventLoop.getClass().getDeclaredMethod("invoke", Runnable.class, long.class);
    if (!invokeLoop.trySetAccessible()) throw new IllegalAccessException("SDK event loop fence is inaccessible");
  }

  // SDK 7.3.0 schedules initUI on a timer. A rendered App shell can precede it.
  // Read Container.started on the SDK thread. Back off only while it is false.
  private void awaitMainWindowReady() throws ReflectiveOperationException {
    Method current = Class.forName("totalcross.ui.MainWindow", false, applicationLoader).getMethod("getMainWindow");
    Field started = findField(current.getDeclaringClass(), "started");
    if (!started.trySetAccessible()) throw new IllegalAccessException("SDK MainWindow readiness is inaccessible");
    var ready = new java.util.concurrent.atomic.AtomicBoolean();
    Runnable check = () -> {
      try {
        Object window = current.invoke(null);
        ready.set(window != null && started.getBoolean(window));
      } catch (ReflectiveOperationException failure) {
        throw commandFailure("could not inspect SDK MainWindow readiness", failure);
      }
    };
    long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(12);
    long backoff = 100_000;
    while (true) {
      throwIfEventLoopFailed();
      long remaining = deadline - System.nanoTime();
      if (remaining <= 0 || !Boolean.TRUE.equals(invokeLoop.invoke(eventLoop, check,
          Math.max(1L, java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(remaining))))) {
        throw new IllegalStateException("SDK MainWindow initUI did not become ready");
      }
      throwIfEventLoopFailed();
      if (ready.get()) return;
      if (Thread.currentThread().isInterrupted()) throw new IllegalStateException("SDK startup interrupted");
      java.util.concurrent.locks.LockSupport.parkNanos(backoff);
      backoff = Math.min(5_000_000, backoff * 2);
    }
  }

  private void renderFence() throws ReflectiveOperationException {
    throwIfEventLoopFailed();
    Runnable render = () -> {
      synchronized (fenceMonitor) {
        fencedFrame = null;
        fenceThread = Thread.currentThread();
        collectingFenceFrame = true;
      }
      try { repaint.invoke(null); updateScreen.invoke(screen); }
      catch (ReflectiveOperationException e) { throw commandFailure("SDK render failed", e); }
      finally {
        synchronized (fenceMonitor) {
          collectingFenceFrame = false;
          fenceThread = null;
        }
      }
    };
    Object completed = invokeLoop.invoke(eventLoop, render, 10000L);
    throwIfEventLoopFailed();
    if (!Boolean.TRUE.equals(completed)) throw new IllegalStateException("SDK render fence timed out");
    FrameData frame;
    synchronized (fenceMonitor) { frame = fencedFrame; fencedFrame = null; }
    if (frame == null) throw new IllegalStateException("SDK render fence produced no frame");
    frameSink.accept(frame);
    synchronized (fenceMonitor) { streaming = true; }
  }

  private void throwIfEventLoopFailed() {
    PresentationFailures active = presentation;
    Throwable failure = active == null ? null : active.failure();
    if (failure == null) return;
    StackTraceElement source = null;
    for (StackTraceElement frame : failure.getStackTrace()) {
      if (!frame.getClassName().startsWith("tc.simulator.EventLoop")) {
        // Keep the internal loader identity out of the user-facing source link.
        source = new StackTraceElement(frame.getClassName(), frame.getMethodName(),
            frame.getFileName(), frame.getLineNumber());
        break;
      }
    }
    String location = source == null ? "" : " at " + source;
    String detail = failure.getMessage();
    throw new IllegalStateException("SDK event loop failed" + location
        + (detail == null || detail.isBlank() ? "" : ": " + detail), failure);
  }

  private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
    for (Class<?> current = type; current != null; current = current.getSuperclass()) {
      try { return current.getDeclaredField(name); } catch (NoSuchFieldException ignored) { }
    }
    throw new NoSuchFieldException(name);
  }

  private static void closeLoader(ClassLoader loader) {
    if (loader instanceof PreviewApplicationClassLoader urlLoader) {
      try { urlLoader.close(); } catch (java.io.IOException e) { throw new IllegalStateException("unable to close application loader", e); }
    }
  }

  private Object simulatorLauncher() throws ReflectiveOperationException {
    Field launcher = findField(session.getClass(), "launcher");
    if (!launcher.trySetAccessible()) {
      throw new IllegalAccessException("the preview session does not expose its simulator launcher");
    }
    Object value = launcher.get(session);
    if (value == null) throw new IllegalStateException("the preview simulator launcher is unavailable");
    return value;
  }

  public void close() {
    synchronized (fenceMonitor) { streaming = false; }
    invoke("close", new Class<?>[0]);
    session = launcher = screen = eventLoop = null;
    publicShow = showContainer = showControl = invokeLoop = repaint = updateScreen = null;
    if (selectedLoader != null) closeLoader(selectedLoader);
    selectedLoader = null;
    closeLoader(applicationLoader);
  }

  private static IllegalStateException commandFailure(String message, ReflectiveOperationException error) {
    Throwable cause = error instanceof InvocationTargetException && error.getCause() != null
        ? error.getCause() : error;
    String detail = cause.getMessage();
    return new IllegalStateException(message + (detail == null || detail.isBlank() ? "" : ": " + detail), cause);
  }
}
