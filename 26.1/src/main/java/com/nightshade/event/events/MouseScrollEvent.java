package com.nightshade.event.events;

import com.nightshade.event.Cancellable;

public final class MouseScrollEvent extends Cancellable {
   private final double horizontal;
   private final double vertical;

   public MouseScrollEvent(double horizontal, double vertical) {
      this.horizontal = horizontal;
      this.vertical = vertical;
   }

   public double horizontal() {
      return this.horizontal;
   }

   public double vertical() {
      return this.vertical;
   }
}
