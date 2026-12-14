package com.nightshade.gui.menu;

import com.nightshade.gui.NsScreen;
import com.nightshade.module.performance.MenuOptimizer;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fx;
import com.nightshade.render.MenuBackground;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

public abstract class NsMenuScreen extends NsScreen {
   protected NsMenuScreen(Component title) {
      super(title);
   }

   public void extractBackground(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      if (this.minecraft != null && this.minecraft.level != null) {
         boolean blur = MenuOptimizer.allowBlur();
         if (blur) {
            this.extractBlurredBackground(ctx);
         }

         Fx.verticalGradient(ctx, 0, 0, this.width, this.height, Theme.tint(blur ? -1878391276 : -1207302636), Theme.tint(blur ? -804649452 : -536213996));
      } else {
         String blur = MenuBackground.mode();
         switch (blur) {
            case "Panorama":
               this.extractPanorama(ctx);
               Fx.verticalGradient(ctx, 0, 0, this.width, this.height, Theme.tint(1208747544), Theme.tint(-1207302892));
               MenuBackground.lights(ctx, this.width, this.height);
               break;
            case "Blurred Panorama":
               this.extractPanorama(ctx);
               if (MenuOptimizer.allowBlur()) {
                  this.extractBlurredBackground(ctx);
               }

               Fx.verticalGradient(ctx, 0, 0, this.width, this.height, Theme.tint(1611400728), Theme.tint(-1073085164));
               MenuBackground.lights(ctx, this.width, this.height);
               break;
            default:
               MenuBackground.parallax(mouseX, mouseY, this.width, this.height);
               MenuBackground.sky(ctx, this.width, this.height);
               MenuBackground.lights(ctx, this.width, this.height);
         }

         Fx.vignette(ctx, this.width, this.height, Theme.tint(-939195888));
      }
   }

   protected void renderPage(GuiGraphicsExtractor ctx, int x1, int x2) {
      int dark = Theme.tint(-938867180);
      ctx.fillGradient(0, 0, this.width, 46, dark, 656916);
      ctx.fillGradient(0, this.height - 42, this.width, this.height, 656916, Theme.tint(-670431724));
      int line = ColorUtil.withAlpha(Theme.accentLight(), 112);
      int mid = (x1 + x2) / 2;
      RenderUtil.horizontalGradient(ctx, x1, 37, mid, 38, 0, line);
      RenderUtil.horizontalGradient(ctx, mid, 37, x2, 38, line, 0);
   }
}
