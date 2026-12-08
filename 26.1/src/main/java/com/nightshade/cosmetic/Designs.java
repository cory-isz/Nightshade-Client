package com.nightshade.cosmetic;

public final class Designs {
   private Designs() {
   }

   static int[][] merge(int[][] a, int[][] b) {
      int h = Math.max(a.length == 0 ? 0 : a[0].length, b.length == 0 ? 0 : b[0].length);
      int[][] out = new int[a.length + b.length][h];

      for (int x = 0; x < a.length; x++) {
         System.arraycopy(a[x], 0, out[x], 0, a[x].length);
      }

      for (int x = 0; x < b.length; x++) {
         System.arraycopy(b[x], 0, out[a.length + x], 0, b[x].length);
      }

      return out;
   }

   private static int hash(int x, int y, int seed) {
      int h = x * 73856093 ^ y * 19349663 ^ seed * 83492791;
      h ^= h >>> 13;
      h *= 1540483477;
      return (h ^ h >>> 15) & 2147483647;
   }

   private static int shade(int c, float f) {
      int r = Math.min(255, Math.round((c >> 16 & 0xFF) * f));
      int g = Math.min(255, Math.round((c >> 8 & 0xFF) * f));
      int b = Math.min(255, Math.round((c & 0xFF) * f));
      return 0xFF000000 | r << 16 | g << 8 | b;
   }

