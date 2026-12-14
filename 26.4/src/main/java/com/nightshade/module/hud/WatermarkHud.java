package com.nightshade.module.hud;

import com.nightshade.NightshadeClient;
import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.render.BrandLogo;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class WatermarkHud extends HudModule {
   private static final String TITLE = "Nightshade";
   private final BooleanSetting showVersion = this.add(new BooleanSetting("Show Version", "Show the client version", true));
   private final BooleanSetting accentLine = this.add(new BooleanSetting("Accent Line", "Draw an accent line under the watermark", true));

   public WatermarkHud() {
      super("Watermark", "Shows the Nightshade Client brand mark", ModuleCategory.HUD, 0.0, 0.0);
      this.enabledByDefault();
   }

   private String version() {
      return "v" + NightshadeClient.VERSION;
   }

   @Override
   public int getWidth() {
      int width = 14 + Fonts.width("Nightshade") + 6;
      if (this.showVersion.get()) {
         width += Fonts.width(this.version()) + 4;
      }

      return width;
   }

   @Override
   public int getHeight() {
      return Fonts.height() + 7;
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      int w = this.getWidth();
      int h = this.getHeight();
      this.drawBackground(context, w, h);
      BrandLogo.drawMark(context, 3, (h - 10) / 2, 10, Theme.accentLight());
      int x = Fonts.draw(context, "Nightshade", 15, 4, Theme.accentLight(), this.shadow());
      if (this.showVersion.get()) {
         Fonts.draw(context, this.version(), x + 3, 4, Theme.TEXT_DIM, this.shadow());
      }

      if (this.accentLine.get()) {
         RenderUtil.horizontalGradient(context, 2, h - 1, w - 2, h, Theme.accent(), 0);
      }
   }
}
