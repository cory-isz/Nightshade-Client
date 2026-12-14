package com.nightshade.render;

public final class Animation {
   private final float speed;
   private float value;
   private float target;
   private long lastNanos = -1L;

   public Animation(float speed, float initial) {
      this.speed = speed;
      this.value = initial;
      this.target = initial;
   }

   public Animation setTarget(float target) {
      this.target = target;
      return this;
   }

   public float getTarget() {
      return this.target;
   }

   public void snap(float newValue) {
      this.value = newValue;
      this.target = newValue;
      this.lastNanos = -1L;
   }

   public float update() {
      long now = System.nanoTime();
      if (Theme.reduceMotion()) {
         this.value = this.target;
         this.lastNanos = now;
         return this.value;
      } else if (this.lastNanos < 0L) {
         this.lastNanos = now;
         return this.value;
      } else {
         float dt = Math.min(0.25F, (float)(now - this.lastNanos) / 1.0E9F);
         this.lastNanos = now;
         float factor = 1.0F - (float)Math.exp(-this.speed * Theme.animationSpeed() * dt);
         this.value = this.value + (this.target - this.value) * factor;
         if (Math.abs(this.target - this.value) < 0.001F) {
            this.value = this.target;
         }

         return this.value;
      }
   }

   public float get() {
      return this.value;
   }
}
