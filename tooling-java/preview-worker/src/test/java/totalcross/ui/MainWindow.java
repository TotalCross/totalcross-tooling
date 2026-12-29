// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package totalcross.ui;

public class MainWindow extends Container {
  private static MainWindow current;
  public MainWindow() { current = this; started = false; }
  public static MainWindow getMainWindow() { return current; }
  public static void completeStartup() { if (current != null) current.started = true; }
}
