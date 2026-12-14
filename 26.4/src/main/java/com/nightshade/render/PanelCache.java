package com.nightshade.render;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import com.nightshade.render.DynamicTexture;
import net.minecraft.resources.Identifier;

public final class PanelCache {
   private static final int MAX_ENTRIES = 96;
   private static final int MAX_PIXELS = 1048576;
   private static int nextId;
   private static final LinkedHashMap<PanelCache.Key, PanelCache.Entry> CACHE = new LinkedHashMap<>(64, 0.75F, true);
   private static final LinkedHashMap<PanelCache.ShapeKey, PanelCache.Entry> SHAPES = new LinkedHashMap<>(64, 0.75F, true);

   private PanelCache() {
   }

   public static boolean draw(GuiGraphicsExtractor ctx, int x1, int y1, int x2, int y2, int color, String style) {
      int w = x2 - x1;
      int h = y2 - y1;
      if (w > 0 && h > 0) {
         Minecraft mc = Minecraft.getInstance();
         int k = Math.max(1, Math.min(8, Math.round(mc.getWindow().getGuiScale() * Math.abs(ctx.pose().m00()))));
         int shadow = "Classic".equals(style) ? 0 : 2;
         int pw = w * k;
         int ph = (h + shadow) * k;
         if ((long)pw * ph > 1048576L) {
            return false;
         } else {
            PanelCache.Key key = new PanelCache.Key(w, h, k, style, color, "Accent".equals(style) ? Theme.accent() : 0);
            PanelCache.Entry entry = CACHE.get(key);
            if (entry == null) {
               entry = create(key, pw, ph, shadow);
               CACHE.put(key, entry);
               evict(mc);
            }

            ctx.blit(
               GuiPipeline.TEXTURED, entry.id(), x1, y1, 0.0F, 0.0F, w, h + shadow, entry.pixelW(), entry.pixelH(), entry.pixelW(), entry.pixelH()
            );
            return true;
         }
      } else {
         return true;
      }
   }

   public static void shape(GuiGraphicsExtractor ctx, int x1, int y1, int x2, int y2, int radius, int color, boolean outline) {
      int w = x2 - x1;
      int h = y2 - y1;
      if (w > 0 && h > 0 && ColorUtil.alpha(color) != 0) {
         Minecraft mc = Minecraft.getInstance();
         int k = Math.max(1, Math.min(8, Math.round(mc.getWindow().getGuiScale() * Math.abs(ctx.pose().m00()))));
         int r = Math.max(0, Math.min(radius, Math.min(w, h) / 2));
         if (r == 0 && !outline) {
            ctx.fill(x1, y1, x2, y2, color);
         } else if ((long)w * h * k * k > 1048576L) {
            if (outline) {
               RenderUtil.roundedOutline(ctx, x1, y1, x2, y2, r, color);
            } else {
               RenderUtil.roundedRect(ctx, x1, y1, x2, y2, r, color);
            }
         } else {
            PanelCache.ShapeKey key = new PanelCache.ShapeKey(w, h, r, k, outline);
            PanelCache.Entry entry = SHAPES.get(key);
            if (entry == null) {
               int pw = w * k;
               int ph = h * k;
               NativeImage image = new NativeImage(pw, ph, true);

               for (int py = 0; py < ph; py++) {
                  float gy = (py + 0.5F) / k;

                  for (int px = 0; px < pw; px++) {
                     float gx = (px + 0.5F) / k;
                     float c = coverage(gx, gy, w, h, r, k);
                     if (outline) {
                        c -= coverage(gx - 1.0F, gy - 1.0F, w - 2.0F, h - 2.0F, Math.max(0.0F, r - 1.0F), k);
                     }

                     image.setPixel(px, py, Math.round(Math.max(0.0F, c) * 255.0F) << 24 | 16777215);
                  }
               }

               Identifier id = Identifier.fromNamespaceAndPath("nightshade", "hud_shape/" + nextId++);
               DynamicTexture texture = new DynamicTexture(() -> "nightshade hud shape", image);
               com.nightshade.render.DynamicTexture.register(id, texture);
               entry = new PanelCache.Entry(id, texture, pw, ph);
               SHAPES.put(key, entry);
               Iterator<Map.Entry<PanelCache.ShapeKey, PanelCache.Entry>> it = SHAPES.entrySet().iterator();

               while (SHAPES.size() > 256 && it.hasNext()) {
                  com.nightshade.render.DynamicTexture.release(it.next().getValue().id());
                  it.remove();
               }
            }

            ctx.blit(GuiPipeline.TEXTURED, entry.id(), x1, y1, 0.0F, 0.0F, w, h, entry.pixelW(), entry.pixelH(), entry.pixelW(), entry.pixelH(), color);
         }
      }
   }

