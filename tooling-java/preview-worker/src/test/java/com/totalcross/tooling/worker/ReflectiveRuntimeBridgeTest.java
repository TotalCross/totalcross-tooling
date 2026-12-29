// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.worker;

import static org.junit.jupiter.api.Assertions.*;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tc.simulator.Launcher;

class ReflectiveRuntimeBridgeTest {
  public static class FailBase extends totalcross.ui.Container {
    void initUI() { throw new IllegalStateException("Postcard unavailable"); }
  }
  public static class Poster extends FailBase { }

  @Test
  void inheritedFailureNeverPublishesPartialPixelsAndRepairRecovers() {
    var bridge = new ReflectiveRuntimeBridge(getClass().getClassLoader());
    List<com.totalcross.tooling.protocol.FrameData> frames = new ArrayList<>();
    try {
      bridge.start("previewfixture.PreviewMainWindow", new String[0], frames::add);
      Launcher.onPresent = () -> {
        try { new Poster().initUI(); }
        catch (RuntimeException failure) { bridge.eventLoopFailure(failure); }
      };
      for (int i = 0; i < 2; i++) {
        var failure = assertThrows(IllegalStateException.class, () -> bridge.show(Poster.class.getName()));
        assertTrue(failure.getMessage().contains("FailBase.initUI"));
        assertEquals(1, frames.size());
      }
      bridge.show("previewfixture.PreviewControl");
      assertEquals(2, frames.size(), "a delayed Poster error cannot affect another selection");
      Launcher.onPresent = null;
      bridge.show(Poster.class.getName());
      assertEquals(3, frames.size());
    } finally {
      Launcher.onPresent = null;
      bridge.close();
    }
  }

  @Test
  void failedStartupSuppressesTheFirstFrame() {
    var bridge = new ReflectiveRuntimeBridge(getClass().getClassLoader());
    List<com.totalcross.tooling.protocol.FrameData> frames = new ArrayList<>();
    Launcher.onPresent = () -> {
      var failure = new IllegalStateException("startup");
      failure.setStackTrace(new StackTraceElement[] {
          new StackTraceElement(previewfixture.PreviewMainWindow.class.getClassLoader().getName(),
              null, null, "previewfixture.PreviewMainWindow", "initUI", "PreviewMainWindow.java", 24)
      });
      bridge.eventLoopFailure(failure);
    };
    try {
      var failure = assertThrows(IllegalStateException.class,
          () -> bridge.start("previewfixture.PreviewMainWindow", new String[0], frames::add));
      assertTrue(failure.getMessage().contains("PreviewMainWindow.java:24"));
      assertTrue(frames.isEmpty());
    } finally {
      Launcher.onPresent = null;
      bridge.close();
    }
  }

  @Test
  void publicSessionShowHasPriorityAndAnExecutionFailureDoesNotRetry() {
    ReflectiveRuntimeBridge bridge = new ReflectiveRuntimeBridge(getClass().getClassLoader());
    bridge.start("previewfixture.PreviewMainWindow", new String[] { "future" }, ignored -> { });
    bridge.show("previewfixture.PreviewControl");
    assertEquals("previewfixture.PreviewControl", tc.preview.PreviewBootstrap.FutureSession.called);
    IllegalStateException failure = assertThrows(IllegalStateException.class,
        () -> bridge.show("previewfixture.PreviewContainer"));
    assertTrue(failure.getMessage().contains("rejected"));
    assertEquals("", Launcher.last.action);
    bridge.close();
  }

  @Test
  void presentsEachSupportedTotalCrossUiType() {
    ReflectiveRuntimeBridge bridge = new ReflectiveRuntimeBridge(getClass().getClassLoader());
    List<com.totalcross.tooling.protocol.FrameData> frames = new ArrayList<>();
    bridge.start("previewfixture.PreviewMainWindow", new String[0], frames::add);

    assertEquals(1, frames.size(), "startup publishes only the event-loop render-fence frame");
    assertEquals("", Launcher.last.action);

    bridge.show("previewfixture.PreviewContainer");
    assertEquals(2, frames.size(), "SHOW publishes only its event-loop render-fence frame");
    assertEquals("container", Launcher.last.action);

    bridge.show("previewfixture.PreviewControl");
    assertEquals("control", Launcher.last.action);
    assertEquals(3, frames.size());
    assertEquals(0, Launcher.last.pumpCount);
  }

  @Test
  void reportsMainWindowFallbackBeforeMutatingTheSimulator() {
    ReflectiveRuntimeBridge bridge = new ReflectiveRuntimeBridge(getClass().getClassLoader());
    bridge.start("previewfixture.PreviewMainWindow", new String[0], ignored -> { });

    IllegalStateException fallback = assertThrows(IllegalStateException.class,
        () -> bridge.show("previewfixture.PreviewMainWindow"));
    assertTrue(fallback.getMessage().startsWith("MAIN_WINDOW:"));
    assertEquals("", Launcher.last.action);
  }

  @Test
  void reportsPublicApiExecutionFailureWithoutMainWindowFallback() {
    ReflectiveRuntimeBridge bridge = new ReflectiveRuntimeBridge(getClass().getClassLoader());
    bridge.start("previewfixture.PreviewMainWindow", new String[0], ignored -> { });
    Launcher.failShow = true;
    try {
      IllegalStateException failure = assertThrows(IllegalStateException.class,
          () -> bridge.show("previewfixture.PreviewContainer"));
      assertTrue(failure.getMessage().contains("public TotalCross preview show API failed"));
      assertFalse(failure.getMessage().startsWith("MAIN_WINDOW:"));
      assertEquals("container", Launcher.last.action);
    } finally {
      Launcher.failShow = false;
      bridge.close();
    }
  }

  @Test
  void rejectsUnsupportedClassesAndClassesWithoutDefaultConstructors() {
    ReflectiveRuntimeBridge bridge = new ReflectiveRuntimeBridge(getClass().getClassLoader());
    bridge.start("previewfixture.PreviewMainWindow", new String[0], ignored -> { });

    IllegalArgumentException unsupported = assertThrows(IllegalArgumentException.class,
        () -> bridge.show("previewfixture.UnsupportedPreviewType"));
    assertTrue(unsupported.getMessage().contains("MainWindow, Container, or Control"));

    IllegalArgumentException missingConstructor = assertThrows(IllegalArgumentException.class,
        () -> bridge.show("previewfixture.NoDefaultConstructorControl"));
    assertTrue(missingConstructor.getMessage().contains("no-argument constructor"));
  }
}
