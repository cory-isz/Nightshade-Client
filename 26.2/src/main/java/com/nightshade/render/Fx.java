package com.nightshade.render;

import com.nightshade.module.performance.MenuOptimizer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class Fx {
   private static final Identifier GLOW = Identifier.fromNamespaceAndPath("nightshade", "textures/gui/glow.png");
   private static final Identifier VIGNETTE = Identifier.fromNamespaceAndPath("nightshade", "textures/gui/vignette.png");
   private static final Identifier SHADOW = Identifier.fromNamespaceAndPath("nightshade", "textures/gui/shadow.png");
   private static final int GLOW_SIZE = 128;
   private static final int SHADOW_SIZE = 64;
   private static final int SHADOW_INSET = 14;
   private static final int SHADOW_SLICE = 24;

   private Fx() {
   }

   public static void glow(GuiGraphicsExtractor ctx, float cx, float cy, float radius, int color) {
      if (MenuOptimizer.allowGlow()) {
         if (!(radius <= 0.5F) && ColorUtil.alpha(color) != 0) {
            int size = Math.max(2, Math.round(radius * 2.0F));
            int x = Math.round(cx - size / 2.0F);
            int y = Math.round(cy - size / 2.0F);
            ctx.blit(RenderPipelines.GUI_TEXTURED, GLOW, x, y, 0.0F, 0.0F, size, size, 128, 128, 128, 128, color);
         }
      }
   }

   public static void glowSmooth(GuiGraphicsExtractor ctx, float cx, float cy, float radius, int color) {
      if (MenuOptimizer.allowGlow()) {
         if (!(radius <= 0.5F) && ColorUtil.alpha(color) != 0) {
            int size = Math.max(2, Math.round(radius * 2.0F));
            ctx.pose().pushMatrix();
            ctx.pose().translate(cx, cy);
            ctx.blit(RenderPipelines.GUI_TEXTURED, GLOW, -size / 2, -size / 2, 0.0F, 0.0F, size, size, 128, 128, 128, 128, color);
            ctx.pose().popMatrix();
         }
      }
   }

   public static void cover(
      GuiGraphicsExtractor ctx, Identifier texture, int texW, int texH, int width, int height, float overscan, float dx, float dy, int color
   ) {
      float scale = Math.max((float)width / texW, (float)height / texH) * (1.0F + overscan);
      float w = texW * scale;
      float h = texH * scale;
      ctx.pose().pushMatrix();
      ctx.pose().translate((width - w) / 2.0F + dx, (height - h) / 2.0F + dy);
      ctx.pose().scale(scale, scale);
      ctx.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0.0F, 0.0F, texW, texH, texW, texH, texW, texH, color);
      ctx.pose().popMatrix();
   }

   public static void glowRect(GuiGraphicsExtractor ctx, int x1, int y1, int x2, int y2, int color) {
      if (MenuOptimizer.allowGlow()) {
         if (x2 > x1 && y2 > y1 && ColorUtil.alpha(color) != 0) {
            ctx.blit(RenderPipelines.GUI_TEXTURED, GLOW, x1, y1, 0.0F, 0.0F, x2 - x1, y2 - y1, 128, 128, 128, 128, color);
         }
      }
   }

   public static void vignette(GuiGraphicsExtractor ctx, int width, int height, int color) {
      ctx.blit(RenderPipelines.GUI_TEXTURED, VIGNETTE, 0, 0, 0.0F, 0.0F, width, height, 320, 180, 320, 180, color);
   }

   public static void shadow(GuiGraphicsExtractor ctx, int x1, int y1, int x2, int y2, int spread, int color) {
      if (ColorUtil.alpha(color) != 0 && spread > 0) {
         int d = Math.round(spread * 24 / 14.0F);
         int ox1 = x1 - spread;
         int oy1 = y1 - spread;
         int ox2 = x2 + spread;
         int oy2 = y2 + spread;
         if (ox2 - ox1 < 2 * d || oy2 - oy1 < 2 * d) {
            d = Math.max(1, Math.min(ox2 - ox1, oy2 - oy1) / 2);
         }

         int s = 24;
         int mid = 64 - 2 * s;
         slice(ctx, ox1, oy1, d, d, 0, 0, s, s, color);
         slice(ctx, ox2 - d, oy1, d, d, 64 - s, 0, s, s, color);
         slice(ctx, ox1, oy2 - d, d, d, 0, 64 - s, s, s, color);
         slice(ctx, ox2 - d, oy2 - d, d, d, 64 - s, 64 - s, s, s, color);
         slice(ctx, ox1 + d, oy1, ox2 - ox1 - 2 * d, d, s, 0, mid, s, color);
         slice(ctx, ox1 + d, oy2 - d, ox2 - ox1 - 2 * d, d, s, 64 - s, mid, s, color);
         slice(ctx, ox1, oy1 + d, d, oy2 - oy1 - 2 * d, 0, s, s, mid, color);
         slice(ctx, ox2 - d, oy1 + d, d, oy2 - oy1 - 2 * d, 64 - s, s, s, mid, color);
         slice(ctx, ox1 + d, oy1 + d, ox2 - ox1 - 2 * d, oy2 - oy1 - 2 * d, s, s, mid, mid, color);
      }
   }

   private static void slice(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int u, int v, int uw, int vh, int color) {
      if (w > 0 && h > 0) {
         ctx.blit(RenderPipelines.GUI_TEXTURED, SHADOW, x, y, u, v, w, h, uw, vh, 64, 64, color);
      }
   }

   public static void verticalGradient(GuiGraphicsExtractor ctx, int x1, int y1, int x2, int y2, int top, int bottom) {
      ctx.fillGradient(x1, y1, x2, y2, top, bottom);
   }

   public static float clamp01(float v) {
      return v < 0.0F ? 0.0F : Math.min(1.0F, v);
   }

   public static float easeOutCubic(float t) {
      t = clamp01(t);
      float u = 1.0F - t;
      return 1.0F - u * u * u;
   }

   public static float easeOutBack(float t) {
      t = clamp01(t);
      float c1 = 1.4F;
      float c3 = c1 + 1.0F;
      float u = t - 1.0F;
      return 1.0F + c3 * u * u * u + c1 * u * u;
   }

   public static float easeInOutSine(float t) {
      return (float)(-(Math.cos(Math.PI * clamp01(t)) - 1.0) / 2.0);
   }

   public static float time() {
      return (float)(System.nanoTime() % 3600000000000L) / 1.0E9F;
   }
}
