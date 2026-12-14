package com.nightshade.input;

public final class CpsTracker {
   private static final long WINDOW_NANOS = 1000000000L;
   private static final int CAPACITY = 128;
   private final long[] left = new long[128];
   private final long[] right = new long[128];
   private int leftHead;
   private int leftSize;
   private int rightHead;
   private int rightSize;

   public synchronized void recordLeft() {
      this.left[this.leftHead] = System.nanoTime();
      this.leftHead = (this.leftHead + 1) % 128;
      this.leftSize = Math.min(128, this.leftSize + 1);
   }

   public synchronized void recordRight() {
      this.right[this.rightHead] = System.nanoTime();
      this.rightHead = (this.rightHead + 1) % 128;
      this.rightSize = Math.min(128, this.rightSize + 1);
   }

   public synchronized int leftCps() {
      return count(this.left, this.leftHead, this.leftSize);
   }

   public synchronized int rightCps() {
      return count(this.right, this.rightHead, this.rightSize);
   }

   private static int count(long[] buffer, int head, int size) {
      long cutoff = System.nanoTime() - 1000000000L;
      int count = 0;

      for (int i = 1; i <= size; i++) {
         long timestamp = buffer[Math.floorMod(head - i, 128)];
         if (timestamp < cutoff) {
            break;
         }

         count++;
      }

      return count;
   }

   public synchronized void reset() {
      this.leftHead = this.leftSize = this.rightHead = this.rightSize = 0;
   }
}
