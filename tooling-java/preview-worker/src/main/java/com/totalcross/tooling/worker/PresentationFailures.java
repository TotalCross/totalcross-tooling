// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.worker;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Application owners of a single presentation. Never cache a class or its loader. */
final class PresentationFailures {
  private record Owner(String name, String loader) {
    boolean matches(StackTraceElement frame) {
      return Objects.equals(loader, frame.getClassLoaderName())
          && (name.equals(frame.getClassName()) || frame.getClassName().startsWith(name + "$"));
    }
  }

  private final List<Owner> owners = new ArrayList<>();
  private volatile Throwable failure;

  PresentationFailures(Class<?> selected) {
    for (Class<?> type = selected; type != null; type = type.getSuperclass()) {
      if (type.getName().startsWith("totalcross.ui.") || type.getClassLoader() == null) break;
      owners.add(new Owner(type.getName(), type.getClassLoader().getName()));
    }
  }

  void report(Throwable cause) {
    for (StackTraceElement frame : cause.getStackTrace()) {
      for (Owner owner : owners) {
        if (owner.matches(frame)) {
          if (failure == null) failure = cause;
          return;
        }
      }
    }
  }

  Throwable failure() { return failure; }
}
