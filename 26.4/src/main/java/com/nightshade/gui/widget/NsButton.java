package com.nightshade.gui.widget;

import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class NsButton {
   private String label;
   private NsButton.Style style;
   private final Runnable action;
   private final Animation hover = new Animation(18.0F, 0.0F);
   private boolean enabled = true;
   private int x;
   private int y;
   private int w;
   private int h;

   public NsButton(String label, NsButton.Style style, Runnable action) {
      this.label = label;
      this.style = style;
      this.action = action;
   }

   public NsButton label(String label) {
      this.label = label;
      return this;
   }

   public String label() {
      return this.label;
   }

   public NsButton style(NsButton.Style style) {
      this.style = style;
      return this;
   }

   public NsButton enabled(boolean enabled) {
      this.enabled = enabled;
      return this;
   }

   public boolean enabled() {
      return this.enabled;
   }

   public int preferredWidth() {
      return Fonts.width(this.label) + 16;
   }

   public void render(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int mouseX, int mouseY) {
      this.x = x;
      this.y = y;
      this.w = w;
      this.h = h;
      boolean hovered = this.enabled && this.isHovered(mouseX, mouseY);
      float p = this.hover.setTarget(hovered ? 1.0F : 0.0F).update();
      int fill;
      int border;
      int text;
      switch (this.style) {
         case PRIMARY:
            fill = ColorUtil.lerp(Theme.accent(), Theme.accentLight(), p * 0.35F);
            border = ColorUtil.withAlpha(-1, 48 + (int)(48.0F * p));
            text = -1;
            break;
         case SECONDARY:
         default:
            fill = ColorUtil.lerp(Theme.PANEL, Theme.PANEL_HOVER, p);
            border = ColorUtil.lerp(654311423, 1090519039, p);
            text = -1906960;
            break;
         case DANGER:
            fill = ColorUtil.lerp(-12970458, -10871244, p);
            border = ColorUtil.withAlpha(-41862, 128 + (int)(80.0F * p));
            text = -25938;
            break;
         case GHOST:
            fill = ColorUtil.fade(Theme.PANEL_HOVER, p);
            border = ColorUtil.fade(654311423, p);
            text = ColorUtil.lerp(Theme.TEXT_MUTED, -1906960, p);
      }

      if (!this.enabled) {
         fill = ColorUtil.fade(fill, 0.5F);
         text = Theme.TEXT_DIM;
      }

      RenderUtil.roundedRect(ctx, x, y, x + w, y + h, 4, fill);
      RenderUtil.roundedOutline(ctx, x, y, x + w, y + h, 4, border);
      String shown = Fonts.trim(this.label, w - 8);
      Fonts.drawCentered(ctx, shown, x + w / 2, y + (h - Fonts.height()) / 2 + 1, text, false);
   }

   public boolean isHovered(double mouseX, double mouseY) {
      return RenderUtil.isHovered(mouseX, mouseY, this.x, this.y, this.x + this.w, this.y + this.h);
   }

   public int[] center() {
      return new int[]{this.x + this.w / 2, this.y + this.h / 2};
   }

   public boolean click(double mouseX, double mouseY, int button) {
      if (button == 0 && this.enabled && this.w > 0 && this.isHovered(mouseX, mouseY)) {
         this.action.run();
         return true;
      } else {
         return false;
      }
   }

   public static enum Style {
      PRIMARY,
      SECONDARY,
      DANGER,
      GHOST;
   }
}
