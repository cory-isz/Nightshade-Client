package com.nightshade.gui.settings;

import com.nightshade.module.setting.ColorSetting;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class ColorComponent extends SettingComponent<ColorSetting> {
   private static final int HEADER = 20;
   private static final int SLIDER_H = 8;
   private static final int SLIDER_GAP = 5;
   private static final String[] LABELS = new String[]{"H", "S", "B", "A"};
   private boolean expanded;
   private int dragging = -1;
   private boolean hexFocused;
   private String hexText = "";
   private float hue;
   private float saturation;
   private float brightness;
   private int alpha;

   public ColorComponent(ColorSetting setting) {
      super(setting);
      this.syncFromSetting();
   }

   private void syncFromSetting() {
      float[] hsb = this.setting.hsb();
      if (hsb[1] > 0.0F && hsb[2] > 0.0F) {
         this.hue = hsb[0];
      }

      this.saturation = hsb[1];
      this.brightness = hsb[2];
      this.alpha = this.setting.alpha();
      if (!this.hexFocused) {
         this.hexText = this.setting.toHex();
      }
   }

   @Override
   public int height() {
      return this.expanded ? 90 : 20;
   }

   private int sliderX1() {
      return this.x + 18;
   }

   private int sliderX2() {
      return this.x + this.width - 8;
   }

   private int sliderY(int index) {
      return this.y + 20 + index * 13;
   }

   @Override
   protected void draw(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      if (this.dragging < 0) {
         this.syncFromSetting();
      }

      this.drawLabel(ctx);
      int swatchX = this.x + this.width - 26;
      RenderUtil.roundedRect(ctx, swatchX, this.y + 4, swatchX + 20, this.y + 16, 2, 0xFF000000 | this.setting.argb());
      RenderUtil.roundedOutline(ctx, swatchX, this.y + 4, swatchX + 20, this.y + 16, 2, 1090519039);
      String hex = this.setting.toHex();
      Fonts.draw(ctx, hex, swatchX - 4 - Fonts.width(hex), this.y + 6, Theme.TEXT_DIM, false);
      if (this.expanded) {
         int x1 = this.sliderX1();
         int x2 = this.sliderX2();

         for (int i = 0; i < 4; i++) {
            int sy = this.sliderY(i);
            Fonts.draw(ctx, LABELS[i], this.x + 6, sy, Theme.TEXT_MUTED, false);
            switch (i) {
               case 0:
                  drawHue(ctx, x1, sy, x2);
                  break;
               case 1:
                  RenderUtil.horizontalGradient(
                     ctx, x1, sy, x2, sy + 8, ColorUtil.hsbToRgb(this.hue, 0.0F, this.brightness), ColorUtil.hsbToRgb(this.hue, 1.0F, this.brightness)
                  );
                  break;
               case 2:
                  RenderUtil.horizontalGradient(ctx, x1, sy, x2, sy + 8, -16777216, ColorUtil.hsbToRgb(this.hue, this.saturation, 1.0F));
                  break;
               default:
                  drawChecker(ctx, x1, sy, x2, sy + 8);
                  int rgb = this.setting.argb() & 16777215;
                  RenderUtil.horizontalGradient(ctx, x1, sy, x2, sy + 8, rgb, 0xFF000000 | rgb);
            }
            float value = switch (i) {
               case 0 -> this.hue;
               case 1 -> this.saturation;
               case 2 -> this.brightness;
               default -> this.alpha / 255.0F;
            };
            int knob = x1 + Math.round((x2 - x1) * value);
            RenderUtil.rect(ctx, knob - 1, sy - 1, knob + 2, sy + 8 + 1, -1);
            RenderUtil.outline(ctx, knob - 2, sy - 2, knob + 3, sy + 8 + 2, -16777216);
         }

         int fieldY = this.sliderY(4) - 1;
         int fieldX2 = this.x + 6 + 70;
         RenderUtil.roundedRect(ctx, this.x + 6, fieldY, fieldX2, fieldY + 13, 2, this.hexFocused ? Theme.SELECTED : Theme.SWITCH_OFF);
         RenderUtil.roundedOutline(ctx, this.x + 6, fieldY, fieldX2, fieldY + 13, 2, this.hexFocused ? Theme.accent() : 654311423);
         String shown = this.hexFocused && System.currentTimeMillis() / 500L % 2L == 0L ? this.hexText + "_" : this.hexText;
         Fonts.draw(ctx, shown, this.x + 9, fieldY + 3, -1906960, false);
         Fonts.draw(ctx, "Hex (#AARRGGBB)", fieldX2 + 6, fieldY + 3, Theme.TEXT_DIM, false);
      }
   }

   private static void drawHue(GuiGraphicsExtractor ctx, int x1, int y, int x2) {
      int w = x2 - x1;

      for (int i = 0; i < w; i++) {
         ctx.fill(x1 + i, y, x1 + i + 1, y + 8, ColorUtil.hsbToRgb((float)i / Math.max(1, w - 1), 1.0F, 1.0F));
      }
   }

   private static void drawChecker(GuiGraphicsExtractor ctx, int x1, int y1, int x2, int y2) {
      for (int cx = x1; cx < x2; cx += 4) {
         for (int cy = y1; cy < y2; cy += 4) {
            boolean dark = ((cx - x1) / 4 + (cy - y1) / 4) % 2 == 0;
            ctx.fill(cx, cy, Math.min(cx + 4, x2), Math.min(cy + 4, y2), dark ? -11184811 : -6710887);
         }
      }
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (!this.isHovered(mouseX, mouseY)) {
         return false;
      } else if (!(mouseY < this.y + 20)) {
         if (this.expanded && button == 0) {
            for (int i = 0; i < 4; i++) {
               int sy = this.sliderY(i);
               if (mouseY >= sy - 2 && mouseY <= sy + 8 + 2) {
                  this.dragging = i;
                  this.hexFocused = false;
                  this.applySlider(mouseX);
                  return true;
               }
            }

            int fieldY = this.sliderY(4) - 1;
            this.hexFocused = RenderUtil.isHovered(mouseX, mouseY, this.x + 6, fieldY, this.x + 76, fieldY + 13);
            if (this.hexFocused) {
               this.hexText = this.setting.toHex();
            }

            return true;
         } else {
            return true;
         }
      } else {
         if (button == 0 || button == 1) {
            this.expanded = !this.expanded;
            this.hexFocused = false;
         }

         return true;
      }
   }

   @Override
   public void mouseDragged(double mouseX, double mouseY) {
      if (this.dragging >= 0) {
         this.applySlider(mouseX);
      }
   }

   @Override
   public void mouseReleased() {
      this.dragging = -1;
   }

   private void applySlider(double mouseX) {
      float value = (float)Math.max(0.0, Math.min(1.0, (mouseX - this.sliderX1()) / Math.max(1, this.sliderX2() - this.sliderX1())));
      switch (this.dragging) {
         case 0:
            this.hue = Math.min(value, 0.999F);
            break;
         case 1:
            this.saturation = value;
            break;
         case 2:
            this.brightness = value;
            break;
         case 3:
            this.alpha = Math.round(value * 255.0F);
            break;
         default:
            return;
      }

      this.setting.setHsba(this.hue, this.saturation, this.brightness, this.alpha);
      this.hexText = this.setting.toHex();
   }

   @Override
   public boolean keyPressed(int key) {
      if (!this.hexFocused) {
         return false;
      } else {
         switch (key) {
            case 256:
               this.hexFocused = false;
               this.hexText = this.setting.toHex();
               break;
            case 257:
            case 335:
               Integer parsed = ColorSetting.parseHex(this.hexText);
               if (parsed != null) {
                  this.setting.set(parsed);
               }

               this.hexFocused = false;
               this.syncFromSetting();
               break;
            case 259:
               if (!this.hexText.isEmpty()) {
                  this.hexText = this.hexText.substring(0, this.hexText.length() - 1);
               }
               break;
            default:
               if (key == 86 && (modifiers & 10) != 0) {
                  String clip = Minecraft.getInstance().keyboardHandler.getClipboard();

                  for (char c : (clip == null ? "" : clip.strip()).toCharArray()) {
                     this.charTyped(c);
                  }
               }
         }

         return true;
      }
   }

   @Override
   public boolean charTyped(char chr) {
      if (!this.hexFocused) {
         return false;
      } else {
         char c = Character.toUpperCase(chr);
         boolean valid = c >= '0' && c <= '9' || c >= 'A' && c <= 'F' || c == '#' && this.hexText.isEmpty();
         if (valid && this.hexText.length() < 9) {
            this.hexText = (this.hexText + c).toUpperCase(Locale.ROOT);
         }

         return true;
      }
   }

   @Override
   public boolean hasFocus() {
      return this.hexFocused;
   }

   @Override
   public void unfocus() {
      if (this.hexFocused) {
         Integer parsed = ColorSetting.parseHex(this.hexText);
         if (parsed != null) {
            this.setting.set(parsed);
         }

         this.hexFocused = false;
         this.syncFromSetting();
      }
   }
}