   private static int mix(int a, int b, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int r = Math.round((a >> 16 & 0xFF) + ((b >> 16 & 0xFF) - (a >> 16 & 0xFF)) * t);
      int g = Math.round((a >> 8 & 0xFF) + ((b >> 8 & 0xFF) - (a >> 8 & 0xFF)) * t);
      int bl = Math.round((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
      return 0xFF000000 | r << 16 | g << 8 | bl;
   }

   public static Designs.Wing feather(int outline, int main, int light, int tip, int sparkle, int seed, int w, int h) {
      VoxelModel.Grid g = new VoxelModel.Grid(w, h);
      VoxelModel.Grid glow = sparkle == 0 ? null : new VoxelModel.Grid(w, h);
      int peak = Math.round(w * 0.3F);

      for (int x = 0; x < w; x++) {
         int top = x < peak ? 6 - Math.round(5.0F * x / peak) : 1 + Math.round(4.0F * (x - peak) / (w - peak));
         double t = Math.min(1.0, x / (w * 0.72));
         int len = (int)Math.round(6.0 + (h - 9) * Math.sin((Math.PI / 2) * t));
         if (x > w * 0.86) {
            len -= (int)Math.round((x - w * 0.86) * 2.2);
         }

         int k = x % 3;
         int bottom = top + len - (k == 0 ? 2 : (k == 2 ? 1 : 0));

         for (int y = top; y <= Math.min(h - 1, bottom); y++) {
            int rr = y - top;
            int c;
            if (rr == 0) {
               c = outline;
            } else if (rr < 3) {
               c = light;
            } else if (bottom - y < 3) {
               c = mix(main, tip, (3 - (bottom - y)) / 3.0F);
            } else if (k == 0 && rr > 4) {
               c = shade(main, 0.72F);
            } else {
               c = mix(light, main, Math.min(1.0F, (rr - 3) / 4.0F));
            }

            g.set(x, y, c);
            if (rr < 3) {
               g.thick(x, y, 2);
            }

            if (glow != null && rr > 3 && bottom - y > 1 && hash(x, y, seed) % 23 == 0) {
               glow.set(x, y, sparkle);
            }
         }
      }

      g.outline(outline);
      return new Designs.Wing(g, glow, Math.round(w * 0.45F), 4, 1, 0.85F);
   }

   public static Designs.Wing seraph() {
      int gold = -1522584;
      int white = -461592;
      int cream = -1450042;
      int edge = -6522310;
      Designs.Wing back = feather(edge, white, -1, gold, -3408, 7, 28, 22);
      VoxelModel.Grid front = new VoxelModel.Grid(28, 22);

      for (int x = 0; x < 22; x++) {
         int top = x < 8 ? 6 - Math.round(5.0F * x / 8.0F) : 1 + Math.round(3.0F * (x - 8) / 20.0F);
         int len = 5 + (int)Math.round(3.0 * Math.sin(x * 0.35)) + (x % 3 == 1 ? 1 : 0);

         for (int y = top + 1; y <= top + len; y++) {
            front.set(x, y, y >= top + len - 1 ? gold : cream);
         }
      }

      front.outline(edge);
      return new Designs.Wing(back.grid, back.glowGrid, front, back.joint, back.anchorY, 1, 0.92F);
   }

   public static Designs.Wing membrane(int bone, int membrane, int membraneLight, int glowEdge) {
      int w = 26;
      int h = 20;
      VoxelModel.Grid g = new VoxelModel.Grid(w, h);
      g.polygon(membrane, 0.0, 6.0, 9.0, 2.0, 25.0, 1.0, 24.0, 9.0, 17.0, 16.0, 8.0, 17.0, 0.0, 12.0);
      double[][] tips = new double[][]{{25.0, 1.0}, {24.0, 9.0}, {17.0, 16.0}, {8.0, 17.0}, {0.0, 12.0}};

      for (int i = 0; i < tips.length - 1; i++) {
         double mx = (tips[i][0] + tips[i + 1][0]) / 2.0;
         double my = (tips[i][1] + tips[i + 1][1]) / 2.0;
         double d = Math.hypot(tips[i][0] - tips[i + 1][0], tips[i][1] - tips[i + 1][1]);
         double cx = mx + (mx - 10.0) * 0.18;
         double cy = my + (my - 6.0) * 0.18;
         VoxelModel.Grid carve = new VoxelModel.Grid(w, h);
         carve.ellipse(cx, cy, d * 0.42, d * 0.42, 1);

         for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
               if (carve.filled(x, y)) {
                  g.set(x, y, 0);
               }
            }
         }
      }

      for (int y = 0; y < h; y++) {
         for (int xx = 0; xx < w; xx++) {
            if (g.filled(xx, y)) {
               g.set(xx, y, mix(membraneLight, membrane, Math.min(1.0F, (xx + y) / 30.0F)));
            }
         }
      }

      VoxelModel.Grid glow = glowEdge == 0 ? null : new VoxelModel.Grid(w, h);
      if (glow != null) {
         for (int y = 0; y < h; y++) {
            for (int xxx = 0; xxx < w; xxx++) {
               if (g.filled(xxx, y) && (!g.filled(xxx, y + 1) || !g.filled(xxx + 1, y)) && y > 3) {
                  glow.set(xxx, y, glowEdge);
               }
            }
         }
      }

      g.line(0, 6, 9, 2, bone, 2);
      g.line(9, 2, 25, 1, bone, 1);
      g.line(9, 2, 24, 9, bone, 1);
      g.line(9, 2, 17, 16, bone, 1);
      g.line(9, 2, 8, 17, bone, 1);

      for (int y = 0; y < h; y++) {
         for (int xxxx = 0; xxxx < w; xxxx++) {
            if (g.get(xxxx, y) == bone) {
               g.thick(xxxx, y, 2);
            }
         }
      }

      g.set(25, 0, bone);
      g.set(25, 1, bone);
      return new Designs.Wing(g, glow, 9, 5, 1, 0.85F);
   }

