package com.nightshade.cosmetic;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;

public final class VoxelModel {
   private final float[] quads;
   private final int count;
   public final int minX;
   public final int maxX;
   public final int minY;
   public final int maxY;
   public final int[][] front;
   public final int[] cells;

   private VoxelModel(float[] quads, int count, int minX, int maxX, int minY, int maxY, int[][] front, int[] cells) {
      this.cells = cells;
      this.quads = quads;
      this.count = count;
      this.minX = minX;
      this.maxX = maxX;
      this.minY = minY;
      this.maxY = maxY;
      this.front = front;
   }

   public int quadCount() {
      return this.count;
   }

   public static VoxelModel.Builder builder() {
      return new VoxelModel.Builder();
   }

   public void render(Pose pose, VertexConsumer vc, int light, int overlay, float unit, float alpha) {
      this.render(pose, vc, light, overlay, unit, unit, alpha);
   }

   public void render(Pose pose, VertexConsumer vc, int light, int overlay, float unit, float unitZ, float alpha) {
      float[] q = this.quads;

      for (int i = 0; i < this.count; i++) {
         int o = i * 16;
         int c = Float.floatToRawIntBits(q[o + 15]);
         int a = Math.round((c >>> 24 & 0xFF) * alpha);
         int argb = a << 24 | c & 16777215;
         float nx = q[o + 12];
         float ny = q[o + 13];
         float nz = q[o + 14];

         for (int v = 0; v < 4; v++) {
            vc.addVertex(pose, q[o + v * 3] * unit, q[o + v * 3 + 1] * unit, q[o + v * 3 + 2] * unitZ)
               .setColor(argb)
               .setUv(0.5F, 0.5F)
               .setOverlay(overlay)
               .setLight(light)
               .setNormal(pose, nx, ny, nz);
         }
      }
   }

   public static final class Builder {
      private final Map<Long, Integer> cells = new HashMap<>();

      private static long key(int x, int y, int z) {
         return (long)(x + 512) << 40 | (long)(y + 512) << 20 | z + 512;
      }

      public VoxelModel.Builder set(int x, int y, int z, int argb) {
         if (argb >>> 24 == 0) {
            this.cells.remove(key(x, y, z));
         } else {
            this.cells.put(key(x, y, z), argb);
         }

         return this;
      }

      public boolean has(int x, int y, int z) {
         return this.cells.containsKey(key(x, y, z));
      }

      public VoxelModel.Builder box(int x0, int y0, int z0, int x1, int y1, int z1, int argb) {
         for (int x = x0; x <= x1; x++) {
            for (int y = y0; y <= y1; y++) {
               for (int z = z0; z <= z1; z++) {
                  this.set(x, y, z, argb);
               }
            }
         }

         return this;
      }

      public VoxelModel.Builder extrude(VoxelModel.Grid g, int ox, int oy, int z0, int depth) {
         for (int y = 0; y < g.h; y++) {
            for (int x = 0; x < g.w; x++) {
               int c = g.get(x, y);
               if (c != 0) {
                  int d = g.depth(x, y) > 0 ? g.depth(x, y) : depth;

                  for (int z = 0; z < d; z++) {
                     this.set(ox + x, oy + y, z0 + z, c);
                  }
               }
            }
         }

         return this;
      }

      public VoxelModel build() {
         int n = 0;
         float[] buf = new float[Math.max(16, this.cells.size() * 6 * 16)];
         int minX = Integer.MAX_VALUE;
         int maxX = Integer.MIN_VALUE;
         int minY = Integer.MAX_VALUE;
         int maxY = Integer.MIN_VALUE;

         for (Entry<Long, Integer> e : this.cells.entrySet()) {
            long k = e.getKey();
            int x = (int)(k >> 40 & 1048575L) - 512;
            int y = (int)(k >> 20 & 1048575L) - 512;
            int z = (int)(k & 1048575L) - 512;
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
            int c = e.getValue();
            if (!this.has(x - 1, y, z)) {
               n = face(buf, n, c, -1.0F, 0.0F, 0.0F, x, y, z, x, y + 1, z, x, y + 1, z + 1, x, y, z + 1);
            }

            if (!this.has(x + 1, y, z)) {
               n = face(buf, n, c, 1.0F, 0.0F, 0.0F, x + 1, y, z + 1, x + 1, y + 1, z + 1, x + 1, y + 1, z, x + 1, y, z);
            }

            if (!this.has(x, y - 1, z)) {
               n = face(buf, n, c, 0.0F, -1.0F, 0.0F, x, y, z + 1, x + 1, y, z + 1, x + 1, y, z, x, y, z);
            }

            if (!this.has(x, y + 1, z)) {
               n = face(buf, n, c, 0.0F, 1.0F, 0.0F, x, y + 1, z, x + 1, y + 1, z, x + 1, y + 1, z + 1, x, y + 1, z + 1);
            }

            if (!this.has(x, y, z - 1)) {
               n = face(buf, n, c, 0.0F, 0.0F, -1.0F, x + 1, y, z, x + 1, y + 1, z, x, y + 1, z, x, y, z);
            }

            if (!this.has(x, y, z + 1)) {
               n = face(buf, n, c, 0.0F, 0.0F, 1.0F, x, y, z + 1, x, y + 1, z + 1, x + 1, y + 1, z + 1, x + 1, y, z + 1);
            }
         }

         if (this.cells.isEmpty()) {
            maxY = 0;
            minY = 0;
            maxX = 0;
            minX = 0;
         }

         int[][] front = new int[maxX - minX + 1][maxY - minY + 1];
         int[][] frontZ = new int[maxX - minX + 1][maxY - minY + 1];

         for (Entry<Long, Integer> e : this.cells.entrySet()) {
            long kx = e.getKey();
            int xx = (int)(kx >> 40 & 1048575L) - 512 - minX;
            int yx = (int)(kx >> 20 & 1048575L) - 512 - minY;
            int zx = (int)(kx & 1048575L) - 512;
            if (front[xx][yx] == 0 || zx < frontZ[xx][yx]) {
               front[xx][yx] = e.getValue();
               frontZ[xx][yx] = zx;
            }
         }

         float[] out = new float[n * 16];
         System.arraycopy(buf, 0, out, 0, out.length);
         int[] list = new int[this.cells.size() * 4];
         int li = 0;

         for (Entry<Long, Integer> ex : this.cells.entrySet()) {
            long kx = ex.getKey();
            list[li++] = (int)(kx >> 40 & 1048575L) - 512;
            list[li++] = (int)(kx >> 20 & 1048575L) - 512;
            list[li++] = (int)(kx & 1048575L) - 512;
            list[li++] = ex.getValue();
         }

         return new VoxelModel(out, n, minX, maxX, minY, maxY, front, list);
      }

