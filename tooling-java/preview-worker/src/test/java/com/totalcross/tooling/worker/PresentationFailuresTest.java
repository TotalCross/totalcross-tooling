// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.worker;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URL;
import org.junit.jupiter.api.Test;
import totalcross.ui.Container;

class PresentationFailuresTest {
  static class FailBase extends Container { }
  static class Poster extends FailBase { }
  static class Badge extends Container { }

  private static Throwable failure(Class<?> owner) {
    Throwable thrown = new IllegalStateException("Postcard unavailable");
    thrown.setStackTrace(new StackTraceElement[] {
        new StackTraceElement(owner.getClassLoader().getName(), null, null, owner.getName(),
            "initUI", owner.getSimpleName() + ".java", 24)
    });
    return thrown;
  }

  @Test
  void matchesDirectAndInheritedFailuresButNeverSdkOrUnrelatedFrames() {
    for (Class<?> owner : new Class<?>[] { Poster.class, FailBase.class }) {
      var request = new PresentationFailures(Poster.class);
      request.report(failure(Container.class));
      request.report(failure(Badge.class));
      assertNull(request.failure());
      Throwable expected = failure(owner);
      request.report(expected);
      assertSame(expected, request.failure());
      assertEquals(owner.getSimpleName() + ".java", request.failure().getStackTrace()[0].getFileName());
    }
  }

  @Test
  void rejectsDelayedEventsAcrossSelectionAndSameNameReload() throws Exception {
    URL[] roots = {previewfixture.PreviewContainer.class.getProtectionDomain().getCodeSource().getLocation()};
    try (var first = new PreviewApplicationClassLoader(roots, getClass().getClassLoader());
         var second = new PreviewApplicationClassLoader(roots, getClass().getClassLoader())) {
      String name = "previewfixture.PreviewContainer";
      var old = new PresentationFailures(first.loadClass(name));
      var next = new PresentationFailures(second.loadClass(name));
      Throwable delayed = failure(first.loadClass(name));
      old.report(delayed);
      next.report(delayed);
      assertSame(delayed, old.failure());
      assertNull(next.failure());
      next.report(failure(second.loadClass(name)));
      assertNotNull(next.failure());
    }
  }
}
