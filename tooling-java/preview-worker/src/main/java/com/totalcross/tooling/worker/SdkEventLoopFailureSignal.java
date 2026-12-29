// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.worker;

import java.io.PrintStream;
import java.util.Objects;
import java.util.function.Consumer;

/** Captures only typed exceptions reported by the SDK simulator event loop. */
final class SdkEventLoopFailureSignal implements AutoCloseable {
  private static final String EVENT_LOOP_THREAD = "TotalCross Simulator Event Loop";
  private static final String EVENT_LOOP_CLASS = "tc.simulator.EventLoop";
  private final PrintStream original;
  private final Consumer<Throwable> receiver;
  private final PrintStream tee;

  SdkEventLoopFailureSignal(Consumer<Throwable> receiver) {
    this.receiver = Objects.requireNonNull(receiver);
    original = System.err;
    tee = new PrintStream(original) {
      @Override public void println(Object value) {
        if (value instanceof Throwable failure && isEventLoopFailure()) {
          SdkEventLoopFailureSignal.this.receiver.accept(failure);
        }
        super.println(value);
      }
    };
    System.setErr(tee);
  }

  private static boolean isEventLoopFailure() {
    if (!EVENT_LOOP_THREAD.equals(Thread.currentThread().getName())) return false;
    for (StackTraceElement frame : Thread.currentThread().getStackTrace()) {
      if (EVENT_LOOP_CLASS.equals(frame.getClassName()) && "reportFailure".equals(frame.getMethodName())) {
        return true;
      }
    }
    return false;
  }

  @Override public void close() {
    if (System.err == tee) System.setErr(original);
    tee.flush();
  }
}
