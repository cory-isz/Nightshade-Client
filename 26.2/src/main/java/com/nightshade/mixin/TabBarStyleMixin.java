package com.nightshade.mixin;

import com.nightshade.gui.LoadingSkin;
import com.nightshade.render.WidgetStyle;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Draws vanilla tab bars as Nightshade pills instead of the stone tabs (see LoadingSkin.tabs). */
@Mixin(TabNavigationBar.class)
public abstract class TabBarStyleMixin {
   @Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true, require = 0)
   private void nightshade$tabs(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta, CallbackInfo ci) {
      if (WidgetStyle.enabled()) {
         LoadingSkin.tabs(ctx, ((ContainerEventHandler)(Object)this).children());
         ci.cancel();
      }
   }
}
