package com.nightshade.module.hud;

import com.nightshade.mods.SpikeWatch;
import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.render.Fonts;
import com.nightshade.render.Theme;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** How long each recent frame took: stutters show up here even when the FPS number looks fine. */
public final class FrameTimeHud extends HudModule {
   private static final int W = SpikeWatch.GRAPH;
   private static final int H = 30;
   private static final float TOP_MS = 50.0F;
   private final BooleanSetting showSpike = this.add(new BooleanSetting("Last Spike", "Show what caused the last lag spike", true));
   private final float[] ms = new float[W];

   public FrameTimeHud() {
      super("Frame Time Graph", "A graph of recent frame times that shows stutters the FPS counter hides", ModuleCategory.HUD, 0.01, 0.3);
   }

   @Override
   public int getWidth() {
      return W + 8;
   }

   @Override
   public int getHeight() {
      return H + 8 + Fonts.height() + (this.showSpike.get() ? Fonts.height() + 2 : 0);
   }

   private int y(float v) {
      return 4 + H - Math.round(Math.min(v, TOP_MS) / TOP_MS * H);
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor ctx, float tickDelta, boolean preview) {
      this.drawBackground(ctx, this.getWidth(), this.getHeight());
      SpikeWatch.recent(this.ms);
      ctx.fill(4, 4, 4 + W, 4 + H, 805306368);
      ctx.fill(4, this.y(16.7F), 4 + W, this.y(16.7F) + 1, 822083583); // 60 fps
      ctx.fill(4, this.y(33.3F), 4 + W, this.y(33.3F) + 1, 838860800); // 30 fps
      float sum = 0.0F;
      float worst = 0.0F;
      int n = 0;

      for (int i = 0; i < W; i++) {
         float v = preview && this.ms[i] <= 0.0F ? 8.0F + (i * 37 % 11) + (i % 40 == 0 ? 60 : 0) : this.ms[i];
         if (v > 0.0F) {
            sum += v;
            n++;
            worst = Math.max(worst, v);
            int c = v <= 16.7F ? com.nightshade.render.ColorUtil.withAlpha(Theme.SUCCESS, 192) : (v <= 33.4F ? -1056978857 : com.nightshade.render.ColorUtil.withAlpha(Theme.DANGER, 208));
            ctx.fill(4 + i, this.y(v), 5 + i, 4 + H, c);
         }
      }

      int ty = H + 7;
      String line = n == 0 ? "No frames yet" : String.format(Locale.ROOT, "avg %.1f ms   worst %.0f ms", sum / n, worst);
      Fonts.draw(ctx, line, 4, ty, this.textColor.argb(), this.shadow());
      if (this.showSpike.get()) {
         SpikeWatch.Spike s = SpikeWatch.last();
         String t = s == null || System.currentTimeMillis() - s.at() > 120000L
            ? "No lag spikes lately"
            : Math.round(s.ms()) + " ms spike: " + s.cause();
         Fonts.draw(ctx, Fonts.trim(t, W), 4, ty + Fonts.height() + 2, Theme.TEXT_DIM, this.shadow());
      }
   }
}
