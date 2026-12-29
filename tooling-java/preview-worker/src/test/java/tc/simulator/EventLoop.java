// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package tc.simulator;

public final class EventLoop {
  private EventLoop() { }
  public static void reportFailure(Throwable failure) { failure.printStackTrace(); }
}
