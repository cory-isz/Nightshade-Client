package com.nightshade.cosmetic;

import java.util.ArrayList;
import java.util.List;

public final class WingDesigns {
   private static final double[][] ARM = new double[][]{{0.0, 11.0}, {13.0, 4.0}, {27.0, 2.0}, {45.0, 6.0}};

   private WingDesigns() {
   }

   private static int hash(int x, int y, int seed) {
      int h = x * 73856093 ^ y * 19349663 ^ seed * 83492791;
      h ^= h >>> 13;
      h *= 1540483477;
      return (h ^ h >>> 15) & 2147483647;
   }

   static int mix(int a, int b, double t) {
      return Shapes.mix(a, b, t);
   }

   static int shade(int c, double f) {
      return Shapes.scale(c, (float)f);
   }

   private static void paste(VoxelModel.Grid dst, VoxelModel.Grid src) {
      for (int y = 0; y < src.h; y++) {
         for (int x = 0; x < src.w; x++) {
            if (src.filled(x, y)) {
               dst.set(x, y, src.get(x, y));
               if (src.depth(x, y) > 0) {
                  dst.thick(x, y, src.depth(x, y));
               }
            }
         }
      }
   }

   static void feather(
      VoxelModel.Grid layer, double rx, double ry, double angDeg, double len, double width, int edge, int fill, int tip, int shaft, boolean pointed
   ) {
      VoxelModel.Grid g = new VoxelModel.Grid(layer.w, layer.h);
      double a = Math.toRadians(angDeg);
      double dx = Math.cos(a);
      double dy = Math.sin(a);
      double nx = -dy;
      double ny = dx;
      int steps = 16;
      double[] pts = new double[(steps + 1) * 4];

      for (int i = 0; i <= steps; i++) {
         double s = (double)i / steps;
         double prof;
         if (s < 0.15) {
            prof = 0.55 + 0.45 * (s / 0.15);
         } else if (s < 0.72) {
            prof = 1.0;
         } else {
            double u = (s - 0.72) / 0.28;
            prof = pointed ? (1.0 - u) * (1.0 - u * 0.35) : Math.sqrt(Math.max(0.0, 1.0 - u * u));
         }

         double hw = width / 2.0 * prof;
         double px = rx + dx * len * s;
         double py = ry + dy * len * s;
         pts[i * 2] = px + nx * hw;
         pts[i * 2 + 1] = py + ny * hw;
         pts[(2 * steps + 1 - i) * 2] = px - nx * hw;
         pts[(2 * steps + 1 - i) * 2 + 1] = py - ny * hw;
      }

      g.polygon(1, pts);

      for (int y = 0; y < g.h; y++) {
         for (int x = 0; x < g.w; x++) {
            if (g.filled(x, y)) {
               double s = ((x + 0.5 - rx) * dx + (y + 0.5 - ry) * dy) / len;
               double side = ((x + 0.5 - rx) * nx + (y + 0.5 - ry) * ny) / (width / 2.0);
               int c = s > 0.62 ? mix(fill, tip, (s - 0.62) / 0.38) : fill;
               g.set(x, y, side > 0.0 ? c : shade(c, 0.9));
            }
         }
      }

      g.outline(edge);
      VoxelModel.Grid shaftLine = new VoxelModel.Grid(layer.w, layer.h);
      shaftLine.line((int)Math.round(rx), (int)Math.round(ry), (int)Math.round(rx + dx * len * 0.86), (int)Math.round(ry + dy * len * 0.86), 1, 1);

      for (int y = 0; y < g.h; y++) {
         for (int xx = 0; xx < g.w; xx++) {
            if (shaftLine.filled(xx, y) && g.filled(xx, y) && g.get(xx, y) != edge) {
               g.set(xx, y, shaft);
            }
         }
      }

      paste(layer, g);
   }

   static double[] along(double[][] path, double u) {
      double total = 0.0;
      double[] seg = new double[path.length - 1];

      for (int i = 0; i < seg.length; i++) {
         seg[i] = Math.hypot(path[i + 1][0] - path[i][0], path[i + 1][1] - path[i][1]);
         total += seg[i];
      }

      double d = u * total;

      for (int i = 0; i < seg.length; i++) {
         if (d <= seg[i] || i == seg.length - 1) {
            double t = Math.min(1.0, d / seg[i]);
            return new double[]{path[i][0] + (path[i + 1][0] - path[i][0]) * t, path[i][1] + (path[i + 1][1] - path[i][1]) * t};
         }

         d -= seg[i];
      }

      return path[path.length - 1];
   }

