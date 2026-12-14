package com.nightshade.hud;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.GuiDraw;
import com.nightshade.gui.NsScreen;
import com.nightshade.manager.ClientManager;
import com.nightshade.module.HudModule;
import com.nightshade.module.interfaces.HudEditorModule;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public final class HudEditorScreen extends NsScreen {
   private static final int GUIDE_SNAP = 4;
   private final ClientManager manager = NightshadeClient.client();
   private final HudEditorModule settings = this.manager.modules().get(HudEditorModule.class);
   @Nullable
   private final Screen parent;
   @Nullable
   private HudModule dragging;
   @Nullable
   private HudModule selected;
   private double dragOffsetX;
   private double dragOffsetY;
   private boolean snappedVertical;
   private boolean snappedHorizontal;
   private int resetX;
   private int layoutsX;
   private int layoutsW;
   private boolean layoutsOpen;
   @Nullable
   private HudPresets.Snapshot layoutUndo;
   private String layoutHint = "";
   private final List<HudEditorScreen.LayoutPill> layoutPills = new ArrayList<>();
   private int doneX;
   private int themeX;
   private int buttonsY;
   private final List<Integer> guideX = new ArrayList<>();
   private final List<Integer> guideY = new ArrayList<>();
   private final Animation toolbarFade = new Animation(14.0F, 1.0F);
   private int toolbarX;
   private int toolbarY;
   private int toolbarW;
   private int snapX;
   private int snapW;
   private final List<HudEditorScreen.Chip> chips = new ArrayList<>();

   public HudEditorScreen(@Nullable Screen parent) {
      super(Component.literal("HUD Editor"));
      this.parent = parent;
   }

   public boolean isPauseScreen() {
      return false;
   }

   public void extractBackground(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      ctx.fill(0, 0, this.width, this.height, Theme.tint(1342505488));
      if (this.settings != null && this.settings.snap()) {
         int step = Math.max(8, this.settings.gridSize() * 4);

         for (int x = step; x < this.width; x += step) {
            ctx.fill(x, 0, x + 1, this.height, 218103807);
         }

         for (int y = step; y < this.height; y += step) {
            ctx.fill(0, y, this.width, y + 1, 218103807);
         }
      }

      int guideColor = ColorUtil.withAlpha(Theme.accentLight(), 208);
      if (this.dragging != null) {
         if (this.snappedVertical) {
            ctx.fill(this.width / 2, 0, this.width / 2 + 1, this.height, guideColor);
         }

         if (this.snappedHorizontal) {
            ctx.fill(0, this.height / 2, this.width, this.height / 2 + 1, guideColor);
         }

         for (int gx : this.guideX) {
            ctx.fill(gx, 0, gx + 1, this.height, ColorUtil.withAlpha(Theme.accentLight(), 144));
         }

         for (int gy : this.guideY) {
            ctx.fill(0, gy, this.width, gy + 1, ColorUtil.withAlpha(Theme.accentLight(), 144));
         }
      }

      List<HudModule> modules = this.manager.modules().getHudModules();
      List<HudModule> enabled = new ArrayList<>();

      for (HudModule module : modules) {
         if (module.isEnabled()) {
            enabled.add(module);
         }
      }

      HudLayout.apply(enabled, this.width, this.height);
      HudModule hovered = this.dragging != null ? this.dragging : this.moduleAt(mouseX, mouseY);

      for (HudModule modulex : modules) {
         int x = modulex.getScreenX(this.width);
         int y = modulex.getScreenY(this.height);
         int w = modulex.getScaledWidth();
         int h = modulex.getScaledHeight();
         boolean active = modulex == hovered || modulex == this.selected;
         if (modulex.isEnabled()) {
            RenderUtil.roundedRect(ctx, x - 2, y - 2, x + w + 2, y + h + 2, 3, active ? ColorUtil.withAlpha(Theme.accent(), 48) : 352321535);
            this.manager.hud().renderSafely(modulex, ctx, delta, true);
            RenderUtil.roundedOutline(ctx, x - 2, y - 2, x + w + 2, y + h + 2, 3, active ? Theme.accentLight() : 1090519039);
         }
      }

      if (hovered != null) {
         String label = hovered.getName()
            + "  "
            + String.format(Locale.ROOT, "%.2fx", hovered.scaleSetting().get())
            + (hovered.hasCustomPosition() ? "" : "  · auto");
         int lw = Fonts.width(label);
         int lx = Math.max(2, Math.min(hovered.getScreenX(this.width), this.width - lw - 8));
         int ly = hovered.getScreenY(this.height) - 15;
         if (ly < 2) {
            ly = hovered.getScreenY(this.height) + hovered.getScaledHeight() + 5;
         }

         RenderUtil.roundedRect(ctx, lx - 1, ly - 1, lx + lw + 7, ly + Fonts.height() + 3, 3, Theme.tint(-267515878));
         RenderUtil.roundedOutline(ctx, lx - 1, ly - 1, lx + lw + 7, ly + Fonts.height() + 3, 3, ColorUtil.withAlpha(Theme.accent(), 160));
         Fonts.draw(ctx, label, lx + 3, ly + 2, -1906960, false);
      }

      this.renderToolbar(ctx, mouseX, mouseY, enabled);
      Notifications.renderIfEnabled(ctx);
   }

   private static void dashed(GuiGraphicsExtractor ctx, int x1, int y1, int x2, int y2, int color) {
      for (int x = x1; x < x2; x += 4) {
         ctx.fill(x, y1, Math.min(x + 2, x2), y1 + 1, color);
         ctx.fill(x, y2 - 1, Math.min(x + 2, x2), y2, color);
      }

      for (int y = y1; y < y2; y += 4) {
         ctx.fill(x1, y, x1 + 1, Math.min(y + 2, y2), color);
         ctx.fill(x2 - 1, y, x2, Math.min(y + 2, y2), color);
      }
   }

   private void renderToolbar(GuiGraphicsExtractor ctx, int mouseX, int mouseY, List<HudModule> enabled) {
      float alpha = this.toolbarFade.setTarget(this.dragging != null ? 0.0F : 1.0F).update();
      String help = "Drag · Scroll to scale · Right click to hide · Arrows to nudge";
      List<HudModule> hidden = new ArrayList<>();

      for (HudModule m : this.manager.modules().getHudModules()) {
         if (!m.isEnabled()) {
            hidden.add(m);
         }
      }

      String snapLabel = "Snap: " + (this.settings != null && this.settings.snap() ? "On" : "Off");
      int resetW = GuiDraw.pillWidth("Reset Layout");
      String layoutsLabel = this.layoutsOpen ? "Layouts ▴" : "Layouts ▾";
      this.layoutsW = GuiDraw.pillWidth(layoutsLabel);
      this.snapW = GuiDraw.pillWidth(snapLabel);
      int doneW = GuiDraw.pillWidth("Done");
      int themeW = GuiDraw.pillWidth("Theme");
      int buttonsW = resetW + this.layoutsW + this.snapW + themeW + doneW + 24;
      this.toolbarW = Math.max(buttonsW, Math.min(Fonts.width(help), this.width - 20)) + 16;
      this.chips.clear();
      int chipsTop = 40;
      int cx = 8;
      int cy = chipsTop + 12;
      int maxW = this.toolbarW - 16;

      for (HudModule mx : hidden) {
         int cw = Fonts.width(mx.getName()) + 14;
         if (cx + cw > maxW + 8 && cx > 8) {
            cx = 8;
            cy += 15;
         }

         this.chips.add(new HudEditorScreen.Chip(mx, cx, cy, cw));
         cx += cw + 4;
      }

      int barH = hidden.isEmpty() ? 40 : cy + 18;
      int layoutRow = 0;
      this.layoutPills.clear();
      if (this.layoutsOpen) {
         List<String> names = new ArrayList<>(HudPresets.PRESETS.keySet());
         if (this.layoutUndo != null) {
            names.add("Undo");
         }

         int total = -4;

         for (String n : names) {
            total += GuiDraw.pillWidth(n) + 4;
         }

         int lx = (this.toolbarW - total) / 2;

         for (String n : names) {
            int lw = GuiDraw.pillWidth(n);
            this.layoutPills.add(new HudEditorScreen.LayoutPill(n, lx, 38, lw));
            lx += lw + 4;
         }

         layoutRow = 34;

         for (int i = 0; i < this.chips.size(); i++) {
            HudEditorScreen.Chip c = this.chips.get(i);
            this.chips.set(i, new HudEditorScreen.Chip(c.module(), c.x(), c.y() + layoutRow, c.w()));
         }

         barH += layoutRow;
      }

      int[] candidates = new int[]{this.height / 2 - barH / 2, Math.max(4, this.height - barH - 58), 46, this.height / 4};
      int best = candidates[0];
      int bestCover = Integer.MAX_VALUE;
      int bx = (this.width - this.toolbarW) / 2;

      for (int candY : candidates) {
         int cover = 0;

         for (HudModule mx : enabled) {
            int mxx = mx.getScreenX(this.width);
            int my = mx.getScreenY(this.height);
            int ix = Math.max(0, Math.min(bx + this.toolbarW, mxx + mx.getScaledWidth()) - Math.max(bx, mxx));
            int iy = Math.max(0, Math.min(candY + barH, my + mx.getScaledHeight()) - Math.max(candY, my));
            cover += ix * iy;
         }

         if (cover < bestCover) {
            bestCover = cover;
            best = candY;
         }
      }

      if (this.dragging == null) {
         this.toolbarX = bx;
         this.toolbarY = best;
      }

      if (!(alpha < 0.02F)) {
         Fx.shadow(ctx, this.toolbarX, this.toolbarY + 2, this.toolbarX + this.toolbarW, this.toolbarY + barH + 2, 7, ColorUtil.fade(-1610612736, alpha));
         RenderUtil.roundedRect(ctx, this.toolbarX, this.toolbarY, this.toolbarX + this.toolbarW, this.toolbarY + barH, 7, ColorUtil.fade(-300938722, alpha));
         RenderUtil.roundedOutline(
            ctx,
            this.toolbarX,
            this.toolbarY,
            this.toolbarX + this.toolbarW,
            this.toolbarY + barH,
            7,
            ColorUtil.fade(ColorUtil.withAlpha(Theme.accent(), 128), alpha)
         );
         Fonts.drawCentered(ctx, Fonts.trim(help, this.toolbarW - 12), this.width / 2, this.toolbarY + 6, ColorUtil.fade(Theme.TEXT_MUTED, alpha), false);
         this.buttonsY = this.toolbarY + 19;
         this.resetX = (this.width - buttonsW) / 2;
         this.layoutsX = this.resetX + resetW + 6;
         this.snapX = this.layoutsX + this.layoutsW + 6;
         this.themeX = this.snapX + this.snapW + 6;
         this.doneX = this.themeX + themeW + 6;
         GuiDraw.pill(
            ctx,
            this.resetX,
            this.buttonsY,
            "Reset Layout",
            16,
            RenderUtil.isHovered(mouseX, mouseY, this.resetX, this.buttonsY, this.resetX + resetW, this.buttonsY + 16),
            ColorUtil.fade(-14249, alpha),
            ColorUtil.fade(Theme.BACKGROUND, alpha)
         );
         GuiDraw.pill(
            ctx,
            this.layoutsX,
            this.buttonsY,
            layoutsLabel,
            16,
            RenderUtil.isHovered(mouseX, mouseY, this.layoutsX, this.buttonsY, this.layoutsX + this.layoutsW, this.buttonsY + 16),
            ColorUtil.fade(-1906960, alpha),
            ColorUtil.fade(this.layoutsOpen ? ColorUtil.withAlpha(Theme.accent(), 176) : Theme.PANEL, alpha)
         );
         if (this.layoutsOpen) {
            String hint = "Pick a layout - it turns on the components it uses";

            for (HudEditorScreen.LayoutPill p : this.layoutPills) {
               int x1 = this.toolbarX + p.x();
               int y1 = this.toolbarY + p.y();
               boolean hov = RenderUtil.isHovered(mouseX, mouseY, x1, y1, x1 + p.w(), y1 + 16);
               boolean undoPill = p.name().equals("Undo");
               GuiDraw.pill(
                  ctx,
                  x1,
                  y1,
                  p.name(),
                  16,
                  hov,
                  ColorUtil.fade(-1906960, alpha),
                  ColorUtil.fade(undoPill ? ColorUtil.withAlpha(-14249, 96) : (hov ? ColorUtil.withAlpha(Theme.accent(), 144) : 822083583), alpha)
               );
               if (hov) {
                  hint = undoPill ? "Go back to how it was before the layout" : HudPresets.PRESETS.get(p.name()).description();
               }
            }

            this.layoutHint = hint;
            Fonts.drawCentered(
               ctx, Fonts.trim(this.layoutHint, this.toolbarW - 12), this.width / 2, this.toolbarY + 58, ColorUtil.fade(Theme.TEXT_DIM, alpha), false
            );
         }

         GuiDraw.pill(
            ctx,
            this.snapX,
            this.buttonsY,
            snapLabel,
            16,
            RenderUtil.isHovered(mouseX, mouseY, this.snapX, this.buttonsY, this.snapX + this.snapW, this.buttonsY + 16),
            ColorUtil.fade(-1906960, alpha),
            ColorUtil.fade(Theme.PANEL, alpha)
         );
         GuiDraw.pill(
            ctx,
            this.themeX,
            this.buttonsY,
            "Theme",
            16,
            RenderUtil.isHovered(mouseX, mouseY, this.themeX, this.buttonsY, this.themeX + themeW, this.buttonsY + 16),
            ColorUtil.fade(-1906960, alpha),
            ColorUtil.fade(Theme.PANEL, alpha)
         );
         GuiDraw.pill(
            ctx,
            this.doneX,
            this.buttonsY,
            "Done",
            16,
            RenderUtil.isHovered(mouseX, mouseY, this.doneX, this.buttonsY, this.doneX + doneW, this.buttonsY + 16),
            ColorUtil.fade(-1906960, alpha),
            ColorUtil.fade(Theme.accent(), alpha)
         );
         if (!this.chips.isEmpty()) {
            ctx.fill(
               this.toolbarX + 8,
               this.toolbarY + 39 + layoutRow,
               this.toolbarX + this.toolbarW - 8,
               this.toolbarY + 40 + layoutRow,
               ColorUtil.fade(553648127, alpha)
            );
            Fonts.draw(ctx, "Hidden · click to show", this.toolbarX + 8, this.toolbarY + 42 + layoutRow, ColorUtil.fade(Theme.TEXT_DIM, alpha), false);

            for (HudEditorScreen.Chip chip : this.chips) {
               int x1 = this.toolbarX + chip.x();
               int y1 = this.toolbarY + chip.y();
               boolean hov = RenderUtil.isHovered(mouseX, mouseY, x1, y1, x1 + chip.w(), y1 + 13);
               RenderUtil.roundedRect(ctx, x1, y1, x1 + chip.w(), y1 + 13, 6, ColorUtil.fade(hov ? ColorUtil.withAlpha(Theme.accent(), 112) : 822083583, alpha));
               Fonts.draw(ctx, chip.module().getName(), x1 + 7, y1 + 3, ColorUtil.fade(hov ? -1906960 : Theme.TEXT_MUTED, alpha), false);
            }
         }
      }
   }

   public void applyLayout(String name) {
      if (name.equals("Undo")) {
         if (this.layoutUndo != null) {
            HudPresets.restore(this.layoutUndo);
            this.layoutUndo = null;
            this.manager.notifications().info("HUD Editor", "Layout undone");
         }
      } else {
         this.layoutsOpen = true;
         HudPresets.Snapshot before = HudPresets.snapshot();
         if (HudPresets.apply(name)) {
            this.layoutUndo = before;
            this.manager.notifications().info("HUD Editor", name + " layout applied");
         }
      }
   }

   @Nullable
   private HudModule moduleAt(double mouseX, double mouseY) {
      List<HudModule> modules = this.manager.modules().getHudModules();

      for (int i = modules.size() - 1; i >= 0; i--) {
         HudModule module = modules.get(i);
         if (module.isEnabled()) {
            int x = module.getScreenX(this.width);
            int y = module.getScreenY(this.height);
            if (RenderUtil.isHovered(mouseX, mouseY, x, y, x + module.getScaledWidth(), y + module.getScaledHeight())) {
               return module;
            }
         }
      }

      return null;
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (button == 0 && RenderUtil.isHovered(mouseX, mouseY, this.doneX, this.buttonsY, this.doneX + GuiDraw.pillWidth("Done"), this.buttonsY + 16)) {
         this.onClose();
         return true;
      } else {
         if (button == 0 && this.dragging == null) {
            for (HudEditorScreen.Chip chip : this.chips) {
               int x1 = this.toolbarX + chip.x();
               int y1 = this.toolbarY + chip.y();
               if (RenderUtil.isHovered(mouseX, mouseY, x1, y1, x1 + chip.w(), y1 + 13)) {
                  this.manager.modules().setEnabled(chip.module(), true);
                  return true;
               }
            }
         }

         if (button == 0 && RenderUtil.isHovered(mouseX, mouseY, this.themeX, this.buttonsY, this.themeX + GuiDraw.pillWidth("Theme"), this.buttonsY + 16)) {
            this.minecraft.gui.setScreen(new HudThemeScreen(this));
            return true;
         } else if (button == 0 && RenderUtil.isHovered(mouseX, mouseY, this.layoutsX, this.buttonsY, this.layoutsX + this.layoutsW, this.buttonsY + 16)) {
            this.layoutsOpen = !this.layoutsOpen;
            return true;
         } else {
            if (button == 0 && this.layoutsOpen) {
               for (HudEditorScreen.LayoutPill p : this.layoutPills) {
                  int x1 = this.toolbarX + p.x();
                  int y1 = this.toolbarY + p.y();
                  if (RenderUtil.isHovered(mouseX, mouseY, x1, y1, x1 + p.w(), y1 + 16)) {
                     this.applyLayout(p.name());
                     return true;
                  }
               }
            }

            if (button == 0
               && this.settings != null
               && RenderUtil.isHovered(mouseX, mouseY, this.snapX, this.buttonsY, this.snapX + this.snapW, this.buttonsY + 16)) {
               this.settings.toggleSnap();
               return true;
            } else if (button == 0
               && RenderUtil.isHovered(mouseX, mouseY, this.resetX, this.buttonsY, this.resetX + GuiDraw.pillWidth("Reset Layout"), this.buttonsY + 16)) {
               for (HudModule module : this.manager.modules().getHudModules()) {
                  module.resetPosition();
                  module.setScale(module.scaleSetting().getDefault());
               }

               this.manager.notifications().info("HUD Editor", "Layout reset");
               return true;
            } else {
               HudModule module = this.moduleAt(mouseX, mouseY);
               if (module == null) {
                  this.selected = null;
                  return false;
               } else if (button == 1) {
                  this.manager.modules().toggle(module);
                  return true;
               } else if (button == 0) {
                  this.dragging = module;
                  this.selected = module;
                  this.dragOffsetX = mouseX - module.getScreenX(this.width);
                  this.dragOffsetY = mouseY - module.getScreenY(this.height);
                  return true;
               } else {
                  return false;
               }
            }
         }
      }
   }

   @Override
   protected boolean onMouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
      HudModule module = this.dragging;
      if (module == null) {
         return false;
      } else {
         double x = mouseX - this.dragOffsetX;
         double y = mouseY - this.dragOffsetY;
         int w = module.getScaledWidth();
         int h = module.getScaledHeight();
         if (this.settings != null && this.settings.snap()) {
            int grid = this.settings.gridSize();
            x = Math.round(x / grid) * grid;
            y = Math.round(y / grid) * grid;
         }

         this.snappedVertical = false;
         this.snappedHorizontal = false;
         if (this.settings != null && this.settings.guides()) {
            if (Math.abs(x + w / 2.0 - this.width / 2.0) <= 4.0) {
               x = this.width / 2.0 - w / 2.0;
               this.snappedVertical = true;
            }

            if (Math.abs(y + h / 2.0 - this.height / 2.0) <= 4.0) {
               y = this.height / 2.0 - h / 2.0;
               this.snappedHorizontal = true;
            }
         }

         this.guideX.clear();
         this.guideY.clear();
         if (this.settings != null && this.settings.smartGuides()) {
            double[] snapped = this.smartSnap(module, x, y, w, h);
            x = snapped[0];
            y = snapped[1];
         }

         if (x < 4.0) {
            x = 0.0;
         }

         if (y < 4.0) {
            y = 0.0;
         }

         if (x + w > this.width - 4) {
            x = this.width - w;
         }

         if (y + h > this.height - 4) {
            y = this.height - h;
         }

         module.setScreenPosition(x, y, this.width, this.height);
         return true;
      }
   }

   private double[] smartSnap(HudModule moving, double x, double y, int w, int h) {
      double bestDx = 5.0;
      double bestDy = 5.0;
      int lineX = 0;
      int lineY = 0;

      for (HudModule other : this.manager.modules().getHudModules()) {
         if (other != moving && other.isEnabled()) {
            int ox = other.getScreenX(this.width);
            int oy = other.getScreenY(this.height);
            int ow = other.getScaledWidth();
            int oh = other.getScaledHeight();
            int[] targetsX = new int[]{ox, ox + ow, ox + ow / 2};
            double[] mineX = new double[]{x, x + w, x + w / 2.0};

            for (int t : targetsX) {
               for (int k = 0; k < mineX.length; k++) {
                  double d = t - mineX[k];
                  if (Math.abs(d) < Math.abs(bestDx)) {
                     bestDx = d;
                     lineX = t;
                  }
               }
            }

            int[] targetsY = new int[]{oy, oy + oh, oy + oh / 2};
            double[] mineY = new double[]{y, y + h, y + h / 2.0};

            for (int t : targetsY) {
               for (int kx = 0; kx < mineY.length; kx++) {
                  double d = t - mineY[kx];
                  if (Math.abs(d) < Math.abs(bestDy)) {
                     bestDy = d;
                     lineY = t;
                  }
               }
            }
         }
      }

      if (Math.abs(bestDx) <= 4.0) {
         x += bestDx;
         this.guideX.add(lineX);
      }

      if (Math.abs(bestDy) <= 4.0) {
         y += bestDy;
         this.guideY.add(lineY);
      }

      return new double[]{x, y};
   }

   @Override
   protected boolean onMouseReleased(double mouseX, double mouseY, int button) {
      this.dragging = null;
      this.guideX.clear();
      this.guideY.clear();
      this.snappedVertical = false;
      this.snappedHorizontal = false;
      return false;
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      HudModule module = this.moduleAt(mouseX, mouseY);
      if (module != null && verticalAmount != 0.0) {
         int x = module.getScreenX(this.width);
         int y = module.getScreenY(this.height);
         module.setScale(module.scaleSetting().get() + (verticalAmount > 0.0 ? 0.05 : -0.05));
         if (module.hasCustomPosition()) {
            module.setScreenPosition(x, y, this.width, this.height);
         }

         return true;
      } else {
         return false;
      }
   }

   @Override
   protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
      if (this.selected != null) {
         int step = (modifiers & 3) != 0 ? 10 : 1;
         int dx = keyCode == 80 ? -step : (keyCode == 79 ? step : 0);
         int dy = keyCode == 82 ? -step : (keyCode == 81 ? step : 0);
         if (dx != 0 || dy != 0) {
            this.selected.setScreenPosition(this.selected.getScreenX(this.width) + dx, this.selected.getScreenY(this.height) + dy, this.width, this.height);
            return true;
         }
      }

      return false;
   }

   public void onClose() {
      if (this.minecraft != null) {
         this.minecraft.gui.setScreen(this.parent);
      }
   }

   @Override
   public void removed() {
      this.manager.config().saveDirty();
      super.removed();
   }

   private record Chip(HudModule module, int x, int y, int w) {
   }

   private record LayoutPill(String name, int x, int y, int w) {
   }
}
