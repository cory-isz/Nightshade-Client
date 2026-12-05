package com.nightshade.cosmetic;

import java.util.IdentityHashMap;
import java.util.Map;

public final class WingPose {
   public static final float ROOT_X = 3.5F;
   public static final float ROOT_Y = 1.0F;
   private static final double HEAD_HALF = 4.6;
   private static final double HEAD_H = 8.6;
   private static final Map<WingModel, Float> CLEARANCE = new IdentityHashMap<>();
   public static float SPREAD_SWEEP = 12.0F;
   public static float SPREAD_DROP = -4.0F;
   public float sweep;
   public float drop;
   public float bend;

   public static WingPose of(WingModel w, float open, float speed, float wave, float bendWave, boolean fallFlying) {
      WingPose p = new WingPose();
      float e = open * open * (3.0F - 2.0F * open);
      float amp = (3.0F + 12.0F * e * e + 5.0F * speed * e * e) * w.flap;
      p.sweep = lerp(8.0F, SPREAD_SWEEP, e) + wave * amp * lerp(0.12F, 1.0F, e);
      p.drop = lerp(70.0F, SPREAD_DROP, e) + (fallFlying ? -6.0F : 0.0F);
      p.bend = lerp(8.0F, 8.0F + bendWave * amp * 0.6F, e) * w.bend;
      return p;
   }

   public static float zOffset(float open) {
      return 2.4F + 0.6F * (1.0F - open * open * (3.0F - 2.0F * open));
   }

   private static float lerp(float a, float b, float t) {
      return a + (b - a) * t;
   }

   public static synchronized float clearance(WingModel w) {
      Float c = CLEARANCE.get(w);
      if (c == null) {
         double need = Math.max(need(w, 0.0F, 1.0F, 0.0F), w.lower == null ? 0.0 : need(w.lower, 5.5F, 0.78F, 0.0F));
         c = need <= 0.0 ? 0.0F : (float)need + 0.3F;
         CLEARANCE.put(w, c);
      }

      return c;
   }

   public static int headHits(WingModel w, float extra) {
      int[] hits = new int[1];
      scan(w, 0.0F, 1.0F, extra, hits);
      if (w.lower != null) {
         scan(w.lower, 5.5F, 0.78F, extra, hits);
      }

      return hits[0];
   }

   private static double need(WingModel w, float dropPx, float scale, float extra) {
      return scan(w, dropPx, scale, extra, null);
   }

   private static double scan(WingModel w, float dropPx, float scale, float extra, int[] hits) {
      double need = 0.0;
      double unit = 0.4F * w.size * scale;
      double unitZ = 0.3F * scale;
      int[] c = w.cells;
      int n = w.start.length;

      for (int oi = 0; oi <= 8; oi++) {
         float open = oi / 8.0F;

         for (int sp = 0; sp <= 1; sp++) {
            for (int wi = -4; wi <= 4; wi++) {
               for (int bi = -2; bi <= 2; bi++) {
                  WingPose p = of(w, open, sp, wi / 4.0F, bi / 2.0F, false);
                  double[][] seg = new double[n][];
                  seg[0] = mul(tr(3.5, 1.0F + dropPx + extra, zOffset(open)), mul(ry(-p.sweep), mul(rz(p.drop), tr(0.0, -w.anchorY * unit, 0.0))));

                  for (int s = 1; s < n; s++) {
                     seg[s] = mul(seg[s - 1], mul(tr((w.start[s] - w.start[s - 1]) * unit, 0.0, 0.0), ry(-p.bend * (s == 1 ? 0.45F : 0.6F))));
                  }

                  for (int i = 0; i < c.length; i += 4) {
                     int x = c[i];
                     int y = c[i + 1];
                     int z = c[i + 2];
                     int s = 0;

                     while (s + 1 < n && x >= w.start[s + 1]) {
                        s++;
                     }

                     double[] m = seg[s];

                     for (int k = 0; k < 8; k++) {
                        double lx = (x - w.start[s] + (k & 1)) * unit;
                        double ly = (y + (k >> 1 & 1)) * unit;
                        double lz = (z + (k >> 2 & 1)) * unitZ;
                        double px = m[0] * lx + m[1] * ly + m[2] * lz + m[3];
                        double py = m[4] * lx + m[5] * ly + m[6] * lz + m[7];
                        double pz = m[8] * lx + m[9] * ly + m[10] * lz + m[11];
                        if (Math.abs(px) < 4.6 && py < 0.3) {
                           need = Math.max(need, 0.3 - py);
                           if (hits != null && (py > -8.6 || Math.abs(pz) < 4.6)) {
                              hits[0]++;
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      return need;
   }

   private static double[] mul(double[] a, double[] b) {
      double[] r = new double[16];

      for (int i = 0; i < 4; i++) {
         for (int j = 0; j < 4; j++) {
            double s = 0.0;

            for (int k = 0; k < 4; k++) {
               s += a[i * 4 + k] * b[k * 4 + j];
            }

            r[i * 4 + j] = s;
         }
      }

      return r;
   }

   private static double[] id() {
      double[] r = new double[16];
      r[0] = r[5] = r[10] = r[15] = 1.0;
      return r;
   }

   private static double[] tr(double x, double y, double z) {
      double[] r = id();
      r[3] = x;
      r[7] = y;
      r[11] = z;
      return r;
   }

   private static double[] ry(double deg) {
      double a = Math.toRadians(deg);
      double c = Math.cos(a);
      double s = Math.sin(a);
      double[] r = id();
      r[0] = c;
      r[2] = s;
      r[8] = -s;
      r[10] = c;
      return r;
   }

   private static double[] rz(double deg) {
      double a = Math.toRadians(deg);
      double c = Math.cos(a);
      double s = Math.sin(a);
      double[] r = id();
      r[0] = c;
      r[1] = -s;
      r[4] = s;
      r[5] = c;
      return r;
   }
}
