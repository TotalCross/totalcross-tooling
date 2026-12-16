// Copyright (C) 2026 Amalgam Solucoes em TI Ltda.
// SPDX-License-Identifier: Apache-2.0
package com.totalcross.tooling.protocol;

import static org.junit.jupiter.api.Assertions.*;
import java.io.*;
import org.junit.jupiter.api.Test;

class FrameWriterTest {
  @Test void preservesV1AcrossResizeAndBoundsLargeFrames() throws Exception {
    var writer = new ProtocolCodec.FrameWriter();
    for (int[] size : new int[][] {{320,240}, {360,592}, {720,1280}, {800,1280},
        {1080,1920}, {1920,1080}, {720,1184}, {1440,2368}, {320,240}}) {
      int w = size[0], h = size[1];
      int[] pixels = new int[(w + 1) * h];
      pixels[pixels.length - 2] = 0x7fabcdef;
      FrameData frame = FrameData.takeOwnership(w, h, w + 1, 2, pixels);
      ByteArrayOutputStream wire = new ByteArrayOutputStream();
      var out = new DataOutputStream(wire);
      if (frame.size() > ProtocolCodec.MAX_PAYLOAD) {
        assertThrows(ProtocolException.class, () -> writer.write(out, 77, "session", frame, false));
      }
      writer.write(out, 77, "session", frame, true);
      byte[] bytes = wire.toByteArray();
      if (frame.size() <= ProtocolCodec.MAX_PAYLOAD) {
        wire.reset();
        ProtocolCodec.write(out, new ProtocolMessage(MessageType.FRAME, 77, "session", frame.encode()));
        assertArrayEquals(wire.toByteArray(), bytes);
      }
      ProtocolMessage result = ProtocolCodec.read(new DataInputStream(new ByteArrayInputStream(bytes)), true);
      assertEquals(77, result.requestId());
      int[] compact = new int[w * h];
      FrameData.decode(result.payload()).copyRowsTo(compact);
      assertEquals(0x7fabcdef, compact[compact.length - 1]);
    }
  }

  @Test void rejectsOverflowAndInvalidDensityBeforeAllocation() {
    assertThrows(IllegalArgumentException.class, () -> new FrameData(1, 65536, 65536, 1, new int[0]));
    assertThrows(IllegalArgumentException.class, () -> new FrameData(1, 1, 1, Double.NaN, new int[1]));
    assertThrows(IllegalArgumentException.class, () -> FrameData.decode(new byte[24]));
  }
}
