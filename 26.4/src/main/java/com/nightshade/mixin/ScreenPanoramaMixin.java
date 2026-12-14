package com.nightshade.mixin;

import com.nightshade.render.MenuBackground;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Screen.class})
public abstract class ScreenPanoramaMixin {
   @Inject(
      method = {"extractPanorama"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nightshade$sky(GuiGraphicsExtractor graphics, CallbackInfo ci) {
      float partialTick = graphics.partialTicks();
      if (MenuBackground.skyActive()) {
         MenuBackground.sky(graphics, graphics.guiWidth(), graphics.guiHeight());
         MenuBackground.lights(graphics, graphics.guiWidth(), graphics.guiHeight());
         ci.cancel();
      }
   }
}
