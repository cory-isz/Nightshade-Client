package com.nightshade.module.hud;

import java.util.Locale;
import net.minecraft.util.Mth;

public final class RotationHud extends SimpleTextHud {
   public RotationHud() {
      super("Rotation", "Shows your yaw and pitch", "Yaw ", 0.0, 0.54);
   }

   @Override
   protected void refresh() {
      if (mc.player != null) {
         float yaw = Mth.wrapDegrees(mc.player.getYRot());
         this.value = String.format(Locale.ROOT, "%.1f  Pitch %.1f", yaw, mc.player.getXRot());
      }
   }
}
