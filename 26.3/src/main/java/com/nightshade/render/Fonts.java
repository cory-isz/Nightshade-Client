package com.nightshade.render;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.FontDescription.Resource;
import net.minecraft.resources.Identifier;

public final class Fonts {
   public static final String[] CHOICES = new String[]{"Minecraft", "Inter", "Poppins", "Rounded"};
   private static final Style ROUNDED_STYLE = Style.EMPTY.withFont(new Resource(Identifier.fromNamespaceAndPath("nightshade", "rubik")));
   private static final Style INTER_STYLE = Style.EMPTY.withFont(new Resource(Identifier.fromNamespaceAndPath("nightshade", "inter")));
   private static final Style POPPINS_STYLE = Style.EMPTY.withFont(new Resource(Identifier.fromNamespaceAndPath("nightshade", "poppins")));
   private static final int CACHE_SIZE = 512;
   private static final Map<String, Component> CACHE = new LinkedHashMap<String, Component>(512, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<String, Component> eldest) {
         return this.size() > 512;
      }
   };

   private Fonts() {
   }

   private static Font renderer() {
      return Minecraft.getInstance().font;
   }

   public static void clearCache() {
      synchronized (CACHE) {
         CACHE.clear();
      }
   }

   public static Component text(String string) {
      synchronized (CACHE) {
         Component cached = CACHE.get(string);
         if (cached == null) {
            MutableComponent literal = Component.literal(string);
            String var4 = Theme.font();

            cached = switch (var4) {
               case "Rounded" -> literal.setStyle(ROUNDED_STYLE);
               case "Inter" -> literal.setStyle(INTER_STYLE);
               case "Poppins" -> literal.setStyle(POPPINS_STYLE);
               default -> literal;
            };
            CACHE.put(string, cached);
         }

         return cached;
      }
   }

   public static int width(String string) {
      return renderer().width(text(string));
   }

   public static int height() {
      return 9;
   }

   public static int draw(GuiGraphicsExtractor context, String string, int x, int y, int color, boolean shadow) {
      if (ColorUtil.alpha(color) < 8) {
         return x;
      } else {
         Component text = text(string);
         context.text(renderer(), text, x, y, color, shadow);
         return x + renderer().width(text) + (shadow ? 1 : 0);
      }
   }

   public static void drawCentered(GuiGraphicsExtractor context, String string, int centerX, int y, int color, boolean shadow) {
      draw(context, string, centerX - width(string) / 2, y, color, shadow);
   }

   public static String trim(String string, int maxWidth) {
      if (width(string) <= maxWidth) {
         return string;
      } else {
         String ellipsis = "...";
         int ellipsisWidth = width(ellipsis);
         int end = string.length();

         while (end > 0 && width(string.substring(0, end)) + ellipsisWidth > maxWidth) {
            end--;
         }

         return string.substring(0, end) + ellipsis;
      }
   }
}
