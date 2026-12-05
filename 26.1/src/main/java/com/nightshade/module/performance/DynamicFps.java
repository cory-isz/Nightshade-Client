package com.nightshade.module.performance;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;
import net.minecraft.client.Minecraft;

public final class DynamicFps extends Module {
   private static DynamicFps instance;
   private final NumberSetting unfocused = this.add(
      new NumberSetting("Unfocused FPS", "Frame cap while another window is focused", 15.0, 1.0, 60.0, 1.0, " fps")
   );
   private final NumberSetting minimized = this.add(new NumberSetting("Minimized FPS", "Frame cap while minimised", 1.0, 1.0, 30.0, 1.0, " fps"));
   private final BooleanSetting keepInGame = this.add(new BooleanSetting("Only Out Of Focus", "Never limit while the window has focus", true));

   public DynamicFps() {
      super("Dynamic FPS", "Lowers FPS when the game is in the background", ModuleCategory.PERFORMANCE);
      this.enabledByDefault();
      instance = this;
   }

   public static int limit(int vanillaLimit) {
      DynamicFps fps = instance;
      if (fps != null && fps.isEnabled()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.getWindow() == null) {
            return vanillaLimit;
         } else if (mc.getWindow().isIconified()) {
            EffectProbe.hit("Dynamic FPS");
            return Math.min(vanillaLimit, fps.minimized.get().intValue());
         } else if (!mc.isWindowActive()) {
            EffectProbe.hit("Dynamic FPS");
            return Math.min(vanillaLimit, fps.unfocused.get().intValue());
         } else {
            return vanillaLimit;
         }
      } else {
         return vanillaLimit;
      }
   }
}
