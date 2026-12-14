package com.nightshade.gui.settings;

import com.nightshade.gui.GuiDraw;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class ModeComponent extends SettingComponent<ModeSetting> {
   public ModeComponent(ModeSetting setting) {
      super(setting);
   }

   @Override
   public int height() {
      return 20;
   }

   @Override
   protected void draw(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      this.drawLabel(ctx);
      String label = "< " + this.setting.get() + " >";
      int w = GuiDraw.pillWidth(label);
      int px = this.x + this.width - w - 5;
      GuiDraw.pill(ctx, px, this.y + 3, label, 14, RenderUtil.isHovered(mouseX, mouseY, px, this.y + 3, px + w, this.y + 17), -1906960, Theme.SELECTED);
   }

   @Override
   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      if (!this.isHovered(mouseX, mouseY)) {
         return false;
      } else if (button == 0) {
         this.setting.cycle(1);
         return true;
      } else if (button == 1) {
         this.setting.cycle(-1);
         return true;
      } else {
         return false;
      }
   }
}