   public static void clear() {
      Minecraft mc = Minecraft.getInstance();

      for (PanelCache.Entry e : CACHE.values()) {
         com.nightshade.render.DynamicTexture.release(e.id());
      }

      CACHE.clear();

      for (PanelCache.Entry e : SHAPES.values()) {
         com.nightshade.render.DynamicTexture.release(e.id());
      }

      SHAPES.clear();
   }

   private static void evict(Minecraft mc) {
      Iterator<Map.Entry<PanelCache.Key, PanelCache.Entry>> it = CACHE.entrySet().iterator();

      while (CACHE.size() > 96 && it.hasNext()) {
         PanelCache.Entry old = it.next().getValue();
         com.nightshade.render.DynamicTexture.release(old.id());
         it.remove();
      }
   }

   private static PanelCache.Entry create(PanelCache.Key key, int pw, int ph, int shadow) {
      int k = key.k();
      float w = key.w();
      float h = key.h();
      boolean classic = "Classic".equals(key.style());
      float r = classic ? Math.min(4.0F, Math.min(w, h) / 2.0F) : Math.min(5.0F, Math.min(w, h) / 2.0F);
      int body = classic ? key.color() : ColorUtil.withAlpha(key.color(), Math.min(255, ColorUtil.alpha(key.color()) + 24));
      int outline = classic ? 419430399 : 620756991;
      NativeImage image = new NativeImage(pw, ph, true);

      for (int py = 0; py < ph; py++) {
         float gy = (py + 0.5F) / k;

         for (int px = 0; px < pw; px++) {
            float gx = (px + 0.5F) / k;
            int out = 0;
            if (shadow > 0) {
               out = over(out, 939524096, coverage(gx, gy - 1.0F, w, h + 1.0F, r, k));
            }

            float inside = coverage(gx, gy, w, h, r, k);
            if (inside > 0.0F) {
               out = over(out, body, inside);
               if (!classic && h > 6.0F && w > 6.0F && gx >= 2.0F && gx < w - 2.0F && gy >= 1.0F && gy < 1.0F + (h / 2.0F - 1.0F)) {
                  float t = (gy - 1.0F) / Math.max(1.0F, h / 2.0F - 1.0F);
                  out = over(out, ColorUtil.withAlpha(16777215, Math.round(18.0F * (1.0F - t))), inside);
               }

               float ring = inside - coverage(gx - 1.0F, gy - 1.0F, w - 2.0F, h - 2.0F, Math.max(0.0F, r - 1.0F), k);
               if (ring > 0.0F) {
                  out = over(out, outline, ring);
               }

               if (key.accent() != 0 && h > 6.0F) {
                  out = over(out, key.accent(), coverage(gx, gy - 3.0F, 2.0F, h - 6.0F, 1.0F, k));
               }
            }

            image.setPixel(px, py, out);
         }
      }

      Identifier id = Identifier.fromNamespaceAndPath("nightshade", "hud_panel/" + nextId++);
      DynamicTexture texture = new DynamicTexture(() -> "nightshade hud panel", image);
      com.nightshade.render.DynamicTexture.register(id, texture);
      return new PanelCache.Entry(id, texture, pw, ph);
   }

   private static float coverage(float x, float y, float w, float h, float r, int k) {
      if (!(w <= 0.0F) && !(h <= 0.0F)) {
         float cx = Math.abs(x - w / 2.0F) - (w / 2.0F - r);
         float cy = Math.abs(y - h / 2.0F) - (h / 2.0F - r);
         float ox = Math.max(cx, 0.0F);
         float oy = Math.max(cy, 0.0F);
         float d = (float)Math.sqrt(ox * ox + oy * oy) + Math.min(Math.max(cx, cy), 0.0F) - r;
         return Math.max(0.0F, Math.min(1.0F, 0.5F - d * k));
      } else {
         return 0.0F;
      }
   }

   private static int over(int dst, int src, float cov) {
      float sa = (src >>> 24) / 255.0F * cov;
      if (sa <= 0.0F) {
         return dst;
      } else {
         float da = (dst >>> 24) / 255.0F;
         float oa = sa + da * (1.0F - sa);
         if (oa <= 0.0F) {
            return 0;
         } else {
            int r = Math.round(((src >> 16 & 0xFF) * sa + (dst >> 16 & 0xFF) * da * (1.0F - sa)) / oa);
            int g = Math.round(((src >> 8 & 0xFF) * sa + (dst >> 8 & 0xFF) * da * (1.0F - sa)) / oa);
            int b = Math.round(((src & 0xFF) * sa + (dst & 0xFF) * da * (1.0F - sa)) / oa);
            return Math.round(oa * 255.0F) << 24 | r << 16 | g << 8 | b;
         }
      }
   }

   private record Entry(Identifier id, DynamicTexture texture, int pixelW, int pixelH) {
   }

   private record Key(int w, int h, int k, String style, int color, int accent) {
   }

   private record ShapeKey(int w, int h, int r, int k, boolean outline) {
   }
}
