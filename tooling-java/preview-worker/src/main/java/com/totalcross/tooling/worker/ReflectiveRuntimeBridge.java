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
  private WorkerRuntime.FrameSink frameSink;
  private final Object fenceMonitor = new Object();
  private boolean collectingFenceFrame;
  private Thread fenceThread;
  private FrameData fencedFrame;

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
      Class<?> bootstrapType = Class.forName("tc.preview.PreviewBootstrap", true, applicationLoader);
      Class<?> sinkType = Class.forName("tc.preview.PreviewFrameSink", true, applicationLoader);
      Object frameSink = Proxy.newProxyInstance(applicationLoader, new Class<?>[] { sinkType },
          (proxy, method, values) -> {
            if (method.getName().equals("present")) {
              captureFrame(toFrame(values[0]));
            }
            return null;
          });
      Method start = bootstrapType.getMethod("start", String.class, String[].class, ClassLoader.class, sinkType);
      session = start.invoke(null, mainClass, args == null ? new String[0] : args.clone(), applicationLoader, frameSink);
      renderFence(simulatorLauncher());
    } catch (ReflectiveOperationException e) {
      throw commandFailure("unable to start TotalCross preview session", e);
    }
  }

  private void captureFrame(FrameData frame) {
    synchronized (fenceMonitor) {
      if (collectingFenceFrame && Thread.currentThread() == fenceThread) fencedFrame = frame;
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
    ClassLoader nextLoader = newApplicationLoader();
    try {
      Class<?> selectedType = Class.forName(className, false, nextLoader);
      Class<?> mainWindowType = Class.forName("totalcross.ui.MainWindow", false, applicationLoader);
      Class<?> containerType = Class.forName("totalcross.ui.Container", false, applicationLoader);
      Class<?> controlType = Class.forName("totalcross.ui.Control", false, applicationLoader);
      if (mainWindowType.isAssignableFrom(selectedType)) {
        closeLoader(nextLoader);
        throw new IllegalStateException("MAIN_WINDOW: selected class is a MainWindow");
      }
      if (!controlType.isAssignableFrom(selectedType)) {
        closeLoader(nextLoader);
        throw new IllegalArgumentException(className + " is not a TotalCross MainWindow, Container, or Control");
      }
      Constructor<?> constructor;
      try {
        constructor = selectedType.getDeclaredConstructor();
      } catch (NoSuchMethodException error) {
        closeLoader(nextLoader);
        throw new IllegalArgumentException(className + " does not have a no-argument constructor", error);
      }
      if (!constructor.canAccess(null)) {
        closeLoader(nextLoader);
        throw new IllegalArgumentException(className + " does not have an accessible no-argument constructor");
      }
      Object launcher = simulatorLauncher();
      boolean container = containerType.isAssignableFrom(selectedType);
      Method showMethod;
      try {
        showMethod = launcher.getClass().getMethod(container ? "showContainer" : "showControl",
            container ? containerType : controlType);
      } catch (NoSuchMethodException missing) {
        closeLoader(nextLoader);
        throw new IllegalStateException("SHOW_UNSUPPORTED: SDK has no public preview show API", missing);
      }
      Object selected = constructor.newInstance();
      try {
        showMethod.invoke(launcher, selected);
      } catch (InvocationTargetException executionFailure) {
        throw commandFailure("public TotalCross preview show API failed", executionFailure);
      }
      renderFence(launcher);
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

  private ClassLoader newApplicationLoader() {
    return applicationPaths.length > 0 ? new PreviewApplicationClassLoader(applicationPaths, applicationLoader) : applicationLoader;
  }

  private void renderCurrent() {
    if (session == null) return;
    try { renderFence(simulatorLauncher()); }
    catch (ReflectiveOperationException e) { throw commandFailure("SDK render fence failed", e); }
  }

  private void renderFence(Object launcher) throws ReflectiveOperationException {
    Field eventLoopField = findField(launcher.getClass(), "eventLoop");
    if (!eventLoopField.trySetAccessible()) throw new IllegalAccessException("SDK event loop is inaccessible");
    // SDK 7.3.0 exposes a facade. Its nested runtime owns the screen and event loop.
    if (eventLoopField.get(launcher) == null) {
      Field delegate = findField(launcher.getClass(), "launcher");
      if (!delegate.trySetAccessible()) throw new IllegalAccessException("SDK runtime is inaccessible");
      launcher = delegate.get(launcher);
    }
    final Object screen = launcher;
    Object eventLoop = eventLoopField.get(screen);
    Method updateScreen = launcher.getClass().getMethod("updateScreen");
    Method repaint = Class.forName("totalcross.ui.Window", false, applicationLoader).getMethod("repaintActiveWindows");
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
    Method invoke = eventLoop.getClass().getDeclaredMethod("invoke", Runnable.class, long.class);
    if (!invoke.trySetAccessible()) throw new IllegalAccessException("SDK event loop fence is inaccessible");
    Object completed = invoke.invoke(eventLoop, render, 10000L);
    if (!Boolean.TRUE.equals(completed)) throw new IllegalStateException("SDK render fence timed out");
    FrameData frame;
    synchronized (fenceMonitor) { frame = fencedFrame; fencedFrame = null; }
    if (frame == null) throw new IllegalStateException("SDK render fence produced no frame");
    frameSink.accept(frame);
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
    Field launcher = session.getClass().getDeclaredField("launcher");
    if (!launcher.trySetAccessible()) {
      throw new IllegalAccessException("the preview session does not expose its simulator launcher");
    }
    Object value = launcher.get(session);
    if (value == null) throw new IllegalStateException("the preview simulator launcher is unavailable");
    return value;
  }

  public void close() {
    invoke("close", new Class<?>[0]);
    session = null;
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
