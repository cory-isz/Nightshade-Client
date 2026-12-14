package com.nightshade.render;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class WidgetStyle {
   private static volatile boolean enabled = true;

   private WidgetStyle() {
   }

   public static boolean enabled() {
      return enabled;
   }

   public static void setEnabled(boolean value) {
      enabled = value;
   }

   public static void button(GuiGraphicsExtractor ctx, int x, int y, int w, int h, boolean active, boolean hovered, float alpha) {
      int r = Math.min(5, h / 3);
      float a = Math.max(0.0F, Math.min(1.0F, alpha));
      int fill;
      int border;
      if (!active) {
         fill = ColorUtil.withAlpha(Theme.BACKGROUND, 112);
         border = 419430399;
      } else if (hovered) {
         fill = ColorUtil.withAlpha(ColorUtil.lerp(Theme.SELECTED, Theme.accent(), 0.25F), 232);
         border = ColorUtil.withAlpha(Theme.accentLight(), 224);
      } else {
         fill = ColorUtil.withAlpha(Theme.PANEL, 216);
         border = 956301311;
      }

      if (active && hovered) {
         Fx.glowRect(ctx, x - 10, y - 6, x + w + 10, y + h + 6, ColorUtil.fade(ColorUtil.withAlpha(Theme.accent(), 64), a));
      }

      RenderUtil.roundedRect(ctx, x, y, x + w, y + h, r, ColorUtil.fade(fill, a));
      if (w > 8) {
         ctx.fill(x + r, y + 1, x + w - r, y + 2, ColorUtil.fade(active ? 486539263 : 184549375, a));
      }

      RenderUtil.roundedOutline(ctx, x, y, x + w, y + h, r, ColorUtil.fade(border, a));
   }

   public static void sliderTrack(GuiGraphicsExtractor ctx, int x, int y, int w, int h, boolean hovered, float alpha) {
      int r = Math.min(5, h / 3);
      float a = Math.max(0.0F, Math.min(1.0F, alpha));
      RenderUtil.roundedRect(ctx, x, y, x + w, y + h, r, ColorUtil.fade(ColorUtil.withAlpha(Theme.BACKGROUND, 208), a));
      RenderUtil.roundedOutline(ctx, x, y, x + w, y + h, r, ColorUtil.fade(hovered ? ColorUtil.withAlpha(Theme.accentLight(), 176) : 822083583, a));
   }

   public static void sliderHandle(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int trackX, boolean hovered, float alpha) {
      float a = Math.max(0.0F, Math.min(1.0F, alpha));
      int cx = x + w / 2;
      if (cx > trackX + 3) {
         RenderUtil.roundedRect(ctx, trackX + 2, y + 2, cx, y + h - 2, Math.min(4, h / 3), ColorUtil.fade(ColorUtil.withAlpha(Theme.accent(), 72), a));
      }

      int kw = 3;
      RenderUtil.roundedRect(
         ctx,
         cx - kw / 2 - 1,
         y + 3,
         cx + kw / 2 + 2,
         y + h - 3,
         2,
         ColorUtil.fade(ColorUtil.withAlpha(hovered ? Theme.accentLight() : Theme.accent(), 240), a)
      );
   }
}
