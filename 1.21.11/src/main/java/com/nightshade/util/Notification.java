package com.nightshade.util;

import com.nightshade.render.Animation;

public final class Notification {
   private final String title;
   private final String message;
   private final Notification.Type type;
   private long createdMillis;
   private int count = 1;
   private final Animation offset = new Animation(16.0F, -1.0F);
   private final long durationMillis;
   private final Animation slide = new Animation(14.0F, 0.0F);

   public Notification(String title, String message, Notification.Type type, long durationMillis) {
      this.title = title;
      this.message = message;
      this.type = type;
      this.durationMillis = durationMillis;
      this.createdMillis = System.currentTimeMillis();
      this.slide.setTarget(1.0F);
   }

   public String title() {
      return this.title;
   }

   public String message() {
      return this.message;
   }

   public Notification.Type type() {
      return this.type;
   }

   public Animation slide() {
      return this.slide;
   }

   public Animation offset() {
      return this.offset;
   }

   public int count() {
      return this.count;
   }

   public void repeat() {
      this.count++;
      this.createdMillis = System.currentTimeMillis();
      this.slide.setTarget(1.0F);
   }

   public boolean isExpired(long now) {
      return now - this.createdMillis > this.durationMillis;
   }

   public float lifeFraction(long now) {
      return 1.0F - Math.min(1.0F, (float)(now - this.createdMillis) / (float)this.durationMillis);
   }

   public static enum Type {
      INFO,
      SUCCESS,
      WARNING,
      ERROR;
   }
}
