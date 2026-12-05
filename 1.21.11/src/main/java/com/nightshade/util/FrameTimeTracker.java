package com.nightshade.util;

import java.util.Arrays;

public final class FrameTimeTracker {
   private static final int SAMPLES = 600;
   private final long[] frames = new long[600];
   private final long[] scratch = new long[600];
   private int head;
   private int size;
   private long lastFrameNanos = -1L;

   public void onFrame() {
      long now = System.nanoTime();
      if (this.lastFrameNanos >= 0L) {
         long duration = now - this.lastFrameNanos;
         if (duration < 1000000000L) {
            this.frames[this.head] = duration;
            this.head = (this.head + 1) % 600;
            this.size = Math.min(600, this.size + 1);
         }
      }

      this.lastFrameNanos = now;
   }

   public void reset() {
      this.head = 0;
      this.size = 0;
      this.lastFrameNanos = -1L;
   }

   public int sampleCount() {
      return this.size;
   }

   public void stats(double[] out) {
      if (this.size == 0) {
         Arrays.fill(out, 0.0);
      } else {
         long total = 0L;

         for (int i = 0; i < this.size; i++) {
            this.scratch[i] = this.frames[i];
            total += this.frames[i];
         }

         Arrays.sort(this.scratch, 0, this.size);
         double avgNanos = (double)total / this.size;
         int lowCount = Math.max(1, this.size / 100);
         long lowTotal = 0L;

         for (int i = this.size - lowCount; i < this.size; i++) {
            lowTotal += this.scratch[i];
         }

         double lowNanos = (double)lowTotal / lowCount;
         out[0] = 1.0E9 / avgNanos;
         out[1] = 1.0E9 / lowNanos;
         out[2] = avgNanos / 1000000.0;
         out[3] = this.scratch[this.size - 1] / 1000000.0;
      }
   }
}
