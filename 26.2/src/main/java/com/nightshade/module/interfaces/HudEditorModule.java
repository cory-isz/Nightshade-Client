package com.nightshade.module.interfaces;

import com.nightshade.hud.HudEditorScreen;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;

public final class HudEditorModule extends Module {
   private final BooleanSetting snap = this.add(new BooleanSetting("Snap To Grid", "Snap components to a grid while dragging", true));
   private final NumberSetting gridSize = this.add(new NumberSetting("Grid Size", "Grid spacing", 4.0, 2.0, 16.0, 1.0, "px")).visibleWhen(this.snap::get);
   private final BooleanSetting guides = this.add(new BooleanSetting("Center Guides", "Snap to and show screen centre lines", true));
   private final BooleanSetting smartGuides = this.add(
      new BooleanSetting("Smart Guides", "Snap to the edges and centres of other components while dragging", true)
   );

   public HudEditorModule() {
      super("HUD Editor", "Drag, scale and toggle HUD components", ModuleCategory.INTERFACE);
   }

   @Override
   public boolean isToggleable() {
      return false;
   }

   @Override
   public void onAction() {
      mc.gui.setScreen(new HudEditorScreen(mc.gui.screen()));
   }

   public boolean snap() {
      return this.snap.get();
   }

   public int gridSize() {
      return this.gridSize.intValue();
   }

   public boolean guides() {
      return this.guides.get();
   }

   public boolean smartGuides() {
      return this.smartGuides.get();
   }

   public void toggleSnap() {
      this.snap.set(!this.snap.get());
   }
}
