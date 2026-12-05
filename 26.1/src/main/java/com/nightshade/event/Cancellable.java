package com.nightshade.event;

public abstract class Cancellable {
   private boolean cancelled;

   public boolean isCancelled() {
      return this.cancelled;
   }

   public void cancel() {
      this.cancelled = true;
   }

   protected void resetCancelled() {
      this.cancelled = false;
   }
}
