package com.nightshade.gui.settings;

import com.nightshade.module.ModuleSetting;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public abstract class SettingComponent<S extends ModuleSetting<?>> {
   public static int modifiers;
   /** 2.0: a short line under each setting saying what it does (off: only in the tooltip). */
   public static boolean explain = true;
   private static final int EXPLAIN_H = 11;
   protected final S setting;
   protected int x;
   protected int y;
   protected int width;

   protected SettingComponent(S setting) {
      this.setting = setting;
   }

   public S setting() {
      return this.setting;
   }

   public abstract int height();

   private boolean explains() {
      return explain && this.setting.getDescription() != null && !this.setting.getDescription().isEmpty();
   }

   /** The row's height including its explanation line. */
   public final int fullHeight() {
      return this.height() + (this.explains() ? EXPLAIN_H : 0);
   }

   public final void render(GuiGraphicsExtractor ctx, int x, int y, int width, int mouseX, int mouseY) {
      this.x = x;
      this.y = y;
      this.width = width;
      boolean hovered = this.isHovered(mouseX, mouseY);
      RenderUtil.roundedRect(ctx, x, y, x + width, y + this.fullHeight(), 3, hovered ? Theme.PANEL_HOVER : Theme.PANEL);
      this.draw(ctx, mouseX, mouseY);
      if (this.explains()) {
         Fonts.draw(ctx, Fonts.trim(this.setting.getDescription(), width - 12), x + 6, y + this.height() - 1, Theme.TEXT_DIM, false);
      }
   }

   protected abstract void draw(GuiGraphicsExtractor var1, int var2, int var3);

   protected void drawLabel(GuiGraphicsExtractor ctx) {
      int color = this.setting.isDefault() ? -1906960 : Theme.accentLight();
      Fonts.draw(ctx, this.setting.getName(), this.x + 6, this.y + 6, color, false);
   }

   public boolean isHovered(double mouseX, double mouseY) {
      return RenderUtil.isHovered(mouseX, mouseY, this.x, this.y, this.x + this.width, this.y + this.fullHeight());
   }

   public boolean isLabelHovered(double mouseX, double mouseY) {
      return RenderUtil.isHovered(mouseX, mouseY, this.x, this.y, this.x + 6 + Fonts.width(this.setting.getName()), this.y + 18);
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      return false;
   }

   public void mouseDragged(double mouseX, double mouseY) {
   }

   public void mouseReleased() {
   }

   public boolean keyPressed(int key) {
      return false;
   }

   public boolean charTyped(char chr) {
      return false;
   }

   public boolean hasFocus() {
      return false;
   }

   public void unfocus() {
   }
}
