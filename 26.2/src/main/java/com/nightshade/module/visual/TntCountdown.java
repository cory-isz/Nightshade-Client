package com.nightshade.module.visual;

import com.nightshade.event.events.HudRenderEvent;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.EffectProbe;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.phys.Vec3;

public final class TntCountdown extends Module {
   public TntCountdown() {
      super("TNT Countdown", "Shows the seconds left above lit TNT", ModuleCategory.VISUAL);
      this.listen(HudRenderEvent.class, event -> this.render(event.context(), event.tickDelta()));
   }

   private void render(GuiGraphicsExtractor ctx, float tickDelta) {
      if (mc.level != null && mc.player != null && !mc.gui.hud.isHidden()) {
         int w = ctx.guiWidth();
         int h = ctx.guiHeight();

         for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof PrimedTnt tnt && !(e.distanceToSqr(mc.player) > 4096.0)) {
               Vec3 pos = e.getPosition(tickDelta).add(0.0, 1.4, 0.0);
               Vec3 ndc = mc.gameRenderer.projectPointToScreen(pos);
               if (!(ndc.z <= 0.0) && !(ndc.z >= 1.0) && !(Math.abs(ndc.x) > 1.1) && !(Math.abs(ndc.y) > 1.1)) {
                  float seconds = Math.max(0.0F, tnt.getFuse() - tickDelta) / 20.0F;
                  String text = String.format(Locale.ROOT, "%.1f", seconds);
                  int color = seconds < 1.0F ? -41862 : (seconds < 2.0F ? -14249 : -10754917);
                  int sx = (int)((ndc.x + 1.0) / 2.0 * w);
                  int sy = (int)((1.0 - ndc.y) / 2.0 * h);
                  int tw = Fonts.width(text) + 8;
                  RenderUtil.roundedRect(ctx, sx - tw / 2, sy - 6, sx + tw / 2, sy + 6, 4, ColorUtil.withAlpha(Theme.BACKGROUND, 192));
                  Fonts.drawCentered(ctx, text, sx, sy - 4, color, false);
                  EffectProbe.hit("TNT Countdown");
               }
            }
         }
      }
   }
}
