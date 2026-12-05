package com.nightshade.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.nightshade.render.WidgetStyle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({AbstractSliderButton.class})
public abstract class AbstractSliderStyleMixin extends AbstractWidget {
   private AbstractSliderStyleMixin(int x, int y, int w, int h, Component message) {
      super(x, y, w, h, message);
   }

   @WrapOperation(
      method = {"method_48579"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_332;method_52707(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/class_2960;IIIII)V",
         ordinal = 0
      )}
   )
   private void nightshade$track(
      GuiGraphics graphics, RenderPipeline pipeline, ResourceLocation sprite, int x, int y, int w, int h, int color, Operation<Void> original
   ) {
      if (WidgetStyle.enabled()) {
         WidgetStyle.sliderTrack(graphics, x, y, w, h, this.isHoveredOrFocused(), this.alpha);
      } else {
         original.call(new Object[]{graphics, pipeline, sprite, x, y, w, h, color});
      }
   }

   @WrapOperation(
      method = {"method_48579"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_332;method_52707(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/class_2960;IIIII)V",
         ordinal = 1
      )}
   )
   private void nightshade$handle(
      GuiGraphics graphics, RenderPipeline pipeline, ResourceLocation sprite, int x, int y, int w, int h, int color, Operation<Void> original
   ) {
      if (WidgetStyle.enabled()) {
         WidgetStyle.sliderHandle(graphics, x, y, w, h, this.getX(), this.isHoveredOrFocused(), this.alpha);
      } else {
         original.call(new Object[]{graphics, pipeline, sprite, x, y, w, h, color});
      }
   }
}