   public static Designs.Wing butterfly(int outline, int inner, int outer, int spot) {
      int w = 24;
      int h = 21;
      VoxelModel.Grid g = new VoxelModel.Grid(w, h);
      g.ellipse(12.5, 7.5, 11.5, 7.2, outer);
      g.ellipse(8.5, 15.0, 7.6, 5.6, outer);

      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            if (g.filled(x, y)) {
               double d = Math.hypot(x - 1, y - 10) / 22.0;
               g.set(x, y, mix(inner, outer, (float)d * 1.3F));
            }
         }
      }

      for (int a = 0; a < 5; a++) {
         double ang = Math.toRadians(-55 + a * 30);
         g.line(1, 10, 1 + (int)Math.round(Math.cos(ang) * 20.0), 10 + (int)Math.round(Math.sin(ang) * 12.0), shade(inner, 0.6F), 1);
      }

      int[][] spots = new int[][]{{19, 4}, {21, 9}, {16, 12}, {11, 18}, {5, 18}};

      for (int[] s : spots) {
         g.ellipse(s[0] + 0.5, s[1] + 0.5, 1.6, 1.6, spot);
      }

      g.outline(outline);
      VoxelModel.Grid glow = new VoxelModel.Grid(w, h);

      for (int[] s : spots) {
         glow.set(s[0], s[1], -1);
      }

      return new Designs.Wing(g, glow, 10, 8, 1, 0.8F);
   }

   public static Designs.Wing shards(int dark, int mid, int light, int glint) {
      int w = 26;
      int h = 22;
      VoxelModel.Grid g = new VoxelModel.Grid(w, h);
      double[][] shards = new double[][]{{-38.0, 23.0, 3.2}, {-16.0, 22.0, 3.6}, {6.0, 20.0, 3.4}, {28.0, 16.0, 3.0}, {50.0, 11.0, 2.6}};
      int i = 0;

      for (double[] s : shards) {
         double a = Math.toRadians(s[0]);
         double len = s[1];
         double wd = s[2];
         double bx = 1.0;
         double by = 9.0;
         double tx = bx + Math.cos(a) * len;
         double ty = by + Math.sin(a) * len * 0.75;
         double mxp = bx + Math.cos(a) * len * 0.45;
         double myp = by + Math.sin(a) * len * 0.45 * 0.75;
         double nx = -Math.sin(a) * wd;
         double ny = Math.cos(a) * wd * 0.75;
         g.polygon(i % 2 == 0 ? mid : light, bx, by, mxp + nx, myp + ny, tx, ty, mxp - nx, myp - ny);
         g.line((int)Math.round(bx), (int)Math.round(by), (int)Math.round(tx), (int)Math.round(ty), -1, 1);
         i++;
      }

      g.outline(dark);

      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            if (g.filled(x, y) && g.get(x, y) != dark && x < 14) {
               g.thick(x, y, 2);
            }
         }
      }

      VoxelModel.Grid glow = new VoxelModel.Grid(w, h);

      for (int y = 0; y < h; y++) {
         for (int xx = 0; xx < w; xx++) {
            if (g.get(xx, y) == -1 && hash(xx, y, 3) % 4 == 0) {
               glow.set(xx, y, glint);
            }
         }
      }

      return new Designs.Wing(g, glow, 11, 9, 1, 0.82F);
   }

   public static Designs.Wing flame(int frame) {
      int w = 24;
      int h = 21;
      VoxelModel.Grid g = new VoxelModel.Grid(w, h);
      VoxelModel.Grid glow = new VoxelModel.Grid(w, h);
      int[] ramp = new int[]{-3920, -11654, -24765, -1550038, -6673896};

      for (int x = 0; x < w; x++) {
         int top = x < 7 ? 6 - Math.round(5.0F * x / 7.0F) : 1 + Math.round(4.0F * (x - 7) / (w - 7));
         double t = Math.min(1.0, x / (w * 0.7));
         int len = (int)Math.round(5.0 + 10.0 * Math.sin((Math.PI / 2) * t) + 2.5 * Math.sin(x * 1.1 + frame * 1.7));
         if (x > w * 0.85) {
            len -= (int)Math.round((x - w * 0.85) * 2.4);
         }

         for (int y = top; y <= Math.min(h - 1, top + len); y++) {
            float f = (float)(y - top) / Math.max(1, len);
            int idx = Math.min(ramp.length - 1, (int)(f * ramp.length));
            g.set(x, y, ramp[idx]);
            if (idx <= 1) {
               glow.set(x, y, ramp[idx]);
            }
         }
      }

      g.outline(-10872304);
      return new Designs.Wing(g, glow, 10, 4, 1, 0.85F);
   }

   public static Designs.Wing leaves(int dark, int mid, int light, int rib) {
      int w = 24;
      int h = 22;
      VoxelModel.Grid g = new VoxelModel.Grid(w, h);
      double[][] leaves = new double[][]{{-30.0, 22.0, 4.2, 0.0}, {-5.0, 20.0, 4.4, 1.0}, {20.0, 16.0, 4.0, 0.0}, {45.0, 11.0, 3.4, 1.0}};

      for (double[] l : leaves) {
         double a = Math.toRadians(l[0]);
         double len = l[1];
         double wd = l[2];
         double bx = 1.0;
         double by = 8.0;
         int col = l[3] == 0.0 ? mid : light;
         int n = 18;
         double[] pts = new double[n * 4];

         for (int k = 0; k < n; k++) {
            double s = (double)k / (n - 1);
            double half = Math.sin(Math.PI * s) * wd;
            double px = bx + Math.cos(a) * len * s;
            double py = by + Math.sin(a) * len * s * 0.8;
            pts[k * 2] = px - Math.sin(a) * half;
            pts[k * 2 + 1] = py + Math.cos(a) * half * 0.8;
            pts[(2 * n - 1 - k) * 2] = px + Math.sin(a) * half;
            pts[(2 * n - 1 - k) * 2 + 1] = py - Math.cos(a) * half * 0.8;
         }

         g.polygon(col, pts);
         int tx = (int)Math.round(bx + Math.cos(a) * len * 0.95);
         int ty = (int)Math.round(by + Math.sin(a) * len * 0.95 * 0.8);
         g.line((int)bx, (int)by, tx, ty, rib, 1);
      }

      g.outline(dark);

      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            if (g.get(x, y) == rib) {
               g.thick(x, y, 2);
            }
         }
      }

      return new Designs.Wing(g, null, 10, 8, 1, 0.82F);
   }

   public static Designs.Wing circuit(int metal, int metalLight, int edge, int glowColor) {
      int w = 26;
      int h = 20;
      VoxelModel.Grid g = new VoxelModel.Grid(w, h);
      VoxelModel.Grid glow = new VoxelModel.Grid(w, h);
      double[][] plates = new double[][]{
         {0.0, 4.0, 10.0, 1.0, 25.0, 2.0, 20.0, 6.0, 4.0, 8.0},
         {0.0, 8.0, 10.0, 7.0, 23.0, 8.0, 18.0, 12.0, 3.0, 12.0},
         {0.0, 12.0, 9.0, 12.0, 19.0, 14.0, 14.0, 18.0, 2.0, 16.0}
      };
      int i = 0;

      for (double[] p : plates) {
         g.polygon(i % 2 == 0 ? metal : metalLight, p);
         i++;
      }

      g.outline(edge);

      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            if (g.filled(x, y) && g.get(x, y) != edge) {
               g.thick(x, y, 2);
            }
         }
      }

      int[][] traces = new int[][]{{2, 5, 19, 3}, {2, 9, 18, 9}, {2, 13, 14, 15}, {8, 3, 8, 15}};

      for (int[] t : traces) {
         VoxelModel.Grid line = new VoxelModel.Grid(w, h);
         line.line(t[0], t[1], t[2], t[3], 1, 1);

         for (int y = 0; y < h; y++) {
            for (int xx = 0; xx < w; xx++) {
               if (line.filled(xx, y) && g.filled(xx, y)) {
                  glow.set(xx, y, glowColor);
               }
            }
         }
      }

      return new Designs.Wing(g, glow, 10, 6, 2, 0.82F);
   }

   public static Designs.Cape cape(String style) {
      VoxelModel.Grid g = new VoxelModel.Grid(10, 17);
      VoxelModel.Grid glow = null;
      switch (style) {
         case "moon":
            fill(g, -13950640, -14410940, 16);
            border(g, -8622849, 16);
            VoxelModel.Grid m = new VoxelModel.Grid(10, 17);
            m.ellipse(5.0, 6.0, 3.0, 3.0, -4745985);
            m.ellipse(6.2, 5.2, 2.6, 2.6, 0);

            for (int y = 0; y < 17; y++) {
               for (int xxx = 0; xxx < 10; xxx++) {
                  if (m.filled(xxx, y)) {
                     g.set(xxx, y, -2503425);
                     g.thick(xxx, y, 2);
                  }
               }
            }
            break;
         case "stars":
            fill(g, -15721933, -16117726, 16);
            glow = new VoxelModel.Grid(10, 17);
            int[][] st = new int[][]{{2, 2}, {7, 3}, {4, 6}, {8, 8}, {1, 10}, {5, 12}, {7, 14}, {3, 15}};

            for (int[] s : st) {
               glow.set(s[0], s[1], -1);
            }

            glow.set(5, 6, -8054);
            break;
         case "dusk":
            for (int y = 0; y < 16; y++) {
               for (int xxx = 0; xxx < 10; xxx++) {
                  g.set(xxx, y, mix(-12968338, -24765, y / 15.0F));
               }
            }
            break;
         case "tattered":
            for (int y = 0; y < 17; y++) {
               for (int xx = 0; xx < 10; xx++) {
                  int len = 12 + hash(xx, 0, 11) % 5;
                  if (y < len && hash(xx, y, 5) % 19 != 0) {
                     g.set(xx, y, mix(-12961212, -14540246, y / 16.0F));
                  }
               }
            }
            break;
         case "aurora":
            fill(g, -16379362, -16118246, 16);
            glow = new VoxelModel.Grid(10, 17);

            for (int xx = 0; xx < 10; xx++) {
               int y0 = 3 + (int)Math.round(Math.sin(xx * 0.8) * 1.6);

               for (int k = 0; k < 4; k++) {
                  glow.set(xx, y0 + k, mix(-11665488, -8622849, k / 3.0F));
               }
            }

            glow.set(2, 12, -1);
            glow.set(7, 10, -1);
            glow.set(5, 14, -1);
            break;
         case "ember":
            for (int y = 0; y < 16; y++) {
               for (int xx = 0; xx < 10; xx++) {
                  g.set(xx, y, mix(-15069686, -12970996, y / 15.0F));
               }
            }

            glow = new VoxelModel.Grid(10, 17);

            for (int xx = 0; xx < 10; xx++) {
               int h = 3 + hash(xx, 1, 7) % 4;

               for (int k = 0; k < h; k++) {
                  glow.set(xx, 15 - k, mix(-11654, -1556438, (float)k / h));
               }
            }
            break;
         case "galaxy":
            fill(g, -16054240, -16317164, 16);
            glow = new VoxelModel.Grid(10, 17);

            for (int y = 0; y < 16; y++) {
               for (int x = 0; x < 10; x++) {
                  double dx = x - 4.5;
                  double dy = (y - 7.5) * 0.7;
                  double r = Math.hypot(dx, dy);
                  double a = Math.atan2(dy, dx);
                  double arm = Math.sin(a * 2.0 - r * 0.9);
                  if (r < 6.0 && arm > 0.55) {
                     g.set(x, y, mix(-10801224, -14009702, (float)(r / 6.0)));
                  }
               }
            }

            glow.set(4, 7, -1);
            glow.set(5, 8, -989441);
            int[][] st2 = new int[][]{{1, 2}, {8, 3}, {2, 13}, {7, 14}, {9, 9}, {0, 8}};

            for (int[] p : st2) {
               glow.set(p[0], p[1], -8054);
            }
            break;
         case "sakura":
            fill(g, -6417, -536608, 16);

            for (int i = 0; i < 9; i++) {
               int x = hash(i, 3, 10) % 10;
               int y = hash(i, 7, 15) % 15;
               g.set(x, y, -28728);
               g.thick(x, y, 2);
               if (x + 1 < 10) {
                  g.set(x + 1, y, -18212);
               }
            }

            for (int y = 10; y < 16; y++) {
               g.set(0, y, -9749974);
            }

            border(g, -36944, 16);
            break;
         case "storm":
            for (int y = 0; y < 16; y++) {
               for (int x = 0; x < 10; x++) {
                  g.set(x, y, hash(x, y, 9) % 5 == 0 ? -12959406 : mix(-14012611, -15328732, y / 15.0F));
               }
            }

            glow = new VoxelModel.Grid(10, 17);
            int[][] bolt = new int[][]{{6, 1}, {5, 2}, {5, 3}, {4, 4}, {4, 5}, {5, 6}, {6, 6}, {5, 7}, {4, 8}, {4, 9}, {3, 10}, {3, 11}, {2, 12}};

            for (int[] p : bolt) {
               glow.set(p[0], p[1], -3462);
            }

            glow.set(3, 12, -1);
            break;
         case "tide":
            fill(g, 0xFF0E2A5C, 0xFF061633, 16);
            glow = new VoxelModel.Grid(10, 17);

            for (int band = 0; band < 3; band++) {
               for (int x = 0; x < 10; x++) {
                  int y = 2 + band * 5 + (int)Math.round(Math.sin(x * 0.9 + band * 1.7) * 1.2);
                  glow.set(x, y, mix(0xFF9FF4FF, 0xFF4FC3E8, band / 2.0F));
                  if (y + 1 < 16) {
                     g.set(x, y + 1, 0xFF1E5A94);
                  }
               }
            }
            break;
         case "runes":
            for (int y = 0; y < 16; y++) {
               for (int x = 0; x < 10; x++) {
                  g.set(x, y, hash(x, y, 13) % 6 == 0 ? 0xFF2A2834 : mix(0xFF22202C, 0xFF14121A, y / 15.0F));
               }
            }

            border(g, 0xFF3A3648, 16);
            glow = new VoxelModel.Grid(10, 17);
            // three small runes, each a few strokes
            int[][] runes = new int[][]{
               {3, 2}, {3, 3}, {3, 4}, {3, 5}, {4, 3}, {5, 2},
               {6, 7}, {5, 8}, {6, 9}, {5, 10}, {4, 8}, {4, 10},
               {3, 12}, {4, 13}, {5, 14}, {6, 13}, {7, 12}, {5, 12}
            };

            for (int[] r : runes) {
               glow.set(r[0], r[1], 0xFFB57BFF);
            }
            break;
         case "checker":
            for (int y = 0; y < 16; y++) {
               for (int x = 0; x < 10; x++) {
                  g.set(x, y, (x / 2 + y / 2 & 1) == 0 ? -14804434 : -1251081);
               }
            }

            border(g, -8622849, 16);
            break;
         default:
            fill(g, -5235152, -8777182, 16);

            for (int y = 0; y < 16; y++) {
               g.set(0, y, -1522584);
               g.set(9, y, -1522584);
            }

            for (int x = 0; x < 10; x++) {
               g.set(x, 15, -1522584);

               for (int y = 0; y < 3; y++) {
                  g.set(x, y, (x + y) % 4 == 0 ? -15066598 : -724762);
                  g.thick(x, y, 3);
               }
            }
      }

      return new Designs.Cape(g, glow);
   }

   private static void fill(VoxelModel.Grid g, int top, int bottom, int rows) {
      for (int y = 0; y < rows; y++) {
         for (int x = 0; x < g.w; x++) {
            g.set(x, y, mix(top, bottom, (float)y / rows));
         }
      }
   }

   private static void border(VoxelModel.Grid g, int c, int rows) {
      for (int y = 0; y < rows; y++) {
         g.set(0, y, c);
         g.set(g.w - 1, y, c);
      }

      for (int x = 0; x < g.w; x++) {
         g.set(x, rows - 1, c);
      }
   }

   public static VoxelModel halo() {
      VoxelModel.Builder b = VoxelModel.builder();

      for (int a = 0; a < 360; a += 6) {
         double r = Math.toRadians(a);
         int x = (int)Math.round(Math.cos(r) * 4.6 - 0.5);
         int z = (int)Math.round(Math.sin(r) * 4.6 - 0.5);
         b.set(x, -12, z, -8054);
      }

      return b.build();
   }

   public static VoxelModel crown() {
      VoxelModel.Builder b = VoxelModel.builder();
      int gold = -1522584;
      int dark = -5207496;

      for (int x = -5; x <= 4; x++) {
         for (int z = -5; z <= 4; z++) {
            boolean edge = x == -5 || x == 4 || z == -5 || z == 4;
            if (edge) {
               b.set(x, -9, z, dark);
               b.set(x, -10, z, gold);
               boolean spike = (x == -5 || x == 4 || x == 0 || x == -1) && (z == -5 || z == 4) || (z == 0 || z == -1) && (x == -5 || x == 4);
               if (spike) {
                  b.set(x, -11, z, gold);
                  if ((x == -5 || x == 4) && (z == -5 || z == 4)) {
                     b.set(x, -12, z, gold);
                  }
               }
            }
         }
      }

      b.set(-1, -10, -6, -1560502);
      b.set(0, -10, -6, -1560502);
      b.set(-3, -10, -6, -12737025);
      b.set(2, -10, -6, -12737025);
      return b.build();
   }

   public static VoxelModel horns() {
      VoxelModel.Builder b = VoxelModel.builder();

      for (int side = -1; side <= 1; side += 2) {
         for (int i = 0; i <= 60; i++) {
            double t = i / 60.0;
            double x = side * (3.0 + 4.2 * t - 1.2 * t * t);
            double y = -8.6 - 6.5 * t + 2.2 * t * t * t;
            double z = -1.0 + 3.6 * t * t;
            double r = 1.35 * (1.0 - t * 0.75);
            int col = mix(-14015680, -856833, (float)Math.pow(t, 1.6));
            int ri = (int)Math.ceil(r);

            for (int dx = -ri; dx <= ri; dx++) {
               for (int dy = -ri; dy <= ri; dy++) {
                  for (int dz = -ri; dz <= ri; dz++) {
                     if (dx * dx + dy * dy + dz * dz <= r * r + 0.3) {
                        b.set((int)Math.floor(x + dx), (int)Math.floor(y + dy), (int)Math.floor(z + dz), col);
                     }
                  }
               }
            }
         }
      }

      return b.build();
   }

   public static VoxelModel catEars() {
      VoxelModel.Builder b = VoxelModel.builder();
      int fur = -14015680;
      int pink = -28728;

      for (int side = -1; side <= 1; side += 2) {
         int base = side < 0 ? -4 : 1;

         for (int row = 0; row < 3; row++) {
            for (int x = row; x < 3 - row + (row == 0 ? 0 : 0); x++) {
               int px = base + x + (side < 0 ? 0 : 0);
               b.set(px, -9 - row, -2, fur);
               b.set(px, -9 - row, -1, fur);
            }
         }

         b.set(base + 1, -9, -3, pink);
      }

      return b.build();
   }

   public static VoxelModel flowerCrown() {
      VoxelModel.Builder b = VoxelModel.builder();
      int[] petals = new int[]{-28728, -8054, -4745985, -7420417};
      int leaf = -11624870;
      int i = 0;

      for (int x = -5; x <= 4; x++) {
         for (int z = -5; z <= 4; z++) {
            if (x == -5 || x == 4 || z == -5 || z == 4) {
               b.set(x, -8, z, leaf);
               if ((x + z + 10) % 3 == 0) {
                  b.set(x, -9, z, petals[i++ % petals.length]);
               }
            }
         }
      }

      return b.build();
   }

   public static VoxelModel moon() {
      VoxelModel.Grid g = new VoxelModel.Grid(6, 6);
      g.ellipse(3.0, 3.0, 3.0, 3.0, -2503425);
      g.ellipse(4.2, 2.2, 2.6, 2.6, 0);
      return VoxelModel.builder().extrude(g, -3, -3, 0, 2).build();
   }

   public static VoxelModel speck(int color) {
      return VoxelModel.builder().set(0, 0, 0, color).build();
   }

   public static final class Cape {
      public final VoxelModel model;
      public final VoxelModel glow;
      public final float unit;

      Cape(VoxelModel.Grid g, VoxelModel.Grid glow) {
         this(g, glow, 1);
      }

      Cape(VoxelModel.Grid g, VoxelModel.Grid glow, int res) {
         this.model = VoxelModel.builder().extrude(g, -5 * res, 0, 0, 1).build();
         this.glow = glow == null ? null : VoxelModel.builder().extrude(glow, -5 * res, 0, 1, 1).build();
         this.unit = 1.0F / (16.0F * res);
      }
   }

   public static final class Wing {
      public final VoxelModel inner;
      public final VoxelModel outer;
      public final VoxelModel innerGlow;
      public final VoxelModel outerGlow;
      public final VoxelModel layerInner;
      public final VoxelModel layerOuter;
      public final int joint;
      public final int anchorY;
      public final float scale;
      final VoxelModel.Grid grid;
      final VoxelModel.Grid glowGrid;

      Wing(VoxelModel.Grid g, VoxelModel.Grid glow, int joint, int anchorY, int depth, float scale) {
         this(g, glow, null, joint, anchorY, depth, scale);
      }

      Wing(VoxelModel.Grid g, VoxelModel.Grid glow, VoxelModel.Grid front, int joint, int anchorY, int depth, float scale) {
         this.grid = g;
         this.glowGrid = glow;
         this.layerInner = front == null ? null : VoxelModel.builder().extrude(front.columns(0, joint), 0, 0, -1, 1).build();
         this.layerOuter = front == null ? null : VoxelModel.builder().extrude(front.columns(joint, front.w), 0, 0, -1, 1).build();
         this.joint = joint;
         this.anchorY = anchorY;
         this.scale = scale;
         this.inner = VoxelModel.builder().extrude(g.columns(0, joint), 0, 0, 0, depth).build();
         this.outer = VoxelModel.builder().extrude(g.columns(joint, g.w), 0, 0, 0, depth).build();
         this.innerGlow = glow == null
            ? null
            : VoxelModel.builder().extrude(glow.columns(0, joint), 0, 0, -1, 1).extrude(glow.columns(0, joint), 0, 0, Math.max(depth, maxDepth(g)), 1).build();
         this.outerGlow = glow == null
            ? null
            : VoxelModel.builder()
               .extrude(glow.columns(joint, glow.w), 0, 0, -1, 1)
               .extrude(glow.columns(joint, glow.w), 0, 0, Math.max(depth, maxDepth(g)), 1)
               .build();
      }

      private static int maxDepth(VoxelModel.Grid g) {
         int d = 1;

         for (int y = 0; y < g.h; y++) {
            for (int x = 0; x < g.w; x++) {
               d = Math.max(d, g.depth(x, y));
            }
         }

         return d;
      }

      public int[][] preview() {
         int[][] out = new int[this.grid.w][this.grid.h];

         for (int x = 0; x < this.grid.w; x++) {
            for (int y = 0; y < this.grid.h; y++) {
               out[x][y] = this.grid.get(x, y);
            }
         }

         return out;
      }
   }
}
