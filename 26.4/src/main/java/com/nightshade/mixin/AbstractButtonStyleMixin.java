package com.nightshade.mixin;

import com.nightshade.render.WidgetStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({AbstractButton.class})
public abstract class AbstractButtonStyleMixin extends AbstractWidget {
   private AbstractButtonStyleMixin(int x, int y, int w, int h, Component message) {
      super(x, y, w, h, message);
   }

   @Inject(
      method = {"extractDefaultSprite"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void nightshade$styledButton(GuiGraphicsExtractor graphics, CallbackInfo ci) {
      if (WidgetStyle.enabled()) {
         WidgetStyle.button(graphics, this.getX(), this.getY(), this.getWidth(), this.getHeight(), this.active, (this.isHovered() || this.isFocused()), this.alpha);
         ci.cancel();
      }
   }
}
