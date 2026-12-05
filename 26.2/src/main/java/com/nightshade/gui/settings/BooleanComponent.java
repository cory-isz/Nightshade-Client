package com.nightshade.gui.settings;

import com.nightshade.gui.GuiDraw;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.render.Animation;
import com.nightshade.render.RenderUtil;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class BooleanComponent extends SettingComponent<BooleanSetting> {
   private final Animation animation;

   public BooleanComponent(BooleanSetting setting) {
      super(setting);
      this.animation = new Animation(16.0F, setting.get() ? 1.0F : 0.0F);
   }

   @Override
   public int height() {
      return 20;
   }

   @Override
   protected void draw(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      this.drawLabel(ctx);
      this.animation.setTarget(this.setting.get() ? 1.0F : 0.0F);
      int sx = this.x + this.width - 22 - 6;
      int sy = this.y + (this.height() - 11) / 2;
      GuiDraw.toggle(ctx, sx, sy, this.animation.update(), RenderUtil.isHovered(mouseX, mouseY, sx, sy, sx + 22, sy + 11));
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (button == 0 && this.isHovered(mouseX, mouseY)) {
         this.setting.toggle();
         return true;
      } else {
         return false;
      }
   }
}
