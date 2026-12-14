package com.nightshade.module.performance;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;

public final class MenuFpsCap extends Module {
   private static volatile MenuFpsCap instance;
   private final NumberSetting cap = this.add(new NumberSetting("Menu FPS", "Frame cap while a menu is open", 60.0, 20.0, 144.0, 5.0, " fps"));
   private final BooleanSetting inGameScreens = this.add(new BooleanSetting("In-Game Menus Too", "Also cap inventories and other screens opened in game", true));

   public MenuFpsCap() {
      super("Menu FPS Cap", "Caps FPS in menus so the GPU stays cool and quiet", ModuleCategory.PERFORMANCE);
      this.enabledByDefault();
   }

   @Override
   protected void onEnable() {
      instance = this;
   }

   @Override
   protected void onDisable() {
      instance = null;
   }

   public static int limit(int current) {
      MenuFpsCap m = instance;
      Minecraft mc = Minecraft.getInstance();
      if (m != null && mc.gui.screen() != null && (mc.level == null || m.inGameScreens.get())) {
         if (mc.gui.screen() instanceof ChatScreen) {
            return current;
         }

         EffectProbe.hit("Menu FPS Cap");
         int cap = m.cap.intValue();
         // vanilla pins out-of-world menus to 60, so caps above 60 used to do nothing there
         return mc.level == null && current == 60 ? Math.min(cap, (Integer)mc.options.framerateLimit().get()) : Math.min(current, cap);
      } else {
         return current;
      }
   }
}
