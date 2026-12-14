package com.nightshade.module.interfaces;

import com.nightshade.gui.menu.ProfilesScreen;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;

public final class ProfilesModule extends Module {
   private static volatile ProfilesModule instance;
   private final BooleanSetting remember = this.add(
      new BooleanSetting("Remember Server Changes", "Changes you make while on a server with a linked profile are saved into that profile when you leave", true)
   );

   public ProfilesModule() {
      super("Profiles", "Save, load and link setups to servers", ModuleCategory.INTERFACE);
      instance = this;
   }

   public static boolean rememberServerChanges() {
      ProfilesModule m = instance;
      return m == null || m.remember.get();
   }

   @Override
   public boolean isToggleable() {
      return false;
   }

   @Override
   public void onAction() {
      mc.gui.setScreen(new ProfilesScreen(mc.gui.screen()));
   }
}
