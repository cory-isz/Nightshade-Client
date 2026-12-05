package com.nightshade.module.hud;

import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;

public final class CompassHud extends HudModule {
   private static final String[] MARKS = new String[]{"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
   private final NumberSetting widthSetting = this.add(new NumberSetting("Width", "Width of the compass strip", 160.0, 80.0, 300.0, 10.0, "px"));
   private final BooleanSetting showDegrees = this.add(new BooleanSetting("Degrees", "Show the exact heading", true));

   public CompassHud() {
      super("Compass", "A compass strip showing which way you face", ModuleCategory.HUD, 0.5, 0.0);
   }

   @Override
   public int getWidth() {
      return this.widthSetting.intValue();
   }

   @Override
   public int getHeight() {
      return this.showDegrees.get() ? 28 : 18;
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      int w = this.getWidth();
      this.drawBackground(context, w, this.getHeight());
      float yaw = mc.player == null ? 0.0F : Mth.wrapDegrees(mc.player.getViewYRot(tickDelta));
      float pixelsPerDegree = w / 180.0F;
      context.enableScissor(0, 0, w, 18);

      for (int i = 0; i < 8; i++) {
         float angle = i * 45.0F;
         float delta = Mth.wrapDegrees(angle - yaw);
         if (!(Math.abs(delta) > 95.0F)) {
            int x = Math.round(w / 2.0F + delta * pixelsPerDegree);
            boolean cardinal = i % 2 == 0;
            int color = MARKS[i].equals("N") ? -41862 : (cardinal ? this.textColor.argb() : Theme.TEXT_MUTED);
            float fade = 1.0F - Math.min(1.0F, Math.abs(delta) / 95.0F) * 0.7F;
            Fonts.drawCentered(context, MARKS[i], x, 5, ColorUtil.fade(color, fade), this.shadow());
         }
      }

      for (int degree = 0; degree < 360; degree += 15) {
         if (degree % 45 != 0) {
            float delta = Mth.wrapDegrees(degree - yaw);
            if (Math.abs(delta) <= 90.0F) {
               int x = Math.round(w / 2.0F + delta * pixelsPerDegree);
               RenderUtil.rect(context, x, 14, x + 1, 17, Theme.TEXT_DIM);
            }
         }
      }

      context.disableScissor();
      RenderUtil.rect(context, w / 2, 0, w / 2 + 1, 18, Theme.accent());
      if (this.showDegrees.get()) {
         float heading = (yaw + 180.0F) % 360.0F;
         Fonts.drawCentered(context, Math.round(heading) % 360 + "°", w / 2, 18, Theme.accentLight(), this.shadow());
      }
   }
}
