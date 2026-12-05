package com.nightshade.module.visual;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.util.EffectProbe;

public final class WeatherChanger extends Module {
   private static volatile WeatherChanger active;
   private final ModeSetting weather = this.add(new ModeSetting("Weather", "Displayed weather", "Clear", "Clear", "Rain", "Thunder"));

   public WeatherChanger() {
      super("Weather Changer", "Changes the displayed weather client-side", ModuleCategory.VISUAL);
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }

   public static float rainOverride() {
      WeatherChanger module = active;
      if (module == null) {
         return Float.NaN;
      } else {
         EffectProbe.hit("Weather Changer");
         return module.weather.is("Clear") ? 0.0F : 1.0F;
      }
   }

   public static float thunderOverride() {
      WeatherChanger module = active;
      return module == null ? Float.NaN : (module.weather.is("Thunder") ? 1.0F : 0.0F);
   }
}
