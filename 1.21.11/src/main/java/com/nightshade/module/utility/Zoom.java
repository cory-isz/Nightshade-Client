package com.nightshade.module.utility;

import com.nightshade.event.events.MouseScrollEvent;
import com.nightshade.input.Keybind;
import com.nightshade.module.BindMode;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.render.Animation;
import com.nightshade.util.EffectProbe;

public final class Zoom extends Module {
   private static Zoom instance;
   private final NumberSetting factor = this.add(new NumberSetting("Zoom Factor", "Default magnification", 4.0, 1.5, 10.0, 0.5, "x"));
   private final BooleanSetting smooth = this.add(new BooleanSetting("Smooth", "Animate zooming in and out", true));
   private final BooleanSetting scroll = this.add(new BooleanSetting("Scroll Adjust", "Use the mouse wheel to change zoom while zoomed", true));
   private final BooleanSetting cinematic = this.add(new BooleanSetting("Cinematic Camera", "Smooth camera movement while zoomed", false));
   private final Animation fovMultiplier = new Animation(16.0F, 1.0F);
   private double currentFactor;
   private boolean restoreSmoothCamera;

   public Zoom() {
      super("Zoom", "Hold the key to zoom in", ModuleCategory.UTILITY);
      instance = this;
      this.defaultKeybind(Keybind.key(90));
      this.defaultBindMode(BindMode.HOLD);
      this.incompatibleWithMod("ok_zoomer");
      this.incompatibleWithMod("zoomify");
      this.listen(MouseScrollEvent.class, event -> {
         if (this.scroll.get() && event.vertical() != 0.0) {
            this.currentFactor = Math.max(1.5, Math.min(50.0, this.currentFactor * (event.vertical() > 0.0 ? 1.25 : 0.8)));
            event.cancel();
         }
      });
   }

   @Override
   protected void onEnable() {
      this.currentFactor = this.factor.get();
      if (this.cinematic.get() && !mc.options.smoothCamera) {
         mc.options.smoothCamera = true;
         this.restoreSmoothCamera = true;
      }
   }

   @Override
   protected void onDisable() {
      if (this.restoreSmoothCamera) {
         mc.options.smoothCamera = false;
         this.restoreSmoothCamera = false;
      }
   }

   public static double fovMultiplier() {
      Zoom zoom = instance;
      if (zoom == null) {
         return 1.0;
      } else {
         float target = zoom.isEnabled() ? (float)(1.0 / zoom.currentFactor) : 1.0F;
         if (zoom.isEnabled()) {
            EffectProbe.hit("Zoom");
         }

         zoom.fovMultiplier.setTarget(target);
         if (!zoom.smooth.get()) {
            zoom.fovMultiplier.snap(target);
            return target;
         } else {
            return zoom.fovMultiplier.update();
         }
      }
   }
}
