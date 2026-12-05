package com.nightshade.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.nightshade.util.Log;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.Util.OS;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.glfw.GLFWImage.Buffer;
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
         List<NativeImage> images = new ArrayList<>();
         List<ByteBuffer> buffers = new ArrayList<>();

         try {
            Buffer icons = GLFWImage.malloc(WINDOW_SIZES.length);

            try {
               for (int i = 0; i < WINDOW_SIZES.length; i++) {
                  int s = WINDOW_SIZES[i];

                  try (InputStream in = BrandLogo.class.getResourceAsStream("/assets/nightshade/textures/gui/logo_" + s + ".png")) {
                     if (in == null) {
                        throw new IllegalStateException("missing logo_" + s + ".png");
                     }

                     NativeImage image = NativeImage.read(in);
                     images.add(image);
                     ByteBuffer pixels = MemoryUtil.memAlloc(image.getWidth() * image.getHeight() * 4);
                     buffers.add(pixels);

                     for (int py = 0; py < image.getHeight(); py++) {
                        for (int px = 0; px < image.getWidth(); px++) {
                           int argb = image.getPixel(px, py);
                           pixels.put((byte)(argb >> 16)).put((byte)(argb >> 8)).put((byte)argb).put((byte)(argb >>> 24));
                        }
                     }

                     pixels.flip();
                     icons.position(i);
                     icons.width(image.getWidth());
                     icons.height(image.getHeight());
                     icons.pixels(pixels);
                  }
               }

               icons.position(0);
               GLFW.glfwSetWindowIcon(mc.getWindow().handle(), icons);
            } catch (Throwable var22) {
               if (icons != null) {
                  try {
                     icons.close();
                  } catch (Throwable var19) {
                     var22.addSuppressed(var19);
                  }
               }

               throw var22;
            }

            if (icons != null) {
               icons.close();
            }
         } catch (Exception var23) {
            Log.LOGGER.warn("Could not set the Nightshade window icon", var23);
         } finally {
            buffers.forEach(MemoryUtil::memFree);
            images.forEach(NativeImage::close);
         }
      }
   }
}
