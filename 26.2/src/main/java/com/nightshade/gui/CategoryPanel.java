package com.nightshade.gui;

import com.nightshade.NightshadeClient;
import com.nightshade.manager.ModuleManager;
import com.nightshade.module.ModuleCategory;
import com.nightshade.render.Animation;
import com.nightshade.render.BrandLogo;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.PixelIcons;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.jetbrains.annotations.Nullable;

public final class CategoryPanel {
   public static final int WIDTH = 112;
   public static final int COMPACT_WIDTH = 34;
   private int width = 112;
   private static final int TAB_H = 22;
   private int rowH = 22;
   private static final int TOP = 38;
   private final ModuleManager modules;
   private final Map<ModuleCategory, Animation> hover = new EnumMap<>(ModuleCategory.class);
   private final Animation selector = new Animation(18.0F, 0.0F);
   private int x;
   private int y;
   public static final int BAR_H = 26;
   private boolean bar;
   private final int[][] tabRects = new int[ModuleCategory.values().length][4];
   private final Animation barSel = new Animation(18.0F, -1.0F);
   private boolean compactBar;

   public CategoryPanel(ModuleManager modules, ModuleCategory initial) {
      this.modules = modules;

      for (ModuleCategory category : ModuleCategory.values()) {
         this.hover.put(category, new Animation(16.0F, 0.0F));
      }

      this.selector.snap(initial.ordinal());
   }

   public int width() {
      return this.width;
   }

   public boolean compact() {
      return this.width == 34;
   }

   public void setCompact(boolean compact) {
      this.width = compact ? 34 : fullWidth();
   }

   private static int fullWidth() {
      int label = 0;

      for (ModuleCategory category : ModuleCategory.values()) {
         label = Math.max(label, Fonts.width(category.displayName()));
      }

      int badge = Fonts.width("00") + 6;
      return Math.max(112, 27 + label + 6 + badge + 12);
   }

   public void render(GuiGraphicsExtractor ctx, int x, int y, int height, ModuleCategory selected, int mouseX, int mouseY) {
      this.bar = false;
      this.x = x;
      this.y = y;
      // shrink rows so the categories never run into the Edit HUD / Keybinds / Mods buttons
      this.rowH = Math.max(14, Math.min(22, (height - 129) / ModuleCategory.values().length));
      int WIDTH = this.width;
      RenderUtil.roundedRect(ctx, x, y, x + WIDTH, y + height, 6, Theme.SIDEBAR);
      RenderUtil.rect(ctx, x + WIDTH - 1, y + 6, x + WIDTH, y + height - 6, 654311423);
      if (this.compact()) {
         BrandLogo.draw(ctx, x + 9, y + 7, 16);
      } else {
         BrandLogo.draw(ctx, x + 5, y + 7, 16);
         Fonts.draw(ctx, "NIGHTSHADE", x + 25, y + 7, Theme.accentLight(), false);
         Fonts.draw(ctx, "CLIENT", x + 25, y + 16, Theme.TEXT_DIM, false);
      }

      RenderUtil.horizontalGradient(ctx, x + 10, y + 29, x + WIDTH - 10, y + 30, ColorUtil.withAlpha(Theme.accent(), 160), 0);
      this.selector.setTarget(selected.ordinal());
      float selectorY = y + 38 + this.selector.update() * this.rowH;
      int sy = Math.round(selectorY);
      RenderUtil.roundedRect(ctx, x + 6, sy, x + WIDTH - 7, sy + this.rowH - 2, 4, Theme.SELECTED);
      RenderUtil.roundedRect(ctx, x + 6, sy + 4, x + 8, sy + this.rowH - 6, 1, Theme.accent());

      for (ModuleCategory category : ModuleCategory.values()) {
         int ty = y + 38 + category.ordinal() * this.rowH;
         boolean hovered = RenderUtil.isHovered(mouseX, mouseY, x + 6, ty, x + WIDTH - 7, ty + this.rowH - 2);
         float h = this.hover.get(category).setTarget(hovered && category != selected ? 1.0F : 0.0F).update();
         if (h > 0.01F) {
            RenderUtil.roundedRect(ctx, x + 6, ty, x + WIDTH - 7, ty + this.rowH - 2, 4, ColorUtil.fade(Theme.PANEL_HOVER, h));
         }

         int color = category == selected ? -1906960 : ColorUtil.lerp(Theme.TEXT_MUTED, -1906960, h);
         if (!this.modules.isCategoryEnabled(category)) {
            color = Theme.TEXT_DIM;
         }

         if (this.compact()) {
            PixelIcons.category(ctx, category, x + 13, ty + this.rowH / 2 - 5, color);
         } else {
            PixelIcons.category(ctx, category, x + 15, ty + this.rowH / 2 - 5, color);
            Fonts.draw(ctx, category.displayName(), x + 27, ty + this.rowH / 2 - 5, color, false);
            int enabled = this.modules.countEnabled(category);
            if (!this.modules.isCategoryEnabled(category)) {
               Fonts.draw(ctx, "off", x + WIDTH - 12 - Fonts.width("off"), ty + this.rowH / 2 - 5, Theme.TEXT_DIM, false);
            } else if (enabled > 0) {
               String count = Integer.toString(enabled);
               int cw = Fonts.width(count) + 6;
               int cx = x + WIDTH - 12 - cw;
               RenderUtil.roundedRect(ctx, cx, ty + this.rowH / 2 - 7, cx + cw, ty + this.rowH / 2 + 4, 3, ColorUtil.withAlpha(Theme.accent(), 102));
               Fonts.draw(ctx, count, cx + 3, ty + this.rowH / 2 - 5, -1906960, false);
            }
         }
      }
   }

