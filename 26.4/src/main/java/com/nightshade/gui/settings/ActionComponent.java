package com.nightshade.gui.settings;

import com.nightshade.module.setting.ActionSetting;
import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class ActionComponent extends SettingComponent<ActionSetting> {
   private final Animation hover = new Animation(18.0F, 0.0F);
   private int bx1;
   private int by1;
   private int bx2;
   private int by2;

   public ActionComponent(ActionSetting setting) {
      super(setting);
   }

   @Override
   public int height() {
      return 20;
   }

   @Override
   protected void draw(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      Fonts.draw(ctx, this.setting.getName(), this.x + 6, this.y + 6, -1906960, false);
      String label = this.setting.buttonLabel();
      int bw = Fonts.width(label) + 14;
      this.bx2 = this.x + this.width - 5;
      this.bx1 = this.bx2 - bw;
      this.by1 = this.y + 3;
      this.by2 = this.y + this.height() - 3;
      float p = this.hover.setTarget(RenderUtil.isHovered(mouseX, mouseY, this.bx1, this.by1, this.bx2, this.by2) ? 1.0F : 0.0F).update();
      RenderUtil.roundedRect(ctx, this.bx1, this.by1, this.bx2, this.by2, 3, ColorUtil.lerp(Theme.accent(), Theme.accentLight(), p * 0.4F));
      Fonts.drawCentered(ctx, label, (this.bx1 + this.bx2) / 2, this.by1 + (this.by2 - this.by1) / 2 - 4, -1, false);
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (button == 0 && RenderUtil.isHovered(mouseX, mouseY, this.bx1, this.by1, this.bx2, this.by2)) {
         this.setting.run();
         return true;
      } else {
         return false;
      }
   }
}
