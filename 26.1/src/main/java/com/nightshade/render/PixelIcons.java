package com.nightshade.render;

import com.nightshade.module.ModuleCategory;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class PixelIcons {
   private static final String[] HUD = new String[]{"#######", "#.....#", "#.##..#", "#.....#", "#..####", "#.....#", "#######"};
   private static final String[] VISUAL = new String[]{".......", "..###..", ".#...#.", "#..#..#", ".#...#.", "..###..", "......."};
   private static final String[] PERFORMANCE = new String[]{"....##.", "...##..", "..##...", ".######", "...##..", "..##...", ".##...."};
   private static final String[] UTILITY = new String[]{".##..##", ".#...#.", ".#####.", "..###..", "..###..", "..###..", "...#..."};
   private static final String[] INTERFACE = new String[]{"#######", "#.#...#", "#######", "#.#...#", "#.#.#.#", "#.#...#", "#######"};
   private static final String[] PVP = new String[]{"#.....#", ".#...#.", "..#.#..", "...#...", "..#.#..", "##...##", "##...##"};
   private static final String[] FLOWER = new String[]{"...##...", "..####..", "##.##.##", "###oo###", ".##oo##.", "..#..#..", ".##..##.", ".#....#."};
   private static final String[] SEARCH = new String[]{".###...", "#...#..", "#...#..", "#...#..", ".###...", "....##.", ".....##"};
   public static final String[] MENU_SINGLEPLAYER = new String[]{
      "....oo...", "..oooooo.", "oooooooo+", "#ooooo++#", "###oo+###", "####+####", "####+####", ".###+###.", "...#+#..."
   };
   public static final String[] MENU_MULTIPLAYER = new String[]{
      "..##.....", ".####.oo.", ".####oooo", "..##.oooo", ".....oo..", "####.....", "####oooo.", "####oooo.", "....oooo."
   };
   public static final String[] MENU_REALMS = new String[]{
      "#.#.#.#.#", "#########", ".#######.", ".##ooo##.", ".#o###o#.", ".#o#.#o#.", ".###.###.", ".###.###.", "#########"
   };
   public static final String[] MENU_MODS = new String[]{
      "...##....", "..####...", "####o####", "#oooooo##", "##ooooo#.", "#oooooo##", "####o####", "..####...", "...##...."
   };
   public static final String[] MENU_ACCOUNTS = new String[]{
      "...###...", "..#####..", "..#####..", "..#####..", "...###...", ".........", ".ooooooo.", "ooooooooo", "ooooooooo"
   };
   public static final String[] MENU_SETTINGS = new String[]{
      "....#....", ".#.###.#.", "..#####..", ".###o###.", "###ooo###", ".###o###.", "..#####..", ".#.###.#.", "....#...."
   };
   public static final String[] MENU_OPTIONS = new String[]{
      "..o......", "#####.###", "..o......", ".........", "......o..", "###.#####", "......o..", ".........", "####o####"
   };
   public static final String[] MENU_QUIT = new String[]{
      "....#....", ".#..#..#.", "#...#...#", "#.......#", "#.......#", "#.......#", ".#.....#.", "..#####..", "........."
   };
   public static final String[] MENU_PLAY = new String[]{
      ".#.......", ".##......", ".###.....", ".####....", ".#####...", ".####....", ".###.....", ".##......", ".#......."
   };
   public static final String[] ICON_VIDEO = new String[]{
      "#########", "#ooooooo#", "#ooooooo#", "#ooooooo#", "#ooooooo#", "#########", "....#....", "..#####..", "........."
   };
   public static final String[] ICON_CONTROLS = new String[]{
      "#########", "#.#.#.#.#", "#########", "#.#.#.#.#", "#########", "#.#ooo#.#", "#########", ".........", "........."
   };
   public static final String[] ICON_SOUND = new String[]{
      "....#....", "...##..o.", "..###.o..", "####..o.o", "####..o.o", "####..o.o", "..###.o..", "...##..o.", "....#...."
   };
   public static final String[] ICON_LANGUAGE = new String[]{
      "..#####..", ".#.#.#.#.", "#..#.#..#", "#########", "#..#.#..#", "#########", "#..#.#..#", ".#.#.#.#.", "..#####.."
   };
   public static final String[] ICON_CHAT = new String[]{
      "#########", "#.......#", "#.o.o.o.#", "#.......#", "#########", "..##.....", ".##......", "##.......", "........."
   };
   public static final String[] ICON_EYE = new String[]{
      ".........", "...###...", ".##...##.", "#..ooo..#", "#..ooo..#", ".##...##.", "...###...", ".........", "........."
   };
   public static final String[] ICON_STATS = new String[]{
      ".......o.", ".......o.", "....o..o.", "....o..o.", ".o..o..o.", ".o..o..o.", ".o..o..o.", "#########", "........."
   };
   public static final String[] ICON_TELEMETRY = new String[]{
      "..#####..", ".#.....#.", "#...o...#", "#..ooo..#", "#.o.o.o.#", ".###o###.", "....o....", "....o....", "........."
   };
   public static final String[] ICON_TROPHY = new String[]{
      "#.#####.#", "#.#ooo#.#", ".##ooo##.", "..#ooo#..", "...###...", "....#....", "....#....", "..#####..", "........."
   };
   public static final String[] ICON_LAN = new String[]{
      ".o.....o.", "o..ooo..o", "o.o...o.o", "o.o.#.o.o", "o..o#o..o", ".o..#..o.", "....#....", "....#....", "..#####.."
   };
   public static final String[] ICON_STAR = new String[]{
      "....o....", "....o....", "...ooo...", "ooooooooo", ".ooooooo.", "..ooooo..", "..oo.oo..", ".oo...oo.", "........."
   };
   public static final String[] ICON_HUD = new String[]{
      "#########", "#oo...oo#", "#oo...oo#", "#.......#", "#.......#", "#.......#", "#ooo.ooo#", "#########", "........."
   };
   public static final String[] ICON_ONLINE = new String[]{
      "..#####..", ".#..o..#.", "#..ooo..#", "#.ooooo.#", "#..ooo..#", "#...o...#", ".#.....#.", "..#####..", "........."
   };
   public static final String[] ICON_SKIN = new String[]{
      "..#####..", "..#o#o#..", "..#####..", "...###...", ".#######.", "#.#####.#", "#.#####.#", "..##.##..", "..##.##.."
   };

   private PixelIcons() {
   }

   public static void category(GuiGraphicsExtractor ctx, ModuleCategory category, int x, int y, int color) {
      draw(ctx, switch (category) {
         case HUD -> HUD;
         case VISUAL -> VISUAL;
         case PERFORMANCE -> PERFORMANCE;
         case UTILITY -> UTILITY;
         case INTERFACE -> INTERFACE;
         case PVP -> PVP;
      }, x, y, color, color);
   }

   public static void flower(GuiGraphicsExtractor ctx, int x, int y, int petal, int center) {
      draw(ctx, FLOWER, x, y, petal, center);
   }

   public static void search(GuiGraphicsExtractor ctx, int x, int y, int color) {
      draw(ctx, SEARCH, x, y, color, color);
   }

   public static void menu(GuiGraphicsExtractor ctx, String[] rows, int x, int y, int scale, int color, int accent) {
      for (int row = 0; row < rows.length; row++) {
         String line = rows[row];
         int col = 0;

         while (col < line.length()) {
            char c = line.charAt(col);
            if (c != '#' && c != 'o' && c != '+') {
               col++;
            } else {
               int end = col + 1;

               while (end < line.length() && line.charAt(end) == c) {
                  end++;
               }

               int py = y + row * scale;
               int fill = c == '#' ? color : (c == 'o' ? accent : ColorUtil.lerp(color, -16777216, 0.35F));
               ctx.fill(x + col * scale, py, x + end * scale, py + scale, fill);
               col = end;
            }
         }
      }
   }

   private static void draw(GuiGraphicsExtractor ctx, String[] rows, int x, int y, int color, int alt) {
      for (int row = 0; row < rows.length; row++) {
         String line = rows[row];
         int col = 0;

         while (col < line.length()) {
            char c = line.charAt(col);
            int end = col + 1;

            while (end < line.length() && line.charAt(end) == c) {
               end++;
            }

            if (c == '#' || c == 'o') {
               ctx.fill(x + col, y + row, x + end, y + row + 1, c == '#' ? color : alt);
            }

            col = end;
         }
      }
   }
}
