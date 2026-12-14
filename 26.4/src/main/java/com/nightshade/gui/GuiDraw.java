package com.nightshade.gui;

import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class GuiDraw {
   public static final int SWITCH_W = 22;
   public static final int SWITCH_H = 11;

   private GuiDraw() {
   }

   public static void toggle(GuiGraphicsExtractor ctx, int x, int y, float progress, boolean hovered) {
      int track = ColorUtil.lerp(Theme.SWITCH_OFF, Theme.accent(), progress);
      if (hovered) {
         track = ColorUtil.lerp(track, -1, 0.08F);
      }

      RenderUtil.roundedRect(ctx, x, y, x + 22, y + 11, 5, track);
      int knobX = x + 2 + Math.round(11.0F * progress);
      RenderUtil.roundedRect(ctx, knobX, y + 2, knobX + 11 - 4, y + 11 - 2, 3, -1);
   }

   public static int pill(GuiGraphicsExtractor ctx, int x, int y, String label, int height, boolean hovered, int textColor, int fill) {
      int w = Fonts.width(label) + 10;
      int color = hovered ? ColorUtil.lerp(fill, -1, 0.1F) : fill;
      RenderUtil.roundedRect(ctx, x, y, x + w, y + height, 3, color);
      RenderUtil.roundedOutline(ctx, x, y, x + w, y + height, 3, hovered ? 1090519039 : 654311423);
      Fonts.draw(ctx, label, x + 5, y + (height - Fonts.height()) / 2 + 1, textColor, false);
      return w;
   }

   public static int pillWidth(String label) {
      return Fonts.width(label) + 10;
   }

   public static void tooltip(GuiGraphicsExtractor ctx, String text, int mouseX, int mouseY, int screenW, int screenH) {
      if (text != null && !text.isEmpty()) {
         int w = Fonts.width(text) + 8;
         int h = Fonts.height() + 6;
         int x = Math.min(mouseX + 8, screenW - w - 2);
         int y = Math.max(2, Math.min(mouseY - h - 2, screenH - h - 2));
         ctx.pose().pushMatrix();
         RenderUtil.roundedRect(ctx, x, y, x + w, y + h, 3, Theme.tint(-233961446));
         RenderUtil.roundedOutline(ctx, x, y, x + w, y + h, 3, 1090519039);
         Fonts.draw(ctx, text, x + 4, y + 4, -1906960, false);
         ctx.pose().popMatrix();
      }
   }
}
