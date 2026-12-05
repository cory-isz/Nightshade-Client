package com.nightshade.module.utility;

import com.nightshade.gui.menu.FriendsScreen;
import com.nightshade.input.Keybind;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.util.EffectProbe;

public final class FriendsPanel extends Module {
   public FriendsPanel() {
      super("Friends", "Press to see who's on your server, add friends, and message or party-invite them in one click", ModuleCategory.UTILITY);
      this.defaultKeybind(Keybind.key(79));
   }

   @Override
   public boolean isToggleable() {
      return false;
   }

   @Override
   public void onAction() {
      if (mc.level != null && mc.gui.screen() == null) {
         mc.gui.setScreen(new FriendsScreen(null));
         EffectProbe.hit("Friends");
      }
   }
}
