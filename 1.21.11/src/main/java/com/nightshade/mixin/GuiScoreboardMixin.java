package com.nightshade.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.nightshade.module.visual.ScoreboardTweaks;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.numbers.NumberFormat;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Gui.class})
public abstract class GuiScoreboardMixin {
   @Inject(
      method = {"method_55803"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nightshade$hideSidebar(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
      if (ScoreboardTweaks.hideSidebar()) {
         ci.cancel();
      }
   }

   @Inject(
      method = {"method_1757"},
      at = {@At("HEAD")}
   )
   private void nightshade$scalePush(GuiGraphics graphics, Objective objective, CallbackInfo ci) {
      float scale = ScoreboardTweaks.scale();
      float lower = ScoreboardTweaks.lower();
      graphics.pose().pushMatrix();
      if (scale != 1.0F || lower != 0.0F) {
         float ax = graphics.guiWidth();
         float ay = graphics.guiHeight() / 2.0F;
         graphics.pose().translate(ax, ay + lower * graphics.guiHeight());
         graphics.pose().scale(scale, scale);
         graphics.pose().translate(-ax, -ay);
      }
   }

   @Inject(
      method = {"method_1757"},
      at = {@At("RETURN")}
   )
   private void nightshade$scalePop(GuiGraphics graphics, Objective objective, CallbackInfo ci) {
      graphics.pose().popMatrix();
   }

   @ModifyExpressionValue(
      method = {"method_1757"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_315;method_19345(F)I"
      )}
   )
   private int nightshade$background(int original) {
      return ScoreboardTweaks.background(original);
   }

   @WrapOperation(
      method = {"method_55439"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_9011;method_55386(Lnet/minecraft/class_9022;)Lnet/minecraft/class_5250;"
      )}
   )
   private MutableComponent nightshade$numbers(PlayerScoreEntry entry, NumberFormat format, Operation<MutableComponent> original) {
      return ScoreboardTweaks.hideNumbers() ? Component.empty() : (MutableComponent)original.call(new Object[]{entry, format});
   }
}
