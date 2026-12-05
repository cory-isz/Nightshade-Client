package com.nightshade.render;

import com.nightshade.module.visual.CustomCrosshair;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiPredicate;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class CrosshairPattern {
   public static final int SIZE = 15;
   public static final int HALF = 7;
   private static final String CODE_PREFIX = "NSC1";
   private final boolean[] cells;
   public static final Map<String, CrosshairPattern> PRESETS = new LinkedHashMap<>();

   private CrosshairPattern(boolean[] cells) {
      this.cells = cells;
   }

   public static CrosshairPattern empty() {
      return new CrosshairPattern(new boolean[225]);
   }

   public CrosshairPattern copy() {
      return new CrosshairPattern((boolean[])this.cells.clone());
   }

   public boolean get(int x, int y) {
      return x >= 0 && y >= 0 && x < 15 && y < 15 && this.cells[y * 15 + x];
   }

   public void set(int x, int y, boolean on) {
      if (x >= 0 && y >= 0 && x < 15 && y < 15) {
         this.cells[y * 15 + x] = on;
      }
   }

   public boolean isEmpty() {
      for (boolean c : this.cells) {
         if (c) {
            return false;
         }
      }

      return true;
   }

   public int count() {
      int n = 0;

      for (boolean c : this.cells) {
         if (c) {
            n++;
         }
      }

      return n;
   }

   public CrosshairPattern shifted(int dx, int dy) {
      CrosshairPattern out = empty();

      for (int y = 0; y < 15; y++) {
         for (int x = 0; x < 15; x++) {
            if (this.get(x, y)) {
               out.set(x + dx, y + dy, true);
            }
         }
      }

      return out;
   }

   public CrosshairPattern inverted() {
      CrosshairPattern out = empty();

      for (int i = 0; i < this.cells.length; i++) {
         out.cells[i] = !this.cells[i];
      }

      return out;
   }

   public String toHex() {
      byte[] bytes = new byte[(this.cells.length + 7) / 8];

      for (int i = 0; i < this.cells.length; i++) {
         if (this.cells[i]) {
            bytes[i >> 3] = (byte)(bytes[i >> 3] | (byte)(128 >>> (i & 7)));
         }
      }

      StringBuilder sb = new StringBuilder(bytes.length * 2);

      for (byte b : bytes) {
         sb.append(String.format("%02x", b & 255));
      }

      return sb.toString();
   }

   public static CrosshairPattern fromHex(String hex) {
      int needed = 58;
      if (hex != null && hex.length() == needed && hex.matches("[0-9a-fA-F]+")) {
         boolean[] cells = new boolean[225];

         for (int i = 0; i < cells.length; i++) {
            int b = Integer.parseInt(hex.substring((i >> 3) * 2, (i >> 3) * 2 + 2), 16);
            cells[i] = (b & 128 >>> (i & 7)) != 0;
         }

         return new CrosshairPattern(cells);
      } else {
         return null;
      }
   }

   public String toCode(int argb, boolean outline) {
      return "NSC1-" + this.toHex() + "-" + String.format("%08X", argb) + "-" + (outline ? "1" : "0");
   }

   public static CrosshairPattern.Code parseCode(String text) {
      if (text == null) {
         return null;
      } else {
         String[] parts = text.trim().split("-");
         if (parts.length == 4 && parts[0].equalsIgnoreCase("NSC1") && parts[2].matches("[0-9a-fA-F]{8}") && parts[3].matches("[01]")) {
            CrosshairPattern pattern = fromHex(parts[1].toLowerCase(Locale.ROOT));
            return pattern == null ? null : new CrosshairPattern.Code(pattern, (int)Long.parseLong(parts[2], 16), parts[3].equals("1"));
         } else {
            return null;
         }
      }
   }

   @Override
   public boolean equals(Object o) {
      return o instanceof CrosshairPattern p && Arrays.equals(this.cells, p.cells);
   }

   @Override
   public int hashCode() {
      return Arrays.hashCode(this.cells);
   }

   private static CrosshairPattern of(BiPredicate<Integer, Integer> cell) {
      CrosshairPattern p = empty();

      for (int y = 0; y < 15; y++) {
         for (int x = 0; x < 15; x++) {
            if (cell.test(x - 7, y - 7)) {
               p.set(x, y, true);
            }
         }
      }

      return p;
   }

   private static boolean arm(int a, int b, int from, int to) {
      return a == 0 && Math.abs(b) >= from && Math.abs(b) <= to;
   }

   public static CrosshairPattern preset(String name) {
      CrosshairPattern p = PRESETS.get(name);
      return p == null ? empty() : p.copy();
   }

   public void draw(GuiGraphicsExtractor ctx, float cx, float cy, int pixel, int color, boolean outline, int outlineColor) {
      float gs = CustomCrosshair.guiScale();
      ctx.pose().pushMatrix();
      ctx.pose().translate(Math.round(cx * gs) / gs, Math.round(cy * gs) / gs);
      ctx.pose().scale(1.0F / gs, 1.0F / gs);
      int origin = -7 * pixel - pixel / 2;
      if (outline) {
         for (int y = 0; y < 15; y++) {
            for (int x = 0; x < 15; x++) {
               if (this.get(x, y)) {
                  int px = origin + x * pixel;
                  int py = origin + y * pixel;
                  RenderUtil.rect(ctx, px - 1, py - 1, px + pixel + 1, py + pixel + 1, outlineColor);
               }
            }
         }
      }

      for (int y = 0; y < 15; y++) {
         for (int xx = 0; xx < 15; xx++) {
            if (this.get(xx, y)) {
               int px = origin + xx * pixel;
               int py = origin + y * pixel;
               RenderUtil.rect(ctx, px, py, px + pixel, py + pixel, color);
            }
         }
      }

      ctx.pose().popMatrix();
   }

   static {
      PRESETS.put("Classic", of((x, y) -> arm(x, y, 0, 4) || arm(y, x, 0, 4)));
      PRESETS.put("Gap Cross", of((x, y) -> arm(x, y, 2, 5) || arm(y, x, 2, 5)));
      PRESETS.put("Cross + Dot", of((x, y) -> arm(x, y, 2, 5) || arm(y, x, 2, 5) || x == 0 && y == 0));
      PRESETS.put("Dot", of((x, y) -> x == 0 && y == 0));
      PRESETS.put("Big Dot", of((x, y) -> Math.abs(x) <= 1 && Math.abs(y) <= 1 && (Math.abs(x) != 1 || Math.abs(y) != 1)));
      PRESETS.put("Circle", of((x, y) -> {
         double d = Math.sqrt(x * x + y * y);
         return Math.abs(d - 4.0) < 0.55 || x == 0 && y == 0;
      }));
      PRESETS.put("T-Shape", of((x, y) -> x == 0 && y >= 2 && y <= 5 || arm(y, x, 2, 5)));
      PRESETS.put("X", of((x, y) -> Math.abs(x) == Math.abs(y) && Math.abs(x) >= 2 && Math.abs(x) <= 4));
      PRESETS.put("Square", of((x, y) -> Math.max(Math.abs(x), Math.abs(y)) == 4));
      PRESETS.put(
         "Brackets", of((x, y) -> Math.abs(x) == 4 && Math.abs(y) <= 4 && Math.abs(y) >= 2 || Math.abs(y) == 4 && Math.abs(x) <= 4 && Math.abs(x) >= 3)
      );
      PRESETS.put("Chevron", of((x, y) -> y >= 1 && y <= 4 && Math.abs(x) == y));
      PRESETS.put("Diamond", of((x, y) -> Math.abs(x) + Math.abs(y) == 4 || x == 0 && y == 0));
   }

   public record Code(CrosshairPattern pattern, int argb, boolean outline) {
   }
}
