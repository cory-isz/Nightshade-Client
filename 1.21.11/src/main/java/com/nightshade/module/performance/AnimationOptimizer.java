package com.nightshade.module.performance;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;

public final class AnimationOptimizer extends Module {
   private static volatile AnimationOptimizer active;
   private final ModeSetting mode = this.add(new ModeSetting("Mode", "Reduced: update animations less often. Off: freeze them", "Reduced", "Reduced", "Off"));
   private final NumberSetting every = this.add(
         new NumberSetting("Update Every", "Ticks between animation updates in Reduced mode", 3.0, 2.0, 10.0, 1.0, " ticks")
      )
      .visibleWhen(() -> this.mode.is("Reduced"));
   private int counter;

   public AnimationOptimizer() {
      super("Animation Optimizer", "Updates animated textures (water, lava, fire) less often for more FPS", ModuleCategory.PERFORMANCE);
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }

   public static boolean skip() {
      AnimationOptimizer m = active;
      if (m == null) {
         return false;
      } else {
         boolean skip = m.mode.is("Off") || m.counter++ % Math.max(2, m.every.intValue()) != 0;
         if (skip) {
            EffectProbe.hit("Animation Optimizer");
         }

         return skip;
      }
   }
}