   static void quill(
      VoxelModel.Grid layer,
      double rx,
      double ry,
      double angDeg,
      double len,
      double width,
      int edge,
      int fill,
      int tip,
      int shaft,
      boolean pointed,
      double bend,
      boolean notch
   ) {
      VoxelModel.Grid g = new VoxelModel.Grid(layer.w, layer.h);
      double a = Math.toRadians(angDeg);
      double dx = Math.cos(a);
      double dy = Math.sin(a);
      double nx = -dy;
      double ny = dx;
      int steps = 24;
      double[] cx = new double[steps + 1];
      double[] cy = new double[steps + 1];

      for (int i = 0; i <= steps; i++) {
         double s = (double)i / steps;
         cx[i] = rx + dx * len * s + nx * bend * len * s * s;
         cy[i] = ry + dy * len * s + ny * bend * len * s * s;
      }

      double[] pts = new double[(steps + 1) * 4];

      for (int i = 0; i <= steps; i++) {
         double s = (double)i / steps;
         double prof;
         if (s < 0.1) {
            prof = 0.5 + 0.5 * (s / 0.1);
         } else if (s < 0.7) {
            prof = notch && s > 0.5 ? 1.0 - (s - 0.5) * 1.2 : 1.0;
         } else {
            double u = (s - 0.7) / 0.3;
            double base = notch ? 0.76 : 1.0;
            prof = base * (pointed ? Math.pow(Math.max(0.0, 1.0 - u), 1.15) : Math.sqrt(Math.max(0.0, 1.0 - u * u)));
         }

         int k = Math.min(steps, i + 1);
         int j = Math.max(0, i - 1);
         double tx = cx[k] - cx[j];
         double ty = cy[k] - cy[j];
         double tl = Math.max(1.0E-6, Math.hypot(tx, ty));
         double px = -ty / tl;
         double py = tx / tl;
         double hw = width / 2.0 * prof;
         pts[i * 2] = cx[i] + px * hw;
         pts[i * 2 + 1] = cy[i] + py * hw;
         pts[(2 * steps + 1 - i) * 2] = cx[i] - px * hw;
         pts[(2 * steps + 1 - i) * 2 + 1] = cy[i] - py * hw;
      }

      g.polygon(1, pts);

      for (int y = 0; y < g.h; y++) {
         for (int x = 0; x < g.w; x++) {
            if (g.filled(x, y)) {
               double s = ((x + 0.5 - rx) * dx + (y + 0.5 - ry) * dy) / len;
               double side = (x + 0.5 - rx) * nx + (y + 0.5 - ry) * ny - bend * len * s * s;
               int c = s > 0.55 ? mix(fill, tip, (s - 0.55) / 0.45) : mix(shade(fill, 0.86), fill, s / 0.55);
               g.set(x, y, side > 0.0 ? c : shade(c, 0.92));
            }
         }
      }

      g.outline(edge);

      for (int i = 1; i <= (int)(steps * 0.82); i++) {
         int sx = (int)Math.floor(cx[i] + 0.5 - 0.5);
         int sy = (int)Math.floor(cy[i]);
         if (g.filled(sx, sy) && g.get(sx, sy) != edge) {
            g.set(sx, sy, shaft);
         }
      }

      paste(layer, g);
   }

   private static double[] bez(double[] p0, double[] p1, double[] p2, double t) {
      double u = 1.0 - t;
      return new double[]{u * u * p0[0] + 2.0 * u * t * p1[0] + t * t * p2[0], u * u * p0[1] + 2.0 * u * t * p1[1] + t * t * p2[1]};
   }

