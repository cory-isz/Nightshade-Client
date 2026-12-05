package com.nightshade.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.nightshade.render.WidgetStyle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin({AbstractButton.class})
public abstract class AbstractButtonStyleMixin extends AbstractWidget {
   private AbstractButtonStyleMixin(int x, int y, int w, int h, Component message) {
      super(x, y, w, h, message);
   }

   @Redirect(
      method = {"method_48579"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_332;method_52707(Lcom/mojang/blaze3d/pipeline/RenderPipeline;Lnet/minecraft/class_2960;IIIII)V"
      )
   )
   private void nightshade$styledButton(GuiGraphics graphics, RenderPipeline pipeline, ResourceLocation sprite, int x, int y, int w, int h, int color) {
      if (WidgetStyle.enabled()) {
         WidgetStyle.button(graphics, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.active, this.isHoveredOrFocused(), this.alpha);
      } else {
         graphics.blitSprite(pipeline, sprite, x, y, w, h, color);
      }
   }
}
