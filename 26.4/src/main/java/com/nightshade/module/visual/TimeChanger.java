package com.nightshade.module.visual;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;

public final class TimeChanger extends Module {
   private static volatile TimeChanger active;
   private final NumberSetting time = this.add(
      new NumberSetting("Time", "Displayed time of day (0 = sunrise, 6000 = noon, 18000 = midnight)", 6000.0, 0.0, 23999.0, 250.0, " ticks")
   );

   public TimeChanger() {
      super("Time Changer", "Changes the displayed time of day client-side", ModuleCategory.VISUAL);
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }

   public static long timeOverride() {
      TimeChanger module = active;
      if (module == null) {
         return -1L;
      } else {
         EffectProbe.hit("Time Changer");
         return module.time.intValue();
      }
   }
}
