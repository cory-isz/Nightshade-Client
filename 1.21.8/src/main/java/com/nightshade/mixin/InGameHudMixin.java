package com.nightshade.mixin;

import com.nightshade.module.performance.EffectReducer;
import com.nightshade.module.visual.CustomCrosshair;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Gui.class})
public abstract class InGameHudMixin {
   @Inject(
      method = {"method_1736"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nightshade$crosshair(GuiGraphics context, DeltaTracker tickCounter, CallbackInfo ci) {
      if (CustomCrosshair.render(context)) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"method_1735"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nightshade$vignette(GuiGraphics context, Entity entity, CallbackInfo ci) {
      if (EffectReducer.hideVignette()) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"method_31977"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nightshade$overlay(GuiGraphics context, ResourceLocation texture, float opacity, CallbackInfo ci) {
      if (EffectReducer.hideOverlay(texture)) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"method_1746"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nightshade$portal(GuiGraphics context, float nauseaStrength, CallbackInfo ci) {
      if (EffectReducer.hidePortal()) {
         ci.cancel();
      }
   }
}
