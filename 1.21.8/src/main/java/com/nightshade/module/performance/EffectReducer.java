package com.nightshade.module.performance;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.util.EffectProbe;
import net.minecraft.resources.ResourceLocation;

public final class EffectReducer extends Module {
   private static final ResourceLocation PUMPKIN_BLUR = ResourceLocation.withDefaultNamespace("textures/misc/pumpkinblur.png");
   private static final ResourceLocation POWDER_SNOW = ResourceLocation.withDefaultNamespace("textures/misc/powder_snow_outline.png");
   private static volatile EffectReducer active;
   private final BooleanSetting vignette = this.add(new BooleanSetting("Hide Vignette", "Remove the darkened screen edges", true));
   private final BooleanSetting pumpkin = this.add(new BooleanSetting("Hide Pumpkin Overlay", "Remove the carved pumpkin overlay", false));
   private final BooleanSetting powderSnow = this.add(new BooleanSetting("Hide Powder Snow Overlay", "Remove the frozen overlay", false));
   private final BooleanSetting portal = this.add(new BooleanSetting("Hide Portal Overlay", "Remove the nether portal swirl", true));

   public EffectReducer() {
      super("Effect Reducer", "Disables selected full-screen visual effects", ModuleCategory.PERFORMANCE);
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }

   public static boolean hideVignette() {
      EffectReducer module = active;
      boolean hide = module != null && module.vignette.get();
      if (hide) {
         EffectProbe.hit("Effect Reducer");
      }

      return hide;
   }

   public static boolean hidePortal() {
      EffectReducer module = active;
      boolean hide = module != null && module.portal.get();
      if (hide) {
         EffectProbe.hit("Effect Reducer");
      }

      return hide;
   }

   public static boolean hideOverlay(ResourceLocation texture) {
      EffectReducer module = active;
      if (module == null) {
         return false;
      } else {
         boolean hide = module.pumpkin.get() && (PUMPKIN_BLUR.equals(texture) || texture.getPath().endsWith("/pumpkinblur.png"))
            || module.powderSnow.get() && POWDER_SNOW.equals(texture);
         if (hide) {
            EffectProbe.hit("Effect Reducer");
         }

         return hide;
      }
   }
}
