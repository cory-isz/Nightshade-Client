package com.nightshade.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.nightshade.render.WidgetStyle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla text fields (world name, seed, server address...) drawn as Nightshade fields instead of a black box. */
@Mixin(EditBox.class)
public abstract class EditBoxStyleMixin extends AbstractWidget {
   private EditBoxStyleMixin(int x, int y, int w, int h, Component message) {
      super(x, y, w, h, message);
   }

   @WrapOperation(
      method = "method_48579",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_332;method_52706(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/class_2960;IIII)V",
         ordinal = 0
      ),
      require = 0
   )
   private void nightshade$field(GuiGraphics graphics, RenderPipeline pipeline, ResourceLocation sprite, int x, int y, int w, int h, Operation<Void> original) {
      if (WidgetStyle.enabled()) {
         WidgetStyle.sliderTrack(graphics, x, y, w, h, this.isFocused(), this.alpha);
      } else {
         original.call(graphics, pipeline, sprite, x, y, w, h);
      }
   }
}
