package com.nightshade.util;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class NotificationManager {
   private static final int MAX_VISIBLE = 8;
   private final List<Notification> active = new ArrayList<>();

   public synchronized void push(String title, String message, Notification.Type type) {
      Log.info("[{}] {}", title, message);

      for (Notification n : this.active) {
         if (n.title().equals(title) && n.message().equals(message) && n.type() == type) {
            n.repeat();
            return;
         }
      }

      this.active.add(new Notification(title, message, type, type == Notification.Type.ERROR ? 6000L : 3000L));

      while (this.active.size() > 8) {
         this.active.remove(0);
      }
   }

   public void info(String title, String message) {
      this.push(title, message, Notification.Type.INFO);
   }

   public void success(String title, String message) {
      this.push(title, message, Notification.Type.SUCCESS);
   }

   public void warn(String title, String message) {
      this.push(title, message, Notification.Type.WARNING);
   }

   public void error(String title, String message) {
      this.push(title, message, Notification.Type.ERROR);
   }

   public synchronized List<Notification> snapshot() {
      long now = System.currentTimeMillis();
      Iterator<Notification> iterator = this.active.iterator();

      while (iterator.hasNext()) {
         Notification notification = iterator.next();
         if (notification.isExpired(now)) {
            notification.slide().setTarget(0.0F);
            if (notification.slide().get() <= 0.01F) {
               iterator.remove();
            }
         }
      }

      return new ArrayList<>(this.active);
   }

   public synchronized void clear() {
      this.active.clear();
   }
}
