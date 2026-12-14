package com.nightshade.mixin;

import com.nightshade.gui.LoadingSkin;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Nightshade look for the loading, connecting and disconnected screens (see LoadingSkin). */
@Mixin(value = {Screen.class, net.minecraft.client.gui.screens.LevelLoadingScreen.class, net.minecraft.client.gui.screens.GenericMessageScreen.class})
public abstract class LoadingScreenSkinMixin {
   @Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true, require = 0)
   private void nightshade$skin(GuiGraphicsExtractor ctx, CallbackInfo ci) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      Screen self = (Screen)(Object)this;
      if (LoadingSkin.applies(self)) {
         LoadingSkin.draw(ctx, self, self.width, self.height);
         ci.cancel();
      }
   }
}
