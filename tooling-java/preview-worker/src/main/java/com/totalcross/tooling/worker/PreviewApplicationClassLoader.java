// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.worker;

import java.net.URL;
import java.net.URLClassLoader;

/** Child-first loader for application paths while keeping the worker and SDK parent-owned. */
final class PreviewApplicationClassLoader extends URLClassLoader {
  private static final java.util.concurrent.atomic.AtomicLong IDS = new java.util.concurrent.atomic.AtomicLong();

  PreviewApplicationClassLoader(URL[] applicationPaths, ClassLoader parent) {
    // StackTraceElement exposes this name even for an inherited callback from a retired selection.
    super("tc-loader-" + IDS.incrementAndGet(), applicationPaths, parent);
  }

  @Override
  protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
    synchronized (getClassLoadingLock(name)) {
      Class<?> loaded = findLoadedClass(name);
      if (loaded == null) {
        if (parentOwned(name)) {
          loaded = super.loadClass(name, false);
        } else {
          try {
            loaded = findClass(name);
          } catch (ClassNotFoundException missingFromApplication) {
            loaded = super.loadClass(name, false);
          }
        }
      }
      if (resolve) resolveClass(loaded);
      return loaded;
    }
  }

  private static boolean parentOwned(String name) {
    return name.startsWith("java.") || name.startsWith("javax.") || name.startsWith("jdk.")
        || name.startsWith("sun.") || name.startsWith("com.totalcross.tooling.")
        || name.startsWith("tc.preview.") || name.startsWith("tc.simulator.")
        || name.startsWith("totalcross.");
  }
}
