package com.nightshade.gui.settings;

import com.nightshade.module.setting.NumberSetting;
import com.nightshade.render.Animation;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class NumberComponent extends SettingComponent<NumberSetting> {
   private final Animation fill;
   private boolean dragging;

   public NumberComponent(NumberSetting setting) {
      super(setting);
      this.fill = new Animation(20.0F, (float)setting.getFraction());
   }

   @Override
   public int height() {
      return 28;
   }

   private int trackX1() {
      return this.x + 6;
   }

   private int trackX2() {
      return this.x + this.width - 6;
   }

   @Override
   protected void draw(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      this.drawLabel(ctx);
      String value = this.setting.format();
      Fonts.draw(ctx, value, this.x + this.width - 6 - Fonts.width(value), this.y + 6, Theme.TEXT_MUTED, false);
      this.fill.setTarget((float)this.setting.getFraction());
      float fraction = this.dragging ? (float)this.setting.getFraction() : this.fill.update();
      int trackY = this.y + 19;
      int x1 = this.trackX1();
      int x2 = this.trackX2();
      RenderUtil.roundedRect(ctx, x1, trackY, x2, trackY + 3, 1, Theme.SWITCH_OFF);
      int filled = x1 + Math.round((x2 - x1) * fraction);
      RenderUtil.roundedRect(ctx, x1, trackY, Math.max(x1 + 2, filled), trackY + 3, 1, Theme.accent());
      RenderUtil.roundedRect(ctx, filled - 3, trackY - 2, filled + 3, trackY + 5, 2, this.dragging ? Theme.accentLight() : -1);
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (button == 0 && this.isHovered(mouseX, mouseY) && mouseY >= this.y + 14 && mouseY < this.y + this.height()) {
         this.dragging = true;
         this.update(mouseX);
         return true;
      } else {
         return false;
      }
   }

   @Override
   public void mouseDragged(double mouseX, double mouseY) {
      if (this.dragging) {
         this.update(mouseX);
      }
   }

   @Override
   public void mouseReleased() {
      this.dragging = false;
   }

   private void update(double mouseX) {
      this.setting.setFraction((mouseX - this.trackX1()) / Math.max(1, this.trackX2() - this.trackX1()));
   }
}
