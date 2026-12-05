package com.nightshade.module.hud;

import java.util.Locale;

public final class SaturationHud extends SimpleTextHud {
   public SaturationHud() {
      super("Saturation", "Shows your hidden food saturation (heal fastest while it is above 0)", "Saturation ", 0.0, 0.58);
   }

   @Override
   protected void refresh() {
      if (mc.player != null) {
         float saturation = mc.player.getFoodData().getSaturationLevel();
         this.value = String.format(Locale.ROOT, "%.1f", saturation);
         this.valueColor = saturation <= 0.0F ? -14249 : 0;
      }
   }
}
