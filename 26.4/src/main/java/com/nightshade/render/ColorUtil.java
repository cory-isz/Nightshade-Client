package com.nightshade.render;

public final class ColorUtil {
   private ColorUtil() {
   }

   public static int alpha(int argb) {
      return argb >>> 24 & 0xFF;
   }

   public static int red(int argb) {
      return argb >> 16 & 0xFF;
   }

   public static int green(int argb) {
      return argb >> 8 & 0xFF;
   }

   public static int blue(int argb) {
      return argb & 0xFF;
   }

   public static int argb(int a, int r, int g, int b) {
      return clamp(a) << 24 | clamp(r) << 16 | clamp(g) << 8 | clamp(b);
   }

   public static int withAlpha(int argb, int alpha) {
      return clamp(alpha) << 24 | argb & 16777215;
   }

   public static int fade(int argb, float factor) {
      return withAlpha(argb, Math.round(alpha(argb) * Math.max(0.0F, Math.min(1.0F, factor))));
   }

   public static int lerp(int from, int to, float t) {
      float f = Math.max(0.0F, Math.min(1.0F, t));
      return argb(
         Math.round(alpha(from) + (alpha(to) - alpha(from)) * f),
         Math.round(red(from) + (red(to) - red(from)) * f),
         Math.round(green(from) + (green(to) - green(from)) * f),
         Math.round(blue(from) + (blue(to) - blue(from)) * f)
      );
   }

   private static int clamp(int v) {
      return Math.max(0, Math.min(255, v));
   }

   public static float[] rgbToHsb(int r, int g, int b, float[] out) {
      int max = Math.max(r, Math.max(g, b));
      int min = Math.min(r, Math.min(g, b));
      float brightness = max / 255.0F;
      float saturation = max == 0 ? 0.0F : (float)(max - min) / max;
      float hue;
      if (saturation == 0.0F) {
         hue = 0.0F;
      } else {
         float delta = max - min;
         float rc = (max - r) / delta;
         float gc = (max - g) / delta;
         float bc = (max - b) / delta;
         if (r == max) {
            hue = bc - gc;
         } else if (g == max) {
            hue = 2.0F + rc - bc;
         } else {
            hue = 4.0F + gc - rc;
         }

         hue /= 6.0F;
         if (hue < 0.0F) {
            hue++;
         }
      }

      if (out == null) {
         out = new float[3];
      }

      out[0] = hue;
      out[1] = saturation;
      out[2] = brightness;
      return out;
   }

   public static int hsbToRgb(float hue, float saturation, float brightness) {
      int r = 0;
      int g = 0;
      int b = 0;
      if (saturation == 0.0F) {
         r = g = b = Math.round(brightness * 255.0F);
      } else {
         float h = (hue - (float)Math.floor(hue)) * 6.0F;
         float f = h - (float)Math.floor(h);
         float p = brightness * (1.0F - saturation);
         float q = brightness * (1.0F - saturation * f);
         float t = brightness * (1.0F - saturation * (1.0F - f));
         switch ((int)h) {
            case 0:
               r = Math.round(brightness * 255.0F);
               g = Math.round(t * 255.0F);
               b = Math.round(p * 255.0F);
               break;
            case 1:
               r = Math.round(q * 255.0F);
               g = Math.round(brightness * 255.0F);
               b = Math.round(p * 255.0F);
               break;
            case 2:
               r = Math.round(p * 255.0F);
               g = Math.round(brightness * 255.0F);
               b = Math.round(t * 255.0F);
               break;
            case 3:
               r = Math.round(p * 255.0F);
               g = Math.round(q * 255.0F);
               b = Math.round(brightness * 255.0F);
               break;
            case 4:
               r = Math.round(t * 255.0F);
               g = Math.round(p * 255.0F);
               b = Math.round(brightness * 255.0F);
               break;
            default:
               r = Math.round(brightness * 255.0F);
               g = Math.round(p * 255.0F);
               b = Math.round(q * 255.0F);
         }
      }

      return 0xFF000000 | r << 16 | g << 8 | b;
   }
}
