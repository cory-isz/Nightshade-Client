package com.nightshade.gui.menu;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.module.visual.CustomCrosshair;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.CrosshairPattern;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map.Entry;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public final class CrosshairEditorScreen extends NsMenuScreen {
   private static final String[] MIRRORS = new String[]{"Off", "Left / Right", "All 4 Sides"};
   private static final int[] SWATCHES = new int[]{-1, -16777216, -41862, -10754917, -11544321, -7332, -4745985, -29992};
   private static final int[][] BACKDROPS = new int[][]{{-8407834, -3875342}, {-10646986, -13348321}, {-15066588, -16053488}};
   @Nullable
   private final Screen parent;
   private CrosshairPattern pattern;
   private final Deque<CrosshairPattern> undo = new ArrayDeque<>();
   private int mirror = 1;
   private boolean painting;
   private boolean paintValue;
   private String status = "";
   private long statusUntil;
   private final NsButton mirrorButton = new NsButton("", NsButton.Style.SECONDARY, () -> this.mirror = (this.mirror + 1) % MIRRORS.length);
   private final NsButton clear = new NsButton("Clear", NsButton.Style.SECONDARY, () -> this.apply(CrosshairPattern.empty()));
   private final NsButton invert = new NsButton("Invert", NsButton.Style.SECONDARY, () -> this.apply(this.pattern.inverted()));
   private final NsButton undoButton = new NsButton("Undo", NsButton.Style.SECONDARY, this::undo);
   private final NsButton outlineButton = new NsButton("", NsButton.Style.SECONDARY, this::toggleOutline);
   private final NsButton smaller = new NsButton("-", NsButton.Style.SECONDARY, () -> this.changePixel(-1));
   private final NsButton bigger = new NsButton("+", NsButton.Style.SECONDARY, () -> this.changePixel(1));
   private final NsButton copy = new NsButton("Copy Code", NsButton.Style.SECONDARY, this::copyCode);
   private final NsButton paste = new NsButton("Paste Code", NsButton.Style.SECONDARY, this::pasteCode);
   private final NsButton done = new NsButton("Done", NsButton.Style.PRIMARY, this::onClose);
   private int canvasX;
   private int canvasY;
   private int cell;
   private final int[][] presetRects = new int[CrosshairPattern.PRESETS.size()][4];
   private final int[][] swatchRects = new int[SWATCHES.length][4];

   public CrosshairEditorScreen(@Nullable Screen parent) {
      super(Component.literal("Crosshair Editor"));
      this.parent = parent;
      CustomCrosshair module = module();
      this.pattern = module == null ? CrosshairPattern.preset("Gap Cross") : module.pattern();
   }

   @Nullable
   private static CustomCrosshair module() {
      return NightshadeClient.client().modules().get(CustomCrosshair.class);
   }

   private void apply(CrosshairPattern next) {
      if (!next.equals(this.pattern)) {
         this.pushUndo();
         this.commit(next);
      }
   }

   private void pushUndo() {
      this.undo.push(this.pattern.copy());

      while (this.undo.size() > 64) {
         this.undo.removeLast();
      }
   }

   private void commit(CrosshairPattern next) {
      this.pattern = next;
      CustomCrosshair module = module();
      if (module != null) {
         if (!module.isEnabled()) {
            NightshadeClient.client().modules().setEnabled(module, true);
         }

         module.setPattern(next);
      }
   }

   private void undo() {
      if (!this.undo.isEmpty()) {
         this.commit(this.undo.pop());
      }
   }

   private void paint(int gx, int gy) {
      CrosshairPattern next = this.pattern.copy();
      int mx = 14 - gx;
      int my = 14 - gy;
      next.set(gx, gy, this.paintValue);
      if (this.mirror >= 1) {
         next.set(mx, gy, this.paintValue);
      }

      if (this.mirror >= 2) {
         next.set(gx, my, this.paintValue);
         next.set(mx, my, this.paintValue);
      }

      if (!next.equals(this.pattern)) {
         this.commit(next);
      }
   }

   private void toggleOutline() {
      CustomCrosshair module = module();
      if (module != null) {
         module.outlineSetting().toggle();
      }
   }

   private void changePixel(int delta) {
      CustomCrosshair module = module();
      if (module != null) {
         module.pixelSizeSetting().set((double)Math.max(1, Math.min(6, module.pixelSizeSetting().intValue() + delta)));
      }
   }

   private void copyCode() {
      CustomCrosshair module = module();
      int color = module == null ? -1 : module.colorSetting().get();
      boolean outline = module != null && module.outlineSetting().get();
      this.minecraft.keyboardHandler.setClipboard(this.pattern.toCode(color, outline));
      this.flash("Code copied - share it with your friends");
   }

   private void pasteCode() {
      CrosshairPattern.Code code = CrosshairPattern.parseCode(this.minecraft.keyboardHandler.getClipboard());
      if (code == null) {
         this.flash("Your clipboard doesn't hold a crosshair code");
      } else {
         this.apply(code.pattern());
         CustomCrosshair module = module();
         if (module != null) {
            module.colorSetting().set(code.argb());
            module.outlineSetting().set(code.outline());
         }

         this.flash("Crosshair pasted");
      }
   }

   private void flash(String message) {
      this.status = message;
      this.statusUntil = System.currentTimeMillis() + 2500L;
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      CustomCrosshair module = module();
      int color = module == null ? -1 : module.colorSetting().argb();
      boolean outline = module != null && module.outlineSetting().get();
      int outlineColor = module == null ? -1073741824 : module.outlineColorSetting().argb();
      int pixel = module == null ? 2 : module.pixelSizeSetting().intValue();
      int w = Math.min(this.width - 24, 580);
      int h = Math.min(this.height - 24, 330);
      int px1 = (this.width - w) / 2;
      int py1 = (this.height - h) / 2;
      int px2 = px1 + w;
      int py2 = py1 + h;
      Fx.shadow(ctx, px1, py1 + 3, px2, py2 + 3, 12, -1610612736);
      RenderUtil.roundedRect(ctx, px1, py1, px2, py2, 8, ColorUtil.withAlpha(Theme.BACKGROUND, 216));
      RenderUtil.roundedOutline(ctx, px1, py1, px2, py2, 8, 654311423);
      int mid = (px1 + px2) / 2;
      RenderUtil.horizontalGradient(ctx, px1 + 8, py1, mid, py1 + 1, 0, ColorUtil.withAlpha(Theme.accentLight(), 176));
      RenderUtil.horizontalGradient(ctx, mid, py1, px2 - 8, py1 + 1, ColorUtil.withAlpha(Theme.accentLight(), 176), 0);
      Fonts.draw(ctx, "Crosshair Editor", px1 + 14, py1 + 11, -1906960, false);
      Fonts.draw(ctx, "Left click draws, right click erases. Arrow keys move it, Ctrl+Z undoes.", px1 + 14, py1 + 22, Theme.TEXT_DIM, false);
      int side = Math.min(h - 96, 210);
      this.cell = Math.max(6, side / 15);
      side = this.cell * 15;
      this.canvasX = px1 + 14;
      this.canvasY = py1 + 40;
      RenderUtil.roundedRect(ctx, this.canvasX - 4, this.canvasY - 4, this.canvasX + side + 4, this.canvasY + side + 4, 5, 1342177280);

      for (int gy = 0; gy < 15; gy++) {
         for (int gx = 0; gx < 15; gx++) {
            int x = this.canvasX + gx * this.cell;
            int y = this.canvasY + gy * this.cell;
            boolean centre = gx == 7 || gy == 7;
            int bg = (gx + gy & 1) == 0 ? -14672852 : -15067356;
            if (centre) {
               bg = ColorUtil.lerp(bg, Theme.accent(), 0.16F);
            }

            RenderUtil.rect(ctx, x, y, x + this.cell, y + this.cell, bg);
            if (this.pattern.get(gx, gy)) {
               RenderUtil.rect(ctx, x + 1, y + 1, x + this.cell - 1, y + this.cell - 1, ColorUtil.withAlpha(color, 255));
            }
         }
      }

      int hx = (mouseX - this.canvasX) / Math.max(1, this.cell);
      int hy = (mouseY - this.canvasY) / Math.max(1, this.cell);
      if (mouseX >= this.canvasX && mouseY >= this.canvasY && hx < 15 && hy < 15) {
         int xx = this.canvasX + hx * this.cell;
         int yx = this.canvasY + hy * this.cell;
         RenderUtil.roundedOutline(ctx, xx, yx, xx + this.cell, yx + this.cell, 1, ColorUtil.withAlpha(Theme.accentLight(), 224));
      }

      int cxm = this.canvasX + 7 * this.cell + this.cell / 2;
      int cym = this.canvasY + 7 * this.cell + this.cell / 2;
      RenderUtil.roundedOutline(ctx, cxm - this.cell / 2 - 1, cym - this.cell / 2 - 1, cxm + this.cell / 2 + 2, cym + this.cell / 2 + 2, 1, 1627389951);
      int ty = this.canvasY + side + 10;
      this.mirrorButton.label("Mirror: " + MIRRORS[this.mirror]);
      int mw = Math.max(92, this.mirrorButton.preferredWidth());
      this.mirrorButton.render(ctx, this.canvasX - 4, ty, mw, 17, mouseX, mouseY);
      int tx = this.canvasX - 4 + mw + 4;
      int rest = (this.canvasX + side + 4 - tx - 8) / 3;
      this.clear.render(ctx, tx, ty, rest, 17, mouseX, mouseY);
      this.invert.render(ctx, tx + rest + 4, ty, rest, 17, mouseX, mouseY);
      this.undoButton.enabled(!this.undo.isEmpty()).render(ctx, tx + (rest + 4) * 2, ty, rest, 17, mouseX, mouseY);
      int rx1 = this.canvasX + side + 18;
      int rx2 = px2 - 14;
      int rw = rx2 - rx1;
      int yx = py1 + 40;
      int avail = py2 - 30 - yx;
      boolean tight = avail < 207;
      if (!tight) {
         Fonts.draw(ctx, "Preview", rx1, yx, Theme.TEXT_MUTED, false);
         yx += 11;
      }

      int tileW = (rw - 8) / 3;
      int tileH = tight ? Math.max(22, Math.min(54, avail - 74 - 38)) : 54;

      for (int i = 0; i < BACKDROPS.length; i++) {
         int xx = rx1 + i * (tileW + 4);
         RenderUtil.roundedRect(ctx, xx, yx, xx + tileW, yx + tileH, 4, -16777216);
         Fx.verticalGradient(ctx, xx + 1, yx + 1, xx + tileW - 1, yx + tileH - 1, BACKDROPS[i][0], BACKDROPS[i][1]);
         this.pattern.draw(ctx, xx + tileW / 2.0F, yx + tileH / 2.0F, pixel, color, outline, outlineColor);
      }

      yx += tileH + 10;
      Fonts.draw(ctx, "Presets", rx1, yx, Theme.TEXT_MUTED, false);
      yx += 11;
      int cols = 6;
      int pw = (rw - (cols - 1) * 4) / cols;
      int ph = Math.min(pw, 34);
      if (tight) {
         ph = Math.max(15, Math.min(ph, (avail - 74 - tileH) / 2));
      }

      int i = 0;

      for (Entry<String, CrosshairPattern> preset : CrosshairPattern.PRESETS.entrySet()) {
         int xx = rx1 + i % cols * (pw + 4);
         int yy = yx + i / cols * (ph + 4);
         this.presetRects[i] = new int[]{xx, yy, xx + pw, yy + ph};
         boolean hovered = RenderUtil.isHovered(mouseX, mouseY, xx, yy, xx + pw, yy + ph);
         boolean current = preset.getValue().equals(this.pattern);
         RenderUtil.roundedRect(ctx, xx, yy, xx + pw, yy + ph, 4, current ? ColorUtil.withAlpha(Theme.accent(), 96) : (hovered ? 1090519039 : 805306368));
         RenderUtil.roundedOutline(ctx, xx, yy, xx + pw, yy + ph, 4, current ? ColorUtil.withAlpha(Theme.accent(), 224) : 486539263);
         drawMini(ctx, preset.getValue(), xx + pw / 2, yy + ph / 2, Math.max(1, Math.min(2, (ph - 4) / 15)));
         if (hovered) {
            this.status = preset.getKey();
            this.statusUntil = System.currentTimeMillis() + 50L;
         }

         i++;
      }

      yx += 2 * (ph + 4) + 6;
      Fonts.draw(ctx, "Colour", rx1, yx + 4, Theme.TEXT_MUTED, false);
      int sx = rx1 + 42;
      int current = module == null ? -1 : module.colorSetting().get();

      for (int s = 0; s < SWATCHES.length; s++) {
         int xx = sx + s * 17;
         this.swatchRects[s] = new int[]{xx, yx, xx + 14, yx + 14};
         RenderUtil.roundedRect(ctx, xx - 1, yx - 1, xx + 15, yx + 15, 3, current == SWATCHES[s] ? Theme.accentLight() : 1090519039);
         RenderUtil.roundedRect(ctx, xx, yx, xx + 14, yx + 14, 3, SWATCHES[s]);
      }

      yx += 22;
      this.outlineButton.label("Outline: " + (outline ? "On" : "Off"));
      this.outlineButton.render(ctx, rx1, yx, 84, 17, mouseX, mouseY);
      Fonts.draw(ctx, "Pixel size", rx1 + 96, yx + 5, Theme.TEXT_MUTED, false);
      int bx = rx1 + 96 + Fonts.width("Pixel size") + 8;
      this.smaller.render(ctx, bx, yx, 17, 17, mouseX, mouseY);
      Fonts.drawCentered(ctx, String.valueOf(pixel), bx + 17 + 11, yx + 5, -1906960, false);
      this.bigger.render(ctx, bx + 17 + 22, yx, 17, 17, mouseX, mouseY);
      int fy = py2 - 25;
      this.copy.render(ctx, px1 + 14, fy, 80, 17, mouseX, mouseY);
      this.paste.render(ctx, px1 + 14 + 84, fy, 80, 17, mouseX, mouseY);
      this.done.render(ctx, px2 - 14 - 80, fy, 80, 17, mouseX, mouseY);
      if (System.currentTimeMillis() < this.statusUntil) {
         Fonts.draw(ctx, Fonts.trim(this.status, Math.max(0, px2 - 14 - 80 - 6 - (px1 + 14 + 172))), px1 + 14 + 172, fy + 5, Theme.accentLight(), false);
      } else {
         Fonts.draw(ctx, this.pattern.count() + " pixels", px1 + 14 + 172, fy + 5, Theme.TEXT_DIM, false);
      }

      Notifications.renderIfEnabled(ctx);
   }

   private static void drawMini(GuiGraphicsExtractor ctx, CrosshairPattern p, int cx, int cy, int px) {
      int origin = -7 * px - px / 2;

      for (int gy = 0; gy < 15; gy++) {
         for (int gx = 0; gx < 15; gx++) {
            if (p.get(gx, gy)) {
               int x = cx + origin + gx * px;
               int y = cy + origin + gy * px;
               RenderUtil.rect(ctx, x, y, x + px, y + px, -1);
            }
         }
      }
   }

   private int[] canvasCell(double mouseX, double mouseY) {
      if (this.cell > 0 && !(mouseX < this.canvasX) && !(mouseY < this.canvasY)) {
         int gx = (int)((mouseX - this.canvasX) / this.cell);
         int gy = (int)((mouseY - this.canvasY) / this.cell);
         return gx < 15 && gy < 15 ? new int[]{gx, gy} : null;
      } else {
         return null;
      }
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      for (NsButton b : new NsButton[]{
         this.mirrorButton, this.clear, this.invert, this.undoButton, this.outlineButton, this.smaller, this.bigger, this.copy, this.paste, this.done
      }) {
         if (b.click(mouseX, mouseY, button)) {
            return true;
         }
      }

      int[] c = this.canvasCell(mouseX, mouseY);
      if (c == null || button != 0 && button != 1) {
         if (button != 0) {
            return false;
         } else {
            int i = 0;

            for (CrosshairPattern preset : CrosshairPattern.PRESETS.values()) {
               int[] r = this.presetRects[i++];
               if (RenderUtil.isHovered(mouseX, mouseY, r[0], r[1], r[2], r[3])) {
                  this.apply(preset.copy());
                  return true;
               }
            }

            for (int s = 0; s < SWATCHES.length; s++) {
               int[] r = this.swatchRects[s];
               if (RenderUtil.isHovered(mouseX, mouseY, r[0], r[1], r[2], r[3])) {
                  CustomCrosshair module = module();
                  if (module != null) {
                     module.colorSetting().set(SWATCHES[s]);
                  }

                  return true;
               }
            }

            return false;
         }
      } else {
         this.painting = true;
         this.paintValue = button == 0;
         this.pushUndo();
         this.paint(c[0], c[1]);
         return true;
      }
   }

   @Override
   protected boolean onMouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
      if (this.painting) {
         int[] c = this.canvasCell(mouseX, mouseY);
         if (c != null) {
            this.paint(c[0], c[1]);
         }

         return true;
      } else {
         return false;
      }
   }

   @Override
   protected boolean onMouseReleased(double mouseX, double mouseY, int button) {
      if (this.painting) {
         this.painting = false;
         if (!this.undo.isEmpty() && this.undo.peek().equals(this.pattern)) {
            this.undo.pop();
         }

         return true;
      } else {
         return false;
      }
   }

   @Override
   protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
      int dx = keyCode == 80 ? -1 : (keyCode == 79 ? 1 : 0);
      int dy = keyCode == 82 ? -1 : (keyCode == 81 ? 1 : 0);
      if (dx != 0 || dy != 0) {
         this.apply(this.pattern.shifted(dx, dy));
         return true;
      } else if (keyCode == 29 && (modifiers & 2) != 0) {
         this.undo();
         return true;
      } else {
         return false;
      }
   }

   public void onClose() {
      NightshadeClient.client().config().saveDirty();
      this.minecraft.gui.setScreen(this.parent);
   }
}
