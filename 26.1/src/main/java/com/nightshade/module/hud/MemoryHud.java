package com.nightshade.module.hud;

import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class MemoryHud extends HudModule {
   private final BooleanSetting showBar = this.add(new BooleanSetting("Bar", "Draw a usage bar", true));
   private final BooleanSetting showPercent = this.add(new BooleanSetting("Percent", "Show the percentage", true));
   private String text = "Memory";
   private float used;

   public MemoryHud() {
      super("Memory Usage", "Shows how much memory the game is using", ModuleCategory.HUD, 0.01, 0.22);
   }

   @Override
   protected void refresh() {
      Runtime rt = Runtime.getRuntime();
      long max = rt.maxMemory();
      long inUse = rt.totalMemory() - rt.freeMemory();
      this.used = max > 0L ? (float)inUse / (float)max : 0.0F;
      this.text = "Mem " + (inUse >> 20) + "/" + (max >> 20) + " MB" + (this.showPercent.get() ? " (" + Math.round(this.used * 100.0F) + "%)" : "");
   }

   @Override
   public int getWidth() {
      return Fonts.width(this.text) + 8;
   }

   @Override
   public int getHeight() {
      return Fonts.height() + 6 + (this.showBar.get() ? 3 : 0);
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      int w = this.getWidth();
      this.drawBackground(context, w, this.getHeight());
      int color = this.used > 0.85F ? Theme.DANGER : (this.used > 0.7F ? -14249 : this.textColor.argb());
      Fonts.draw(context, this.text, 4, 4, color, this.shadow());
      if (this.showBar.get()) {
         int y = Fonts.height() + 5;
         RenderUtil.rect(context, 4, y, w - 4, y + 2, 1610612736);
         RenderUtil.rect(context, 4, y, 4 + Math.round((w - 8) * this.used), y + 2, this.used > 0.85F ? Theme.DANGER : Theme.accent());
      }
   }
}
