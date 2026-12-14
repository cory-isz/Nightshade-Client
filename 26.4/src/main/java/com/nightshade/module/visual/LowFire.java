package com.nightshade.module.visual;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;

public final class LowFire extends Module {
   private static volatile LowFire active;
   private final NumberSetting offset = this.add(new NumberSetting("Offset", "How far the fire overlay is lowered", 0.3, 0.05, 0.6, 0.05));

   public LowFire() {
      super("Low Fire", "Lowers the fire overlay so it blocks less of the screen", ModuleCategory.VISUAL);
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }

   public static float offset() {
      LowFire module = active;
      if (module == null) {
         return 0.0F;
      } else {
         EffectProbe.hit("Low Fire");
         return module.offset.floatValue();
      }
   }
}
