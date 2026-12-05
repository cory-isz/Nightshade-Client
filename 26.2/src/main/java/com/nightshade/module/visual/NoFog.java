package com.nightshade.module.visual;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;

public final class NoFog extends Module {
   private static NoFog instance;
   private final NumberSetting strength = this.add(new NumberSetting("Reduction", "100% removes the distance fog completely", 100.0, 10.0, 100.0, 5.0, "%"));

   public NoFog() {
      super("No Fog", "Removes the fog at the edge of render distance", ModuleCategory.VISUAL);
      instance = this;
   }

   public static boolean active() {
      return instance != null && instance.isEnabled();
   }

   public static float[] adjust(float start, float end) {
      EffectProbe.hit("No Fog");
      float f = instance.strength.get().floatValue() / 100.0F;
      if (f >= 0.999F) {
         return new float[]{8.5070587E37F, 1.7014117E38F};
      } else {
         float scale = 1.0F + f * 4.0F;
         return new float[]{start * scale, end * scale};
      }
   }
}
