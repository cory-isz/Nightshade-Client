package com.nightshade.module.hud;

import java.util.Locale;

public final class StopwatchHud extends SimpleTextHud {
   private static long startedAt;
   private static long elapsed;
   private static boolean running;

   public StopwatchHud() {
      super("Stopwatch", "A stopwatch - start/stop/reset it with the Stopwatch Key", "Time ", 0.0, 0.62);
   }

   @Override
   public boolean shouldRender() {
      return true;
   }

   public static void press() {
      if (running) {
         elapsed = elapsed + (System.currentTimeMillis() - startedAt);
         running = false;
      } else if (elapsed > 0L) {
         elapsed = 0L;
      } else {
         startedAt = System.currentTimeMillis();
         running = true;
      }
   }

   public static long millis() {
      return elapsed + (running ? System.currentTimeMillis() - startedAt : 0L);
   }

   @Override
   protected void refresh() {
      long ms = millis();
      this.value = String.format(Locale.ROOT, "%d:%02d.%d", ms / 60000L, ms / 1000L % 60L, ms / 100L % 10L) + (running ? "" : (ms > 0L ? "  (stopped)" : ""));
   }
}
