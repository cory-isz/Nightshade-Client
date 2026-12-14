package com.nightshade.input;

import java.util.Arrays;

public final class MouseState {
   private static final boolean[] DOWN = new boolean[16];

   private MouseState() {
   }

   public static void update(int button, int action) {
      if (button >= 0 && button < DOWN.length) {
         if (action == 1) {
            DOWN[button] = true;
         } else if (action == 0) {
            DOWN[button] = false;
         }
      }
   }

   public static boolean isDown(int button) {
      return button >= 0 && button < DOWN.length && DOWN[button];
   }

   public static void releaseAll() {
      Arrays.fill(DOWN, false);
   }
}
