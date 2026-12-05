package com.nightshade.module.utility;

import com.nightshade.gui.menu.WorldMapScreen;
import com.nightshade.input.Keybind;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.util.EffectProbe;

public final class WorldMap extends Module {
   public WorldMap() {
      super("World Map", "Press to open a full-screen map of the world around you", ModuleCategory.UTILITY);
      this.defaultKeybind(Keybind.key(16));
   }

   @Override
   public boolean isToggleable() {
      return false;
   }

   @Override
   public void onAction() {
      if (mc.level != null && mc.gui.screen() == null) {
         mc.gui.setScreen(new WorldMapScreen());
         EffectProbe.hit("World Map");
      }
   }
}