      private static int face(float[] b, int n, int c, float nx, float ny, float nz, float... p) {
         int o = n * 16;
         System.arraycopy(p, 0, b, o, 12);
         b[o + 12] = nx;
         b[o + 13] = ny;
         b[o + 14] = nz;
         b[o + 15] = Float.intBitsToFloat(c);
         return n + 1;
      }
   }

   public static final class Grid {
      public final int w;
      public final int h;
      private final int[] px;
      private final int[] dp;

      public Grid(int w, int h) {
         this.w = w;
         this.h = h;
         this.px = new int[w * h];
         this.dp = new int[w * h];
      }

      public boolean in(int x, int y) {
         return x >= 0 && y >= 0 && x < this.w && y < this.h;
      }

      public int get(int x, int y) {
         return this.in(x, y) ? this.px[y * this.w + x] : 0;
      }

      public void set(int x, int y, int c) {
         if (this.in(x, y)) {
            this.px[y * this.w + x] = c;
         }
      }

      public int depth(int x, int y) {
         return this.in(x, y) ? this.dp[y * this.w + x] : 0;
      }

      public void thick(int x, int y, int d) {
         if (this.in(x, y) && this.get(x, y) != 0) {
            this.dp[y * this.w + x] = d;
         }
      }

      public boolean filled(int x, int y) {
         return this.get(x, y) != 0;
      }

      public void outline(int c) {
         int[] copy = (int[])this.px.clone();

         for (int y = 0; y < this.h; y++) {
            for (int x = 0; x < this.w; x++) {
               if (copy[y * this.w + x] != 0
                  && (this.edge(copy, x - 1, y) || this.edge(copy, x + 1, y) || this.edge(copy, x, y - 1) || this.edge(copy, x, y + 1))) {
                  this.px[y * this.w + x] = c;
               }
            }
         }
      }

      private boolean edge(int[] copy, int x, int y) {
         return !this.in(x, y) || copy[y * this.w + x] == 0;
      }

      public void line(int x0, int y0, int x1, int y1, int c, int thickness) {
         int dx = Math.abs(x1 - x0);
         int sx = x0 < x1 ? 1 : -1;
         int dy = -Math.abs(y1 - y0);
         int sy = y0 < y1 ? 1 : -1;
         int err = dx + dy;

         while (true) {
            for (int t = 0; t < thickness; t++) {
               this.set(x0, y0 + t, c);
            }

            if (x0 == x1 && y0 == y1) {
               return;
            }

            int e2 = 2 * err;
            if (e2 >= dy) {
               err += dy;
               x0 += sx;
            }

            if (e2 <= dx) {
               err += dx;
               y0 += sy;
            }
         }
      }

      public void ellipse(double cx, double cy, double rx, double ry, int c) {
         for (int y = 0; y < this.h; y++) {
            for (int x = 0; x < this.w; x++) {
               double ex = (x + 0.5 - cx) / rx;
               double ey = (y + 0.5 - cy) / ry;
               if (ex * ex + ey * ey <= 1.0) {
                  this.set(x, y, c);
               }
            }
         }
      }

      public void polygon(int c, double... pts) {
         int n = pts.length / 2;

         for (int y = 0; y < this.h; y++) {
            for (int x = 0; x < this.w; x++) {
               double px0 = x + 0.5;
               double py0 = y + 0.5;
               boolean inside = false;
               int i = 0;

               for (int j = n - 1; i < n; j = i++) {
                  double xi = pts[i * 2];
                  double yi = pts[i * 2 + 1];
                  double xj = pts[j * 2];
                  double yj = pts[j * 2 + 1];
                  if (yi > py0 != yj > py0 && px0 < (xj - xi) * (py0 - yi) / (yj - yi) + xi) {
                     inside = !inside;
                  }
               }

               if (inside) {
                  this.set(x, y, c);
               }
            }
         }
      }

      public VoxelModel.Grid columns(int from, int to) {
         VoxelModel.Grid g = new VoxelModel.Grid(to - from, this.h);

         for (int y = 0; y < this.h; y++) {
            for (int x = from; x < to; x++) {
               g.set(x - from, y, this.get(x, y));
               if (this.depth(x, y) > 0) {
                  g.dp[y * g.w + (x - from)] = this.depth(x, y);
               }
            }
         }

         return g;
      }
   }
}
