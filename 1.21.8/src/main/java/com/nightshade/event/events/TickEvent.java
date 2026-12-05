package com.nightshade.event.events;

public final class TickEvent {
   private TickEvent() {
   }

   public static final class Post {
      public static final TickEvent.Post INSTANCE = new TickEvent.Post();

      private Post() {
      }
   }

   public static final class Pre {
      public static final TickEvent.Pre INSTANCE = new TickEvent.Pre();

      private Pre() {
      }
   }
}
