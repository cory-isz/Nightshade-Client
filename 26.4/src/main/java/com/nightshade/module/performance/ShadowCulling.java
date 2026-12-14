package com.nightshade.module.performance;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;

public final class ShadowCulling extends Module {
   private static volatile ShadowCulling active;
   private final NumberSetting distance = this.add(
      new NumberSetting("Distance", "Entities further away than this get no shadow", 16.0, 4.0, 64.0, 2.0, " blocks")
   );
   private final BooleanSetting all = this.add(new BooleanSetting("Hide All Shadows", "No entity shadows at all (most FPS)", false));

   public ShadowCulling() {
      super("Shadow Culling", "Skips entity shadows beyond a distance for more FPS", ModuleCategory.PERFORMANCE);
      this.enabledByDefault();
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }

   public static boolean cull(double distanceToCameraSq) {
      ShadowCulling m = active;
      if (m == null) {
         return false;
      } else {
         double d = m.distance.get();
         if (!m.all.get() && !(distanceToCameraSq > d * d)) {
            return false;
         } else {
            EffectProbe.hit("Shadow Culling");
            return true;
         }
      }
   }
}
