package com.nightshade.mixin;

import com.nightshade.gui.LoadingSkin;
import com.nightshade.render.WidgetStyle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.level.progress.StoringChunkProgressListener;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The world loading screen drawn by LoadingSkin: a percentage and a themed bar instead of the chunk map. */
@Mixin(LevelLoadingScreen.class)
public abstract class LevelLoadingSkinMixin {
   @Shadow
   @Final
   private StoringChunkProgressListener field_17406;

   @Inject(method = "method_25394", at = @At("HEAD"), cancellable = true, require = 0)
   private void nightshade$loading(GuiGraphics ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
      if (WidgetStyle.enabled()) {
         Screen self = (Screen)(Object)this;
         LoadingSkin.levelLoading(ctx, self, self.width, self.height, this.field_17406.getProgress() / 100.0F);
         ci.cancel();
      }
   }
}