   public boolean isBar() {
      return this.bar;
   }

   public void renderBar(GuiGraphicsExtractor ctx, int x, int y, int w, int rightReserve, ModuleCategory selected, int mouseX, int mouseY) {
      this.bar = true;
      this.x = x;
      this.y = y;
      BrandLogo.drawMark(ctx, x + 9, y + 5, 16, Theme.accentLight());
      int brandEnd = x + 28;
      String brand = "NIGHTSHADE";
      int brandW = 0;

      for (char c : brand.toCharArray()) {
         brandW += Fonts.width(String.valueOf(c)) + 1;
      }

      ModuleCategory[] cats = ModuleCategory.values();
      int gap = 4;
      int full = 0;

      for (ModuleCategory c : cats) {
         full += 13 + Fonts.width(c.displayName()) + 12 + gap;
      }

      full -= gap;
      int avail = x + w - rightReserve - 8;
      boolean showBrand = brandEnd + brandW + 12 + full <= avail;
      if (showBrand) {
         int bx = brandEnd;

         for (char c : brand.toCharArray()) {
            String ch = String.valueOf(c);
            Fonts.draw(ctx, ch, bx, y + 10, -1906960, false);
            bx += Fonts.width(ch) + 1;
         }

         brandEnd = bx + 12;
      }

      boolean labels = brandEnd + full <= avail;
      int total = labels ? full : cats.length * (21 + gap) - gap;
      int tx = showBrand ? Math.max(brandEnd, x + (w - total) / 2) : brandEnd + 4;
      if (tx + total > avail) {
         tx = Math.max(brandEnd, avail - total);
      }

      for (ModuleCategory c : cats) {
         int tw = labels ? 13 + Fonts.width(c.displayName()) + 12 : 21;
         int[] r = this.tabRects[c.ordinal()];
         r[0] = tx;
         r[1] = y + 5;
         r[2] = tx + tw;
         r[3] = y + 26 - 5;
         tx += tw + gap;
      }

      int[] target = this.tabRects[selected.ordinal()];
      if (this.barSel.get() < 0.0F) {
         this.barSel.snap(target[0]);
      }

      float sx = this.barSel.setTarget(target[0]).update();
      int selW = target[2] - target[0];
      RenderUtil.roundedRect(ctx, Math.round(sx) + selW / 2 - 7, target[3] + 1, Math.round(sx) + selW / 2 + 7, target[3] + 3, 1, Theme.accent());

      for (ModuleCategory c : cats) {
         int[] r = this.tabRects[c.ordinal()];
         boolean hovered = RenderUtil.isHovered(mouseX, mouseY, r[0], r[1], r[2], r[3]);
         float h = this.hover.get(c).setTarget(hovered && c != selected ? 1.0F : 0.0F).update();
         if (h > 0.01F) {
            int half = Math.round(5.0F * h);
            int mid = (r[0] + r[2]) / 2;
            ctx.fill(mid - half, r[3] + 1, mid + half, r[3] + 2, ColorUtil.withAlpha(Theme.accentLight(), Math.round(144.0F * h)));
         }

         int color = c == selected ? -1 : ColorUtil.lerp(Theme.TEXT_MUTED, -1906960, h);
         if (!this.modules.isCategoryEnabled(c)) {
            color = Theme.TEXT_DIM;
         }

         PixelIcons.category(ctx, c, r[0] + 6, r[1] + 4, color);
         if (labels) {
            Fonts.draw(ctx, c.displayName(), r[0] + 19, r[1] + 5, color, false);
         }
      }

      this.compactBar = !labels;
   }

   public int[] tabRect(ModuleCategory category) {
      return this.tabRects[category.ordinal()];
   }

   public boolean barIconsOnly() {
      return this.bar && this.compactBar;
   }

   public void renderFooter(GuiGraphicsExtractor ctx, int bottom) {
      if (!this.compact()) {
         String mc = SharedConstants.getCurrentVersion().name();
         String version = "v" + NightshadeClient.VERSION + "  |  MC " + mc;
         if (Fonts.width(version) > this.width - 20) {
            version = "v" + NightshadeClient.VERSION + " | " + mc;
         }

         Fonts.draw(ctx, Fonts.trim(version, this.width - 20), this.x + 12, bottom - 14, Theme.TEXT_DIM, false);
      }
   }

   @Nullable
   public ModuleCategory categoryAt(double mouseX, double mouseY) {
      if (this.bar) {
         for (ModuleCategory category : ModuleCategory.values()) {
            int[] r = this.tabRects[category.ordinal()];
            if (RenderUtil.isHovered(mouseX, mouseY, r[0], r[1], r[2], r[3])) {
               return category;
            }
         }

         return null;
      } else {
         for (ModuleCategory categoryx : ModuleCategory.values()) {
            int ty = this.y + 38 + categoryx.ordinal() * this.rowH;
            if (RenderUtil.isHovered(mouseX, mouseY, this.x + 6, ty, this.x + this.width - 7, ty + this.rowH - 2)) {
               return categoryx;
            }
         }

         return null;
      }
   }
}
