package com.nightshade.module.utility;

import com.nightshade.module.BindMode;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;
import net.minecraft.client.CameraType;
import net.minecraft.util.Mth;

public final class Freelook extends Module {
   private static volatile Freelook active;
   private final NumberSetting sensitivity = this.add(new NumberSetting("Sensitivity", "Camera rotation speed", 1.0, 0.25, 3.0, 0.05, "x"));
   private final BooleanSetting invertPitch = this.add(new BooleanSetting("Invert Pitch", "Invert vertical camera movement", false));
   private float yaw;
   private float pitch;
   private CameraType previous;

   public Freelook() {
      super("Freelook", "Hold to look around without turning (check server rules)", ModuleCategory.UTILITY);
      this.defaultBindMode(BindMode.HOLD);
   }

   @Override
   protected void onEnable() {
      if (mc.player != null) {
         this.yaw = mc.player.getYRot();
         this.pitch = mc.player.getXRot();
      }

      if (mc.options != null) {
         this.previous = mc.options.getCameraType();
         mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
         active = this;
      }
   }

   @Override
   protected void onDisable() {
      active = null;
      CameraType back = this.previous;
      this.previous = null;
      if (back != null && mc.options != null && !Snaplook.takePrevious(back)) {
         mc.options.setCameraType(back);
      }
   }

   static boolean takePrevious(CameraType view) {
      Freelook module = active;
      if (module != null && module.previous != null) {
         module.previous = view;
         return true;
      } else {
         return false;
      }
   }

   public static boolean consumeMouse(double dx, double dy) {
      Freelook module = active;
      if (module == null) {
         return false;
      } else {
         EffectProbe.hit("Freelook");
         float s = module.sensitivity.floatValue();
         module.yaw += (float)dx * 0.15F * s;
         module.pitch = Math.clamp(module.pitch + (float)dy * 0.15F * s * (module.invertPitch.get() ? -1.0F : 1.0F), -90.0F, 90.0F);
         return true;
      }
   }

   public static boolean isActive() {
      return active != null;
   }

   public static float yaw() {
      return active == null ? 0.0F : active.yaw;
   }

   public static float pitch() {
      return active == null ? 0.0F : active.pitch;
   }
}
