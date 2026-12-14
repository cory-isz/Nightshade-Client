package com.nightshade.gui;

import com.nightshade.module.performance.MenuOptimizer;
import com.nightshade.render.Fx;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterExtract;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.BeforeExtract;
import net.minecraft.client.gui.screens.Screen;

public final class ScreenTransitions {
   private static final float DURATION = 0.2F;
   private static final Map<Screen, Long> OPENED = new WeakHashMap<>();

   private ScreenTransitions() {
   }

   private static float progress(Screen screen) {
      Long t = OPENED.get(screen);
      return t == null || com.nightshade.render.Theme.reduceMotion() ? 1.0F : Math.min(1.0F, (float)(System.nanoTime() - t) / 1.0E9F / 0.2F);
   }

   public static void register() {
      ScreenEvents.AFTER_INIT.register((AfterInit)(client, screen, w, h) -> {
         if (screen instanceof NsScreen && !OPENED.containsKey(screen)) {
            OPENED.put(screen, System.nanoTime());
            ScreenEvents.beforeExtract(screen).register((BeforeExtract)(s, ctx) -> {
               int mx = ctx.mouseX();
               int my = ctx.mouseY();
               float d = ctx.partialTicks();
               float p = progress(s);
               ctx.pose().pushMatrix();
               if (p < 1.0F && MenuOptimizer.allowTransitions()) {
                  float zoom = 1.0F + 0.025F * (1.0F - Fx.easeOutCubic(p));
                  float cx = s.width / 2.0F;
                  float cy = s.height / 2.0F;
                  ctx.pose().translate(cx, cy);
                  ctx.pose().scale(zoom, zoom);
                  ctx.pose().translate(-cx, -cy);
               }
            });
            ScreenEvents.afterExtract(screen).register((AfterExtract)(s, ctx) -> {
               int mx = ctx.mouseX();
               int my = ctx.mouseY();
               float d = ctx.partialTicks();
               ctx.pose().popMatrix();
               float p = progress(s);
               if (p < 1.0F && MenuOptimizer.allowTransitions()) {
                  int alpha = Math.round(144.0F * (1.0F - Fx.easeOutCubic(p)));
                  ctx.fill(0, 0, s.width, s.height, alpha << 24 | 328204);
               }
            });
         }
      });
   }
}