   public static WingModel feathered(WingDesigns.Feathers f, WingModel lower) {
      boolean ang = f.angelic;
      int w = 68;
      int h = ang ? 66 : 60;
      double L = f.length;
      double[] sh;
      double[] el;
      double[] wr;
      double[] c1;
      double[] c2;
      double[] tip;
      double[] teCtrl;
      double[] inner;
      if (ang) {
         sh = new double[]{2.0, 26.0};
         el = new double[]{10.0, 9.0};
         wr = new double[]{26.0, 2.0};
         c1 = new double[]{14.0, 24.0};
         c2 = new double[]{50.0, 2.0};
         tip = new double[]{60.0, Math.min((double)(h - 3), 61.0 * L)};
         teCtrl = new double[]{30.0, Math.min((double)(h - 3), 58.0 * L)};
         inner = new double[]{6.0, Math.min((double)(h - 3), 36.0 * L)};
      } else {
         sh = new double[]{1.0, 20.0};
         el = new double[]{16.0, 9.0};
         wr = new double[]{30.0, 4.0};
         c1 = new double[]{14.0, 18.0};
         c2 = new double[]{50.0, 3.0};
         tip = new double[]{66.0, 12.0 + 6.0 * (L - 1.0)};
         teCtrl = new double[]{48.0, Math.min((double)(h - 2), 42.0 * L)};
         inner = new double[]{4.0, Math.min((double)(h - 2), 36.0 * L)};
      }

      double[][] S5 = new double[][]{sh, c1, wr, c2, tip};
      VoxelModel.Grid prim = new VoxelModel.Grid(w, h);
      VoxelModel.Grid sec = new VoxelModel.Grid(w, h);
      VoxelModel.Grid grt = new VoxelModel.Grid(w, h);
      VoxelModel.Grid med = new VoxelModel.Grid(w, h);
      VoxelModel.Grid mar = new VoxelModel.Grid(w, h);
      VoxelModel.Grid edge = new VoxelModel.Grid(w, h);
      int[] P = soften(f.primaries);
      int[] S = soften(f.secondaries);
      int[] C = soften(f.coverts);
      int np = ang ? 13 : 11;

      for (int k = 0; k < np; k++) {
         double t = (double)k / (np - 1);
         double[] r = lead(S5, 0.55 + t * 0.36, 1.2);
         double[] e = bez(tip, teCtrl, inner, (1.0 - t) * 0.46);
         aim(prim, r, e, ang ? 3.9 : 3.3, P, f.shaft, f.pointed || ang, ang ? 0.05 : -0.06, !ang && f.pointed && k >= np - 4);
      }

      int ns = ang ? 15 : 14;

      for (int k = 0; k < ns; k++) {
         double t = (double)k / (ns - 1);
         double[] r = lead(S5, t * 0.55, 1.2);
         double[] e = bez(tip, teCtrl, inner, 0.44 + (1.0 - t) * 0.56);
         aim(sec, r, e, ang ? 4.2 : 3.5, S, f.shaft, f.pointed && !ang, ang ? 0.04 : -0.04, false);
      }

      int ng = 26;

      for (int k = 0; k < ng; k++) {
         double t = (double)k / (ng - 1);
         double[] r = lead(S5, t * 0.9, 1.6);
         double[] e = bez(tip, teCtrl, inner, 1.0 - t * 0.9);
         aim(grt, r, lerp(r, e, ang ? 0.4 : 0.38), ang ? 3.3 : 2.8, new int[]{C[0], mix(C[1], S[1], 0.3), C[2]}, C[1], false, 0.02, false);
      }

      int nm = 28;

      for (int k = 0; k < nm; k++) {
         double t = (double)k / (nm - 1);
         double[] r = lead(S5, t * 0.86, 1.0);
         double[] e = bez(tip, teCtrl, inner, 1.0 - t * 0.86);
         aim(med, r, lerp(r, e, ang ? 0.22 : 0.2), ang ? 2.9 : 2.5, C, C[1], false, 0.0, false);
      }

      int nn = 38;

      for (int k = 0; k < nn; k++) {
         double t = (double)k / (nn - 1);
         double[] r = lead(S5, t * 0.8, 0.2);
         double[] e = bez(tip, teCtrl, inner, 1.0 - t * 0.8);
         aim(mar, r, lerp(r, e, 0.09), 2.3, new int[]{C[0], C[2], C[2]}, C[2], false, 0.0, false);
      }

      for (int i = 0; i <= 60; i++) {
         double[] p = lead(S5, i / 60.0 * 0.8, -0.4);
         edge.set((int)Math.floor(p[0]), (int)Math.floor(p[1]), f.arm);
         edge.set((int)Math.floor(p[0]), (int)Math.floor(p[1]) + 1, f.arm);
      }

      VoxelModel.Grid primGlow = null;
      VoxelModel.Grid secGlow = null;
      VoxelModel.Grid edgeGlow = null;
      if (f.sparkle != 0 || f.glowTips) {
         primGlow = new VoxelModel.Grid(w, h);
         secGlow = new VoxelModel.Grid(w, h);

         for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
               if (f.sparkle != 0 && prim.filled(x, y) && hash(x, y, 9) % f.sparkleEvery == 0) {
                  primGlow.set(x, y, f.sparkle);
               }

               if (f.sparkle != 0 && sec.filled(x, y) && hash(x, y, 4) % f.sparkleEvery == 0) {
                  secGlow.set(x, y, f.sparkle);
               }

               if (f.glowTips && prim.filled(x, y) && prim.get(x, y) == P[2]) {
                  primGlow.set(x, y, P[2]);
               }
            }
         }
      }

      if (ang && f.sparkle != 0) {
         edgeGlow = new VoxelModel.Grid(w, h);

         for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
               if (edge.filled(x, y)) {
                  edgeGlow.set(x, y, f.arm);
               }
            }
         }
      }

      VoxelModel.Grid flowers = null;
      if (f.blossoms) {
         flowers = new VoxelModel.Grid(w, h);

         for (int k = 0; k < 16; k++) {
            double t = 0.04 + k / 16.0 * 0.84;
            double[] r = lead(S5, t, 2.5 + hash(k, 3, 1) % 5 * 1.6);
            if (sec.filled((int)r[0], (int)r[1]) || prim.filled((int)r[0], (int)r[1])) {
               blossom(flowers, r[0], r[1], k % 3 == 0 ? -1 : -12058);
            }
         }
      }

      List<WingModel.Layer> layers = new ArrayList<>();
      layers.add(new WingModel.Layer(prim, primGlow, 0, 1));
      layers.add(new WingModel.Layer(sec, secGlow, 1, 1));
      layers.add(new WingModel.Layer(grt, null, 2, 1));
      layers.add(new WingModel.Layer(med, null, 3, 1));
      layers.add(new WingModel.Layer(mar, null, 4, 1));
      layers.add(new WingModel.Layer(edge, edgeGlow, 4, 2));
      if (flowers != null) {
         VoxelModel.Grid centres = new VoxelModel.Grid(w, h);

         for (int y = 0; y < h; y++) {
            for (int xx = 0; xx < w; xx++) {
               if (flowers.get(xx, y) == -7558) {
                  centres.set(xx, y, -7558);
               }
            }
         }

         layers.add(new WingModel.Layer(flowers, centres, 5, 1));
      }

      return new WingModel(layers, new int[]{(int)el[0], (int)wr[0]}, (int)sh[1], ang ? 0.74F : 0.7F, 1.0F, 1.0F, lower);
   }

   private static void blossom(VoxelModel.Grid g, double cx, double cy, int petal) {
      for (int i = 0; i < 5; i++) {
         double a = Math.toRadians(-90 + i * 72);
         double px = cx + Math.cos(a) * 1.6;
         double py = cy + Math.sin(a) * 1.6;
         g.set((int)Math.floor(px), (int)Math.floor(py), petal);
         g.set((int)Math.floor(cx + Math.cos(a) * 0.9), (int)Math.floor(cy + Math.sin(a) * 0.9), mix(petal, -28728, 0.35));
      }

      g.set((int)Math.floor(cx), (int)Math.floor(cy), -7558);
   }

   private static double[] lead(double[][] s, double t, double down) {
      double[] p = t < 0.55 ? bez(s[0], s[1], s[2], t / 0.55) : bez(s[2], s[3], s[4], (t - 0.55) / 0.45);
      return new double[]{p[0], p[1] + down};
   }

   private static double[] lerp(double[] a, double[] b, double t) {
      return new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t};
   }

   private static void aim(VoxelModel.Grid g, double[] r, double[] e, double width, int[] col, int shaft, boolean pointed, double bend, boolean notch) {
      double len = Math.hypot(e[0] - r[0], e[1] - r[1]);
      if (!(len < 1.5)) {
         double ang = Math.toDegrees(Math.atan2(e[1] - r[1], e[0] - r[0]));
         quill(g, r[0], r[1], ang, len, width, col[0], col[1], col[2], shaft, pointed, bend, notch);
      }
   }

   private static int[] soften(int[] row) {
      return new int[]{mix(row[1], row[0], 0.55), row[1], row[2]};
   }

   public static WingModel membrane(int bone, int memTop, int memBottom, int edgeGlow, boolean dragon) {
      int w = 47;
      int h = 38;
      VoxelModel.Grid mem = new VoxelModel.Grid(w, h);
      VoxelModel.Grid bones = new VoxelModel.Grid(w, h);
      double[] wrist = new double[]{24.0, 2.0};
      double[][] tips = new double[][]{{45.0, 1.0}, {43.0, 16.0}, {33.0, 28.0}, {19.0, 32.0}, {0.0, 24.0}};
      mem.polygon(1, 0.0, 11.0, 14.0, 4.0, wrist[0], wrist[1], 45.0, 1.0, 43.0, 16.0, 33.0, 28.0, 19.0, 32.0, 0.0, 24.0);

      for (int i = 0; i < tips.length - 1; i++) {
         double mx = (tips[i][0] + tips[i + 1][0]) / 2.0;
         double my = (tips[i][1] + tips[i + 1][1]) / 2.0;
         double d = Math.hypot(tips[i][0] - tips[i + 1][0], tips[i][1] - tips[i + 1][1]);
         double cx = mx + (mx - 18.0) * 0.22;
         double cy = my + (my - 10.0) * 0.22;
         VoxelModel.Grid carve = new VoxelModel.Grid(w, h);
         carve.ellipse(cx, cy, d * 0.4, d * 0.4, 1);

         for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
               if (carve.filled(x, y)) {
                  mem.set(x, y, 0);
               }
            }
         }
      }

      for (int y = 0; y < h; y++) {
         for (int xx = 0; xx < w; xx++) {
            if (mem.filled(xx, y)) {
               int c = mix(memTop, memBottom, (y + xx * 0.3) / 40.0);
               if (dragon && (xx + y * 2) % 4 == 0) {
                  c = shade(c, 0.82);
               }

               mem.set(xx, y, c);
            }
         }
      }

      VoxelModel.Grid glow = edgeGlow == 0 ? null : new VoxelModel.Grid(w, h);
      if (glow != null) {
         for (int y = 6; y < h; y++) {
            for (int xxx = 0; xxx < w; xxx++) {
               if (mem.filled(xxx, y) && (!mem.filled(xxx, y + 1) || !mem.filled(xxx + 1, y) || !mem.filled(xxx - 1, y))) {
                  glow.set(xxx, y, edgeGlow);
               }
            }
         }
      }

      bones.line(0, 11, 14, 4, bone, 2);
      bones.line(14, 4, 24, 2, bone, 2);

      for (double[] t : tips) {
         if (t[0] > 0.0) {
            bones.line(24, 2, (int)t[0], (int)t[1], bone, 1);
         }
      }

      bones.set(24, 1, bone);
      bones.set(25, 0, bone);
      bones.set(23, 0, bone);
      if (dragon) {
         int horn = -1517392;

         for (int xxxx = 2; xxxx < 23; xxxx += 4) {
            int y = (int)Math.round(11.0 - (xxxx < 14 ? xxxx * 0.5 : 7.0 + (xxxx - 14) * 0.2)) - 1;
            bones.set(xxxx, y, horn);
            bones.set(xxxx + 1, y - 1, horn);
         }

         bones.set(26, 0, horn);
         bones.set(27, 1, horn);
      }

      List<WingModel.Layer> layers = new ArrayList<>();
      layers.add(new WingModel.Layer(mem, glow, 0, 1));
      layers.add(new WingModel.Layer(bones, null, 1, 2));
      return new WingModel(layers, new int[]{14, 24}, 11, 1.0F, 1.1F, 1.1F, null);
   }

   public static WingModel butterfly(String kind) {
      boolean luna = kind.equals("luna");
      int w = 44;
      int h = luna ? 52 : 40;
      VoxelModel.Grid g = new VoxelModel.Grid(w, h);
      VoxelModel.Grid glow = new VoxelModel.Grid(w, h);
      g.polygon(1, 1.0, 13.0, 10.0, 2.0, 28.0, 0.0, 42.0, 4.0, 40.0, 14.0, 30.0, 21.0, 12.0, 22.0, 2.0, 18.0);
      g.ellipse(13.0, 28.0, 12.5, 10.5, 1);
      if (luna) {
         g.polygon(1, 8.0, 34.0, 14.0, 36.0, 9.0, 50.0, 5.0, 49.0);
      }

      int veins;
      int border;
      int inner;
      int outer;
      int spot;
      switch (kind) {
         case "monarch":
            veins = -15594488;
            border = -15331830;
            inner = -24512;
            outer = -2074086;
            spot = -1;
            break;
         case "luna":
            veins = -9790886;
            border = -11634108;
            inner = -2097182;
            outer = -7349088;
            spot = -11654;
            break;
         case "nebula":
            veins = -15070674;
            border = -15989224;
            inner = -34087;
            outer = -12968310;
            spot = -1;
            break;
         default:
            veins = -16118230;
            border = -16250340;
            inner = -8396545;
            outer = -14787864;
            spot = -1;
      }

      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            if (g.filled(x, y)) {
               double d = Math.hypot(x - 1, y - 18) / 40.0;
               g.set(x, y, mix(inner, outer, d * 1.35));
            }
         }
      }

      VoxelModel.Grid veinLines = new VoxelModel.Grid(w, h);

      for (int a = 0; a < 7; a++) {
         double ang = Math.toRadians(-62 + a * 22);
         veinLines.line(1, 18, 1 + (int)Math.round(Math.cos(ang) * 44.0), 18 + (int)Math.round(Math.sin(ang) * 26.0), veins, 1);
      }

      for (int y = 0; y < h; y++) {
         for (int xx = 0; xx < w; xx++) {
            if (veinLines.filled(xx, y) && g.filled(xx, y)) {
               g.set(xx, y, veins);
            }
         }
      }

      VoxelModel.Grid copy = new VoxelModel.Grid(w, h);

      for (int y = 0; y < h; y++) {
         for (int xxx = 0; xxx < w; xxx++) {
            copy.set(xxx, y, g.get(xxx, y));
         }
      }

      for (int y = 0; y < h; y++) {
         for (int xxx = 0; xxx < w; xxx++) {
            if (copy.filled(xxx, y)) {
               boolean nearEdge = false;

               for (int dy = -2; dy <= 2 && !nearEdge; dy++) {
                  for (int dx = -2; dx <= 2; dx++) {
                     if (!copy.filled(xxx + dx, y + dy)) {
                        nearEdge = true;
                        break;
                     }
                  }
               }

               if (nearEdge && !kind.equals("luna")) {
                  g.set(xxx, y, border);
                  if (hash(xxx, y, 2) % 9 == 0 && copy.filled(xxx - 2, y) && copy.filled(xxx + 2, y) && copy.filled(xxx, y - 2) && copy.filled(xxx, y + 2)) {
                     g.set(xxx, y, spot);
                  }
               }
            }
         }
      }

      g.outline(border);
      if (kind.equals("luna")) {
         g.ellipse(14.0, 28.0, 3.2, 3.2, -8774102);
         g.ellipse(14.0, 28.0, 2.0, 2.0, spot);
         g.ellipse(24.0, 11.0, 2.4, 2.4, -8774102);
         g.ellipse(24.0, 11.0, 1.3, 1.3, spot);
         glow.set(14, 28, spot);
         glow.set(24, 11, spot);
      } else if (kind.equals("morpho") || kind.equals("nebula")) {
         for (int y = 0; y < h; y++) {
            for (int xxxx = 0; xxxx < w; xxxx++) {
               if (g.filled(xxxx, y) && g.get(xxxx, y) != border && g.get(xxxx, y) != veins && hash(xxxx, y, 7) % 17 == 0) {
                  glow.set(xxxx, y, kind.equals("nebula") ? (hash(xxxx, y, 3) % 3 == 0 ? -8054 : -1) : -4656897);
               }
            }
         }
      }

      List<WingModel.Layer> layers = new ArrayList<>();
      layers.add(new WingModel.Layer(g, glow, 0, 1));
      return new WingModel(layers, new int[]{15, 30}, 14, 0.92F, 1.5F, 0.6F, null);
   }

   public static WingModel crystal() {
      int w = 62;
      int h = 54;
      VoxelModel.Grid g = new VoxelModel.Grid(w, h);
      VoxelModel.Grid glow = new VoxelModel.Grid(w, h);
      double[][] shards = new double[][]{{-40.0, 40.0, 5.0}, {-22.0, 38.0, 5.6}, {-3.0, 34.0, 5.4}, {17.0, 28.0, 4.8}, {37.0, 21.0, 4.0}, {56.0, 14.0, 3.2}};
      int[] light = new int[]{-1642241, -3547905};
      int[] dark = new int[]{-7427856, -9467688};
      int i = 0;

      for (double[] s : shards) {
         double a = Math.toRadians(s[0]);
         double len = s[1] * 0.76;
         double wd = s[2] * 1.35;
         double bx = 1.0;
         double by = 19.0;
         double tx = bx + Math.cos(a) * len * 1.6;
         double ty = by + Math.sin(a) * len;
         double mxp = bx + Math.cos(a) * len * 0.75;
         double myp = by + Math.sin(a) * len * 0.47;
         double nx = -Math.sin(a) * wd;
         double ny = Math.cos(a) * wd * 0.8;
         VoxelModel.Grid left = new VoxelModel.Grid(w, h);
         VoxelModel.Grid right = new VoxelModel.Grid(w, h);
         left.polygon(dark[i % 2], bx, by, mxp + nx, myp + ny, tx, ty);
         right.polygon(light[i % 2], bx, by, tx, ty, mxp - nx, myp - ny);
         paste(g, left);
         paste(g, right);
         glow.set((int)Math.round(tx), (int)Math.round(ty), -1);
         i++;
      }

      g.outline(-12957056);

      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            if (g.filled(x, y) && hash(x, y, 5) % 37 == 0 && g.get(x, y) != -12957056) {
               glow.set(x, y, -1);
            }
         }
      }

      List<WingModel.Layer> layers = new ArrayList<>();
      layers.add(new WingModel.Layer(g, glow, 0, 2));
      return new WingModel(layers, new int[]{19, 38}, 19, 0.75F, 0.6F, 0.6F, null);
   }

   public static WingModel circuit() {
      int w = 47;
      int h = 36;
      VoxelModel.Grid g = new VoxelModel.Grid(w, h);
      VoxelModel.Grid glow = new VoxelModel.Grid(w, h);
      VoxelModel.Grid frame = new VoxelModel.Grid(w, h);
      double[][] plates = new double[][]{
         {0.0, 7.0, 18.0, 2.0, 46.0, 3.0, 38.0, 11.0, 6.0, 13.0},
         {0.0, 14.0, 17.0, 12.0, 41.0, 14.0, 32.0, 22.0, 4.0, 21.0},
         {0.0, 22.0, 15.0, 22.0, 34.0, 25.0, 26.0, 32.0, 3.0, 29.0}
      };
      int[] metal = new int[]{-12828080, -11906462, -13354426};

      for (int i = 0; i < plates.length; i++) {
         VoxelModel.Grid p = new VoxelModel.Grid(w, h);
         p.polygon(metal[i], plates[i]);

         for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
               if (p.filled(x, y)) {
                  p.set(x, y, mix(metal[i], -14802648, y / 50.0 + (x % 7 == 0 ? 0.15 : 0.0)));
               }
            }
         }

         p.outline(-15329250);
         paste(g, p);
      }

      frame.line(0, 7, 18, 2, -10853774, 2);
      frame.line(18, 2, 46, 3, -10853774, 2);
      int[][] traces = new int[][]{{3, 9, 34, 6}, {3, 16, 31, 15}, {3, 24, 24, 26}, {12, 6, 12, 28}, {24, 5, 24, 18}};

      for (int[] t : traces) {
         VoxelModel.Grid line = new VoxelModel.Grid(w, h);
         line.line(t[0], t[1], t[2], t[3], 1, 1);

         for (int y = 0; y < h; y++) {
            for (int xx = 0; xx < w; xx++) {
               if (line.filled(xx, y) && g.filled(xx, y)) {
                  glow.set(xx, y, -12716545);
               }
            }
         }
      }

      for (int[] r : new int[][]{{5, 10}, {20, 7}, {36, 8}, {6, 18}, {28, 17}, {8, 25}, {20, 27}}) {
         glow.set(r[0], r[1], -4654081);
      }

      List<WingModel.Layer> layers = new ArrayList<>();
      layers.add(new WingModel.Layer(g, glow, 0, 2));
      layers.add(new WingModel.Layer(frame, null, 2, 1));
      return new WingModel(layers, new int[]{17, 30}, 8, 1.0F, 0.5F, 0.7F, null);
   }

   public static WingModel leaves() {
      int w = 62;
      int h = 62;
      VoxelModel.Grid g = new VoxelModel.Grid(w, h);
      VoxelModel.Grid ribs = new VoxelModel.Grid(w, h);
      double[][] leaves = new double[][]{{-30.0, 56.0, 10.0}, {-10.0, 52.0, 10.5}, {10.0, 44.0, 10.0}, {30.0, 34.0, 8.6}, {50.0, 24.0, 7.0}, {68.0, 16.0, 5.4}};
      int[] cols = new int[]{-12613042, -10834334, -11624870, -9649542, -11032474, -11888552};
      int i = 0;

      for (double[] l : leaves) {
         double a = Math.toRadians(l[0]);
         double len = l[1];
         double wd = l[2];
         double bx = 1.0;
         double by = 26.0;
         int n = 30;
         double[] pts = new double[n * 4];

         for (int k = 0; k < n; k++) {
            double s = (double)k / (n - 1);
            double half = Math.pow(Math.sin(Math.PI * s), 0.8) * wd / 2.0 * (1.0 + 0.12 * Math.sin(s * 40.0));
            double px = bx + Math.cos(a) * len * s;
            double py = by + Math.sin(a) * len * s * 0.85;
            pts[k * 2] = px - Math.sin(a) * half;
            pts[k * 2 + 1] = py + Math.cos(a) * half * 0.85;
            pts[(2 * n - 1 - k) * 2] = px + Math.sin(a) * half;
            pts[(2 * n - 1 - k) * 2 + 1] = py - Math.cos(a) * half * 0.85;
         }

         VoxelModel.Grid leaf = new VoxelModel.Grid(w, h);
         leaf.polygon(cols[i], pts);

         for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
               if (leaf.filled(x, y)) {
                  double s = ((x - bx) * Math.cos(a) + (y - by) * Math.sin(a)) / len;
                  leaf.set(x, y, mix(cols[i], -4198204, Math.max(0.0, s - 0.55)));
               }
            }
         }

         leaf.outline(-14796252);
         paste(g, leaf);
         int tx = (int)Math.round(bx + Math.cos(a) * len * 0.92);
         int ty = (int)Math.round(by + Math.sin(a) * len * 0.92 * 0.85);
         ribs.line((int)bx, (int)by, tx, ty, -13735368, 1);

         for (int v = 1; v < 5; v++) {
            double s = v / 5.5;
            int vx = (int)Math.round(bx + Math.cos(a) * len * s);
            int vy = (int)Math.round(by + Math.sin(a) * len * s * 0.85);
            ribs.line(vx, vy, vx + (int)Math.round(Math.cos(a + 0.8) * wd * 0.4), vy + (int)Math.round(Math.sin(a + 0.8) * wd * 0.4), -13735368, 1);
            ribs.line(vx, vy, vx + (int)Math.round(Math.cos(a - 0.8) * wd * 0.4), vy + (int)Math.round(Math.sin(a - 0.8) * wd * 0.4), -13735368, 1);
         }

         i++;
      }

      VoxelModel.Grid veinsOnLeaf = new VoxelModel.Grid(w, h);

      for (int y = 0; y < h; y++) {
         for (int xx = 0; xx < w; xx++) {
            if (ribs.filled(xx, y) && g.filled(xx, y)) {
               veinsOnLeaf.set(xx, y, ribs.get(xx, y));
            }
         }
      }

      List<WingModel.Layer> layers = new ArrayList<>();
      layers.add(new WingModel.Layer(g, null, 0, 1));
      layers.add(new WingModel.Layer(veinsOnLeaf, null, 1, 1));
      return new WingModel(layers, new int[]{20, 38}, 26, 0.78F, 1.0F, 0.8F, null);
   }

   public static WingModel sakura() {
      return feathered(
         new WingDesigns.Feathers(
               new int[]{-4173698, -22833, -3849}, new int[]{-4173698, -18212, -2822}, new int[]{-5223820, -28728, -10518}, -2065746, -10864086
            )
            .blossoms(),
         null
      );
   }

   public static WingModel fairy() {
      int w = 40;
      int h = 44;
      VoxelModel.Grid g = new VoxelModel.Grid(w, h);
      VoxelModel.Grid glow = new VoxelModel.Grid(w, h);
      g.polygon(1, 1.0, 12.0, 14.0, 3.0, 30.0, 0.0, 39.0, 3.0, 32.0, 9.0, 14.0, 17.0, 2.0, 17.0);
      g.polygon(1, 1.0, 19.0, 12.0, 22.0, 18.0, 32.0, 14.0, 42.0, 9.0, 40.0, 3.0, 30.0);

      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            if (g.filled(x, y)) {
               g.set(x, y, mix(-1638405, -6297360, Math.hypot(x, y - 16) / 40.0));
            }
         }
      }

      int vein = -9455416;
      g.line(1, 15, 38, 3, vein, 1);
      g.line(1, 15, 28, 8, vein, 1);
      g.line(1, 15, 20, 14, vein, 1);
      g.line(1, 19, 14, 40, vein, 1);
      g.line(1, 19, 16, 30, vein, 1);
      g.outline(-10835780);

      for (int y = 0; y < h; y++) {
         for (int xx = 0; xx < w; xx++) {
            if (g.get(xx, y) == -10835780) {
               glow.set(xx, y, -3604481);
            }
         }
      }

      List<WingModel.Layer> layers = new ArrayList<>();
      layers.add(new WingModel.Layer(g, glow, 0, 1));
      return new WingModel(layers, new int[]{13, 26}, 15, 0.9F, 1.6F, 0.4F, null);
   }

   public static WingModel bee() {
      int w = 40;
      int h = 40;
      VoxelModel.Grid g = new VoxelModel.Grid(w, h);
      g.polygon(1, 1.0, 12.0, 12.0, 2.0, 30.0, 1.0, 38.0, 6.0, 30.0, 13.0, 12.0, 17.0, 1.0, 16.0);
      g.polygon(1, 1.0, 18.0, 11.0, 20.0, 20.0, 25.0, 22.0, 33.0, 15.0, 35.0, 5.0, 28.0, 1.0, 22.0);

      for (int y = 0; y < h; y++) {
         for (int x = 0; x < w; x++) {
            if (g.filled(x, y)) {
               g.set(x, y, mix(-1, -2299662, Math.hypot(x, y - 16) / 36.0));
            }
         }
      }

      int dark = -15067104;
      g.line(1, 14, 36, 6, dark, 1);
      g.line(12, 10, 26, 13, dark, 1);
      g.line(1, 20, 18, 31, dark, 1);
      g.line(9, 22, 15, 33, dark, 1);
      g.outline(dark);
      new VoxelModel.Grid(w, h);

      for (int y = 0; y < h; y++) {
         for (int xx = 0; xx < w; xx++) {
            if (g.get(xx, y) == dark) {
               g.thick(xx, y, 2);
            }
         }
      }

      List<WingModel.Layer> layers = new ArrayList<>();
      layers.add(new WingModel.Layer(g, null, 0, 1));
      return new WingModel(layers, new int[]{13, 26}, 15, 0.9F, 1.7F, 0.35F, null);
   }

   public static WingModel skeletal() {
      int w = 47;
      int h = 38;
      VoxelModel.Grid g = new VoxelModel.Grid(w, h);
      int bone = -1449784;
      int dark = -4674418;

      for (int i = 0; i < ARM.length - 1; i++) {
         g.line((int)ARM[i][0], (int)ARM[i][1], (int)ARM[i + 1][0], (int)ARM[i + 1][1], bone, 2);
      }

      for (double[] j : ARM) {
         g.ellipse(j[0], j[1] + 0.5, 1.8, 1.8, dark);
      }

      for (int k = 0; k < 9; k++) {
         double u = 0.08 + k * 0.105;
         double[] p = along(ARM, u);
         double ang = Math.toRadians(95.0 - k * 7.5);
         double len = 12.0 + 8.0 * Math.sin(Math.PI * (k + 0.5) / 9.0);
         int ex = (int)Math.round(p[0] + Math.cos(ang) * len);
         int ey = (int)Math.round(p[1] + Math.sin(ang) * len);
         g.line((int)Math.round(p[0]), (int)Math.round(p[1]) + 1, ex, ey, bone, 1);
         g.ellipse(ex + 0.5, ey + 0.5, 1.1, 1.1, dark);
      }

      VoxelModel.Grid glow = new VoxelModel.Grid(w, h);
      glow.set(13, 4, -8585288);
      glow.set(27, 2, -8585288);
      List<WingModel.Layer> layers = new ArrayList<>();
      layers.add(new WingModel.Layer(g, glow, 0, 2));
      return new WingModel(layers, new int[]{13, 27}, 11, 1.0F, 0.8F, 1.0F, null);
   }

   public static WingModel build(String id) {
      return switch (id) {
         case "moonlit" -> feathered(
            new WingDesigns.Feathers(
                  new int[]{-14805448, -11846262, -4807425},
                  new int[]{-14542272, -10794086, -6517520},
                  new int[]{-14016440, -8622849, -2503425},
                  -14016440,
                  -15068624
               )
               .sparkle(-1, 30),
            null
         );
         case "frost" -> feathered(
            new WingDesigns.Feathers(
                  new int[]{-10844504, -7421210, -721921}, new int[]{-10844504, -5844242, -984321}, new int[]{-9529160, -3741958, -1}, -9529160, -9529160
               )
               .sparkle(-1640705, 40),
            null
         );
         case "raven" -> feathered(
            new WingDesigns.Feathers(
                  new int[]{-16382196, -15394524, -13747098},
                  new int[]{-16382196, -15131092, -13351558},
                  new int[]{-16118764, -14538696, -11903860},
                  -14011056,
                  -16118764
               )
               .pointed(),
            null
         );
         case "dusk" -> feathered(
            new WingDesigns.Feathers(
               new int[]{-12968370, -7717234, -24765}, new int[]{-12968370, -6271350, -18325}, new int[]{-14019008, -10798438, -28728}, -11916706, -14019008
            ),
            null
         );
         case "phoenix" -> feathered(
            new WingDesigns.Feathers(
                  new int[]{-9823728, -1550038, -11654}, new int[]{-8771052, -24765, -3920}, new int[]{-7718376, -14249, -2352}, -11654, -7718376
               )
               .glowTips()
               .pointed()
               .length(1.1F),
            null
         );
         case "angel" -> feathered(
            new WingDesigns.Feathers(new int[]{-3159880, -724502, -1}, new int[]{-2962242, -461072, -1}, new int[]{-2567482, -1, -1}, -1777966, -856348)
               .angelic(),
            null
         );
         case "owl" -> feathered(
            new WingDesigns.Feathers(
               new int[]{-12966380, -8759756, -2571616},
               new int[]{-12966380, -7707584, -2044758},
               new int[]{-11914720, -6260656, -1517896},
               -10863068,
               -11914720
            ),
            null
         );
         case "storm" -> membrane(-15065562, -12958632, -14933458, -10819329, false);
         case "nebula" -> butterfly("nebula");
         case "starlight" -> feathered(
            new WingDesigns.Feathers(
                  new int[]{-15854016, -14270326, -1511169},
                  new int[]{-15721912, -13742950, -2234113},
                  new int[]{-15854016, -14799250, -9664808},
                  -7427856,
                  -1511169
               )
               .angelic()
               .sparkle(-1, 11)
               .glowTips()
               .length(1.05F),
            feathered(
               new WingDesigns.Feathers(
                     new int[]{-15854016, -14270326, -1511169},
                     new int[]{-15721912, -13742950, -2234113},
                     new int[]{-15854016, -14799250, -9664808},
                     -7427856,
                     -1511169
                  )
                  .angelic()
                  .sparkle(-1, 11)
                  .length(0.82F),
               null
            )
         );
         case "seraph" -> feathered(
            new WingDesigns.Feathers(new int[]{-2699850, -593176, -1}, new int[]{-2568004, -329745, -1}, new int[]{-2304830, -1, -522}, -1515576, -6496)
               .angelic()
               .sparkle(-2872, 70)
               .length(1.1F),
            feathered(
               new WingDesigns.Feathers(new int[]{-2699850, -593176, -1}, new int[]{-2568004, -329745, -1}, new int[]{-2304830, -1, -522}, -1515576, -6496)
                  .angelic()
                  .length(0.85F),
               null
            )
         );
         case "fallen" -> feathered(
            new WingDesigns.Feathers(
                  new int[]{-16448249, -15395556, -8777182},
                  new int[]{-16448249, -14935004, -11908522},
                  new int[]{-16119282, -14013900, -10855834},
                  -12961210,
                  -16119282
               )
               .pointed()
               .sparkle(-45747, 60),
            null
         );
         case "copper" -> feathered(
            new WingDesigns.Feathers(
               new int[]{0xFF5A2E16, 0xFFB0643A, 0xFF62B89C},
               new int[]{0xFF5A2E16, 0xFFC0744A, 0xFF7FC6AA},
               new int[]{0xFF4E2814, 0xFFCC8656, 0xFFE2A272},
               0xFF3E2010,
               0xFF4E2814
            ),
            null
         );
         case "spectral" -> feathered(
            new WingDesigns.Feathers(
                  new int[]{0xFF1C3640, 0xFF5CC4CC, 0xFFD2FFFF},
                  new int[]{0xFF1C3640, 0xFF6ED0D6, 0xFFE0FFFF},
                  new int[]{0xFF183038, 0xFF8ADCE0, 0xFFF0FFFF},
                  0xFF9AE6EA,
                  0xFF183038
               )
               .angelic()
               .glowTips()
               .sparkle(0xFFC8FFFF, 25),
            null
         );
         case "bee" -> bee();
         case "void" -> membrane(-15857128, -14016950, -15594462, -4745985, false);
         case "dragon" -> membrane(-14018030, -9795014, -13743582, 0, true);
         case "demon" -> membrane(-15595512, -5235152, -11924976, -38342, false);
         case "monarch", "morpho", "luna" -> butterfly(id);
         case "crystal" -> crystal();
         case "circuit" -> circuit();
         case "verdant" -> leaves();
         case "sakura" -> sakura();
         case "fairy" -> fairy();
         default -> skeletal();
      };
   }

   public static final class Feathers {
      int[] primaries;
      int[] secondaries;
      int[] coverts;
      int shaft;
      int arm;
      int sparkle;
      int sparkleEvery;
      boolean glowTips;
      boolean pointed;
      float length = 1.0F;
      boolean angelic;
      boolean blossoms;

      Feathers(int[] primaries, int[] secondaries, int[] coverts, int shaft, int arm) {
         this.primaries = primaries;
         this.secondaries = secondaries;
         this.coverts = coverts;
         this.shaft = shaft;
         this.arm = arm;
      }

      WingDesigns.Feathers sparkle(int c, int every) {
         this.sparkle = c;
         this.sparkleEvery = every;
         return this;
      }

      WingDesigns.Feathers glowTips() {
         this.glowTips = true;
         return this;
      }

      WingDesigns.Feathers pointed() {
         this.pointed = true;
         return this;
      }

      WingDesigns.Feathers length(float f) {
         this.length = f;
         return this;
      }

      WingDesigns.Feathers blossoms() {
         this.blossoms = true;
         return this;
      }

      WingDesigns.Feathers angelic() {
         this.angelic = true;
         return this;
      }
   }
}
