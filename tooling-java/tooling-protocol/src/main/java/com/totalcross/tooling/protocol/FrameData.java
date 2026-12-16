// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.protocol;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Immutable ARGB snapshot. Stride is measured in pixels, including any row padding. */
public final class FrameData {
  static final int HEADER = 24;
  private final int width, height, stride;
  private final double density;
  private final int[] pixels;

  public FrameData(int width, int height, int stride, double density, int[] pixels) {
    this(width, height, stride, density, pixels, false);
  }

  private FrameData(int width, int height, int stride, double density, int[] pixels, boolean owned) {
    validate(width, height, stride, density, pixels == null ? -1 : pixels.length);
    this.width = width;
    this.height = height;
    this.stride = stride;
    this.density = density;
    this.pixels = owned ? pixels : pixels.clone();
  }

  /** Transfer an exclusive snapshot. The caller must never mutate or recycle this array. */
  public static FrameData takeOwnership(int width, int height, int stride, double density, int[] pixels) {
    return new FrameData(width, height, stride, density, pixels, true);
  }

  public int width() { return width; }
  public int height() { return height; }
  public int stride() { return stride; }
  public double density() { return density; }
  public int[] pixels() { return pixels.clone(); }

  public void copyRowsTo(int[] destination) {
    if (destination.length < width * height) throw new IllegalArgumentException("short destination");
    for (int y = 0; y < height; y++) System.arraycopy(pixels, y * stride, destination, y * width, width);
  }

  private static void validate(int width, int height, int stride, double density, int count) {
    if (width <= 0 || height <= 0 || stride < width || !Double.isFinite(density) || density <= 0
        || (long) stride * height != count || count > (ProtocolCodec.MAX_FRAME_PAYLOAD - HEADER) / 4) {
      throw new IllegalArgumentException("invalid or oversized frame dimensions");
    }
  }

  int size() { return HEADER + pixels.length * 4; }

  void encodeInto(byte[] destination) {
    ByteBuffer data = ByteBuffer.wrap(destination).order(ByteOrder.BIG_ENDIAN);
    data.putInt(width).putInt(height).putInt(stride).putDouble(density).putInt(pixels.length);
    data.asIntBuffer().put(pixels);
  }

  public byte[] encode() {
    byte[] destination = new byte[size()];
    encodeInto(destination);
    return destination;
  }

  public static FrameData decode(byte[] bytes) {
    if (bytes == null || bytes.length < HEADER) throw new IllegalArgumentException("invalid frame payload");
    ByteBuffer data = ByteBuffer.wrap(bytes).order(ByteOrder.BIG_ENDIAN);
    int width = data.getInt(), height = data.getInt(), stride = data.getInt();
    double density = data.getDouble();
    int length = data.getInt();
    validate(width, height, stride, density, length);
    if (data.remaining() != length * 4) throw new IllegalArgumentException("invalid frame length");
    int[] pixels = new int[length];
    data.asIntBuffer().get(pixels);
    return takeOwnership(width, height, stride, density, pixels);
  }
}
