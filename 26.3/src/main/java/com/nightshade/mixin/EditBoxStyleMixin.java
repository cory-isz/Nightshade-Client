package com.nightshade.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.nightshade.render.WidgetStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Vanilla text fields (world name, seed, server address...) drawn as Nightshade fields instead of a black box. */
@Mixin(EditBox.class)
public abstract class EditBoxStyleMixin extends AbstractWidget {
   private EditBoxStyleMixin(int x, int y, int w, int h, Component message) {
      super(x, y, w, h, message);
   }

   @WrapOperation(
      method = "extractWidgetRenderState",
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blitSprite(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIII)V",
         ordinal = 0
      ),
      require = 0
   )
   private void nightshade$field(GuiGraphicsExtractor graphics, RenderPipeline pipeline, Identifier sprite, int x, int y, int w, int h, Operation<Void> original) {
      if (WidgetStyle.enabled()) {
         WidgetStyle.sliderTrack(graphics, x, y, w, h, this.isFocused(), this.alpha);
      } else {
         original.call(graphics, pipeline, sprite, x, y, w, h);
      }
   }
}
