package com.nightshade.gui.menu;

import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.PixelIcons;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;

final class MenuTiles {
   private final Map<String, Animation> hover = new HashMap<>();
   private final List<MenuTiles.Hit> hits = new ArrayList<>();
   private String tooltip;

   void beginFrame() {
      this.hits.clear();
      this.tooltip = null;
   }

   String tooltip() {
      return this.tooltip;
   }

   void draw(GuiGraphicsExtractor ctx, MenuTiles.Tile tile, int x, int y, int w, int h, int mouseX, int mouseY, float appear, boolean big) {
      boolean hovered = tile.enabled() && RenderUtil.isHovered(mouseX, mouseY, x, y, x + w, y + h);
      float p = this.hover.computeIfAbsent(tile.id(), k -> new Animation(16.0F, 0.0F)).setTarget(hovered ? 1.0F : 0.0F).update();
      float a = tile.enabled() ? appear : appear * 0.5F;
      int lift = Math.round((1.0F - appear) * 10.0F) - Math.round(p * 2.0F);
      int y1 = y + lift;
      int accent = tile.danger() ? -38008 : Theme.accent();
      Fx.shadow(ctx, x, y1 + 2, x + w, y1 + h + 2, 6, ColorUtil.fade(-1879048192, a));
      if (p > 0.01F) {
         Fx.glowRect(ctx, x - 20, y1 - 14, x + w + 20, y1 + h + 14, ColorUtil.fade(ColorUtil.withAlpha(accent, Math.round(64.0F * p)), a));
      }

      RenderUtil.roundedRect(
         ctx, x, y1, x + w, y1 + h, 6, ColorUtil.fade(ColorUtil.lerp(ColorUtil.withAlpha(Theme.PANEL, 184), ColorUtil.withAlpha(Theme.SELECTED, 224), p), a)
      );
      ctx.fill(x + 6, y1 + 1, x + w - 6, y1 + 2, ColorUtil.fade(ColorUtil.withAlpha(16777215, 20 + Math.round(32.0F * p)), a));
      RenderUtil.roundedOutline(ctx, x, y1, x + w, y1 + h, 6, ColorUtil.fade(ColorUtil.lerp(788529151, ColorUtil.withAlpha(accent, 208), p), a));
      int iconColor = ColorUtil.fade(ColorUtil.lerp(-2699026, -1, p), a);
      int iconAccent = ColorUtil.fade(tile.danger() ? -25168 : Theme.accentLight(), a);
      int textColor = ColorUtil.fade(ColorUtil.lerp(tile.danger() ? -1597008 : Theme.TEXT_MUTED, -1906960, p), a);
      if (big) {
         int chip = Math.min(26, h - 10);
         int cx = x + 10;
         int cy = y1 + (h - chip) / 2;
         RenderUtil.roundedRect(ctx, cx, cy, cx + chip, cy + chip, 5, ColorUtil.fade(ColorUtil.withAlpha(accent, 72 + Math.round(64.0F * p)), a));
         int scale = chip >= 22 ? 2 : 1;
         PixelIcons.menu(ctx, tile.icon(), cx + (chip - 9 * scale) / 2, cy + (chip - 9 * scale) / 2, scale, iconColor, iconAccent);
         int tx = cx + chip + 10 + Math.round(p * 2.0F);
         boolean sub = tile.sub() != null && h >= 34;
         int ty = sub ? y1 + h / 2 - Fonts.height() : y1 + (h - Fonts.height()) / 2 + 1;
         Fonts.draw(ctx, Fonts.trim(tile.label(), x + w - tx - 8), tx, ty, ColorUtil.fade(-1906960, a), false);
         if (sub) {
            Fonts.draw(ctx, Fonts.trim(tile.sub(), x + w - tx - 8), tx, ty + Fonts.height() + 3, ColorUtil.fade(Theme.TEXT_DIM, a), false);
         }
      } else {
         int scale = h >= 40 ? 2 : 1;
         int iconSize = 9 * scale;
         int gap = scale == 2 ? 4 : 3;
         int iy = y1 + (h - iconSize - gap - Fonts.height()) / 2 + 1;
         PixelIcons.menu(ctx, tile.icon(), x + (w - iconSize) / 2, iy, scale, iconColor, iconAccent);
         Fonts.drawCentered(ctx, Fonts.trim(tile.label(), w - 6), x + w / 2, iy + iconSize + gap, textColor, false);
      }

      if (tile.enabled()) {
         this.hits.add(new MenuTiles.Hit(x, y, x + w, y + h, tile));
      }

      if (!big && hovered && tile.sub() != null) {
         this.tooltip = tile.sub();
      }
   }

   boolean click(double mouseX, double mouseY) {
      for (MenuTiles.Hit hit : List.copyOf(this.hits)) {
         if (RenderUtil.isHovered(mouseX, mouseY, hit.x1(), hit.y1(), hit.x2(), hit.y2())) {
            hit.tile().action().run();
            return true;
         }
      }

      return false;
   }

   private record Hit(int x1, int y1, int x2, int y2, MenuTiles.Tile tile) {
   }

   record Tile(String id, String label, String sub, String[] icon, Runnable action, boolean enabled, boolean danger) {
   }
}
