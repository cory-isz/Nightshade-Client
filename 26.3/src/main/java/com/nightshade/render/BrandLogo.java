package com.nightshade.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.nightshade.util.Log;
import java.io.InputStream;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.Util.OS;
import org.lwjgl.sdl.SDLError;
import org.lwjgl.sdl.SDLPixels;
import org.lwjgl.sdl.SDLSurface;
import org.lwjgl.sdl.SDLVideo;
import org.lwjgl.sdl.SDL_Surface;
import org.lwjgl.system.MemoryUtil;

public final class BrandLogo {
   private static final int[] SIZES = new int[]{16, 32, 48, 64, 128, 256};
   private static final int[] WINDOW_SIZES = new int[]{16, 32, 48, 128, 256};

   private BrandLogo() {
   }

   private static Identifier texture(int size) {
      return Identifier.fromNamespaceAndPath("nightshade", "textures/gui/logo_" + size + ".png");
   }

   public static void draw(GuiGraphicsExtractor ctx, int x, int y, int size) {
      draw(ctx, x, y, size, -1);
   }

   public static void draw(GuiGraphicsExtractor ctx, int x, int y, int size, int color) {
      Minecraft mc = Minecraft.getInstance();
      double pixels = size * mc.getWindow().getGuiScale();
      pixels *= Math.max((double)Math.abs(ctx.pose().m00()), 0.001);
      int pick = SIZES[SIZES.length - 1];

      for (int s : SIZES) {
         if (s >= pixels) {
            pick = s;
            break;
         }
      }

      ctx.blit(RenderPipelines.GUI_TEXTURED, texture(pick), x, y, 0.0F, 0.0F, size, size, pick, pick, pick, pick, color);
   }

   public static void drawMark(GuiGraphicsExtractor ctx, int x, int y, int size, int color) {
      Minecraft mc = Minecraft.getInstance();
      double pixels = size * mc.getWindow().getGuiScale() * Math.max((double)Math.abs(ctx.pose().m00()), 0.001);
      int pick = SIZES[SIZES.length - 1];

      for (int s : SIZES) {
         if (s >= pixels) {
            pick = s;
            break;
         }
      }

      ctx.blit(
         RenderPipelines.GUI_TEXTURED,
         Identifier.fromNamespaceAndPath("nightshade", "textures/gui/logo_mark_" + pick + ".png"),
         x,
         y,
         0.0F,
         0.0F,
         size,
         size,
         pick,
         pick,
         pick,
         pick,
         color
      );
   }

   public static void applyWindowIcon(Minecraft mc) {
      if (Util.getPlatform() != OS.OSX) {
         ByteBuffer pixels = null;
         SDL_Surface surface = null;

         try (InputStream in = BrandLogo.class.getResourceAsStream("/assets/nightshade/textures/gui/logo_256.png")) {
            if (in == null) {
               throw new IllegalStateException("missing logo_256.png");
            }

            NativeImage image = NativeImage.read(in);

            try {
               int w = image.getWidth();
               int h = image.getHeight();
               pixels = MemoryUtil.memAlloc(w * h * 4);

               for (int py = 0; py < h; py++) {
                  for (int px = 0; px < w; px++) {
                     int argb = image.getPixel(px, py);
                     pixels.put((byte)(argb >> 16)).put((byte)(argb >> 8)).put((byte)argb).put((byte)(argb >>> 24));
                  }
               }

               pixels.flip();
               surface = SDLSurface.SDL_CreateSurfaceFrom(w, h, SDLPixels.SDL_PIXELFORMAT_RGBA32, pixels, w * 4);
               if (surface == null || !SDLVideo.SDL_SetWindowIcon(mc.getWindow().handle(), surface)) {
                  Log.LOGGER.warn("SDL refused the Nightshade window icon: {}", SDLError.SDL_GetError());
               }
            } catch (Throwable var19) {
               if (image != null) {
                  try {
                     image.close();
                  } catch (Throwable var18) {
                     var19.addSuppressed(var18);
                  }
               }

               throw var19;
            }

            if (image != null) {
               image.close();
            }
         } catch (Exception var21) {
            Log.LOGGER.warn("Could not set the Nightshade window icon", var21);
         } finally {
            if (surface != null) {
               SDLSurface.SDL_DestroySurface(surface);
            }

            if (pixels != null) {
               MemoryUtil.memFree(pixels);
            }
         }
      }
   }
}
