// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.worker;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class SdkEventLoopFailureSignalTest {
  @Test
  void capturesOnlyTypedFailuresReportedByTheSdkEventLoop() throws Exception {
    PrintStream original = System.err;
    System.setErr(new PrintStream(new ByteArrayOutputStream()));
    List<Throwable> captured = new ArrayList<>();
    try (SdkEventLoopFailureSignal ignored = new SdkEventLoopFailureSignal(captured::add)) {
      Thread eventLoop = new Thread(() -> {
        System.err.println("application text: java.lang.IllegalStateException");
        new IllegalArgumentException("ordinary app exception").printStackTrace();
        tc.simulator.EventLoop.reportFailure(new IllegalStateException("initUI failed"));
      }, "TotalCross Simulator Event Loop");
      eventLoop.start();
      eventLoop.join();
    } finally {
      System.setErr(original);
    }
    assertEquals(1, captured.size());
    assertEquals("initUI failed", captured.get(0).getMessage());
  }
}
