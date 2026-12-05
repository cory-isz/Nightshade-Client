package com.nightshade.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.nightshade.render.WidgetStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({AbstractSliderButton.class})
public abstract class AbstractSliderStyleMixin extends AbstractWidget {
   private AbstractSliderStyleMixin(int x, int y, int w, int h, Component message) {
      super(x, y, w, h, message);
   }

   @WrapOperation(
      method = {"extractWidgetRenderState"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V",
         ordinal = 0
      )}
   )
   private void nightshade$track(
      GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, int color, Operation<Void> original
   ) {
      if (WidgetStyle.enabled()) {
         WidgetStyle.sliderTrack(graphics, x, y, w, h, this.isHoveredOrFocused(), this.alpha);
      } else {
         original.call(new Object[]{graphics, pipeline, sprite, x, y, w, h, color});
      }
   }

   @WrapOperation(
      method = {"extractWidgetRenderState"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIIII)V",
         ordinal = 1
      )}
   )
   private void nightshade$handle(
      GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, int color, Operation<Void> original
   ) {
      if (WidgetStyle.enabled()) {
         WidgetStyle.sliderHandle(graphics, x, y, w, h, this.getX(), this.isHoveredOrFocused(), this.alpha);
      } else {
         original.call(new Object[]{graphics, pipeline, sprite, x, y, w, h, color});
      }
   }
}
