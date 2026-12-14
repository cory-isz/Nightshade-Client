package com.nightshade.module.utility;

import com.nightshade.module.BindMode;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.util.EffectProbe;
import net.minecraft.client.CameraType;

public final class Snaplook extends Module {
   private final ModeSetting view = this.add(new ModeSetting("View", "Camera while held", "Front", "Front", "Back"));
   private static volatile Snaplook active;
   private CameraType previous;

   public Snaplook() {
      super("Snaplook", "Hold to see yourself from the front or back, release to return", ModuleCategory.UTILITY);
      this.defaultBindMode(BindMode.HOLD);
   }

   @Override
   protected void onEnable() {
      if (mc.options != null) {
         this.previous = mc.options.getCameraType();
         mc.options.setCameraType(this.view.is("Front") ? CameraType.THIRD_PERSON_FRONT : CameraType.THIRD_PERSON_BACK);
         active = this;
         EffectProbe.hit("Snaplook");
      }
   }

   @Override
   protected void onDisable() {
      active = null;
      CameraType back = this.previous;
      this.previous = null;
      if (back != null && mc.options != null && !Freelook.takePrevious(back)) {
         mc.options.setCameraType(back);
      }
   }

   static boolean takePrevious(CameraType view) {
      Snaplook module = active;
      if (module != null && module.previous != null) {
         module.previous = view;
         return true;
      } else {
         return false;
      }
   }
}
