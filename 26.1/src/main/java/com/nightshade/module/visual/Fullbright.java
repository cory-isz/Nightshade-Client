package com.nightshade.module.visual;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;

public final class Fullbright extends Module {
   private static volatile Fullbright active;
   private final NumberSetting gamma = this.add(new NumberSetting("Brightness", "Gamma value applied while enabled", 10.0, 1.0, 16.0, 0.5));

   public Fullbright() {
      super("Fullbright", "Makes dark areas fully visible", ModuleCategory.VISUAL);
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }

   public static double gammaOverride() {
      Fullbright module = active;
      if (module == null) {
         return Double.NaN;
      } else {
         EffectProbe.hit("Fullbright");
         return module.gamma.get();
      }
   }
}
