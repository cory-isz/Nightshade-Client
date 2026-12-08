package com.nightshade.cosmetic;

import java.util.ArrayList;
import java.util.List;

public final class Hats {
   public static final float UNIT = 0.03125F;

   private Hats() {
   }

   private static VoxelModel.Builder nb() {
      return VoxelModel.builder();
   }

   private static Shapes.Paint noise(int a, int b, int seed) {
      return (x, y, z) -> (((int)Math.floor(x) * 73856093 ^ (int)Math.floor(y) * 19349663 ^ (int)Math.floor(z) * 83492791 ^ seed) & 7) < 2 ? b : a;
   }

   private static void dome(VoxelModel.Builder b, double cx, double cy, double cz, double rx, double ry, double rz, Shapes.Paint p) {
      for (int x = (int)Math.floor(cx - rx); x <= Math.ceil(cx + rx); x++) {
         for (int y = (int)Math.floor(cy - ry); y < cy; y++) {
            for (int z = (int)Math.floor(cz - rz); z <= Math.ceil(cz + rz); z++) {
               double dx = (x + 0.5 - cx) / rx;
               double dy = (y + 0.5 - cy) / ry;
               double dz = (z + 0.5 - cz) / rz;
               if (dx * dx + dy * dy + dz * dz <= 1.0) {
                  b.set(x, y, z, p.at(x + 0.5, y + 0.5, z + 0.5));
               }
            }
         }
      }
   }

   public static Hats.Hat build(String id) {
      Hats.Hat h = new Hats.Hat();
      switch (id) {
         case "halo": {
            VoxelModel.Builder ring = nb();
            Shapes.torus(ring, 0.0, -24.0, 0.0, 6.2, 1.0, (xx, y, zx) -> Shapes.mix(-3408, -14249, (Math.atan2(zx, xx) + Math.PI) / (Math.PI * 2)));
            h.anim(ring, true, 3, 0.0F, 0.0F);
            break;
         }
         case "crown": {
            VoxelModel.Builder c = nb();
            Shapes.Paint gold = Shapes.shaded(-1522584, -24.0, -15.0);
            Shapes.cylinder(c, 0.0, 0.0, -18, -15, 9.4, 1.4, gold);

            for (int i = 0; i < 8; i++) {
               double a = i * Math.PI / 4.0;
               Shapes.cone(c, Math.cos(a) * 8.6, Math.sin(a) * 8.6, -19, i % 2 == 0 ? 6 : 4, 1.6, 0.4, 0.0, 0.0, gold);
            }

            VoxelModel.Builder cap = nb();
            dome(cap, 0.0, -17.0, 0.0, 7.4, 4.5, 7.4, Shapes.shaded(-5235152, -22.0, -17.0));
            h.add(cap).add(c);
            VoxelModel.Builder gems = nb();
            Shapes.sphere(gems, 0.0, -16.5, -9.6, 1.2, Shapes.solid(-1560502));
            Shapes.sphere(gems, -6.8, -16.5, -6.8, 1.0, Shapes.solid(-12737025));
            Shapes.sphere(gems, 6.8, -16.5, -6.8, 1.0, Shapes.solid(-12737025));
            Shapes.sphere(gems, 9.6, -16.5, 0.0, 1.0, Shapes.solid(-13703779));
            Shapes.sphere(gems, -9.6, -16.5, 0.0, 1.0, Shapes.solid(-13703779));
            Shapes.sphere(gems, 0.0, -25.5, 0.0, 1.3, Shapes.solid(-1));
            h.glow(gems);
            break;
         }
         case "wizard": {
            VoxelModel.Builder b = nb();
            Shapes.cylinder(b, 0.0, 0.0, -17, -16, 12.5, 0.0, Shapes.shaded(-14013842, -17.0, -16.0));
            Shapes.cone(b, 0.0, 0.0, -18, 20, 8.2, 0.6, 5.0, 4.0, Shapes.shaded(-13355894, -38.0, -18.0));
            VoxelModel.Builder band = nb();
            Shapes.cylinder(band, 0.0, 0.0, -20, -18, 8.6, 1.0, Shapes.solid(-1522584));
            VoxelModel.Builder stars = nb();
            double[][] st = new double[][]{{-5.0, -24.0, -5.0}, {4.0, -28.0, -4.0}, {-2.0, -32.0, -2.0}, {6.0, -22.0, 3.0}, {2.0, -35.0, 1.0}};

            for (double[] s : st) {
               Shapes.sphere(stars, s[0], s[1], s[2], 0.9, Shapes.solid(-8054));
            }

            Shapes.sphere(stars, 5.0, -38.0, 4.0, 1.3, Shapes.solid(-1));
            h.add(b).add(band).glow(stars);
            break;
         }
         case "top_hat": {
            VoxelModel.Builder b = nb();
            Shapes.cylinder(b, 0.0, 0.0, -17, -16, 12.0, 0.0, Shapes.shaded(-14803420, -17.0, -16.0));
            Shapes.cylinder(b, 0.0, 0.0, -30, -18, 7.8, 0.0, Shapes.shaded(-14277074, -30.0, -18.0));
            VoxelModel.Builder band = nb();
            Shapes.cylinder(band, 0.0, 0.0, -21, -18, 8.2, 1.0, Shapes.shaded(-7722438, -21.0, -18.0));
            Shapes.box(band, -2, -21, -9, 1, -18, -9, Shapes.solid(-1522584));
            h.add(b).add(band);
            break;
         }
         case "witch": {
            VoxelModel.Builder b = nb();

            for (int i = 0; i <= 2; i++) {
               Shapes.ring(b, 0.0, -16 - i, 0.0, 13.5 - i * 1.5, 0.0, Shapes.solid(Shapes.scale(-14016966, 1.0F - i * 0.05F)));
            }

            Shapes.cone(b, 0.0, 0.0, -18, 18, 7.8, 0.5, -7.0, 5.0, Shapes.shaded(-12966320, -36.0, -18.0));
            VoxelModel.Builder band = nb();
            Shapes.cylinder(band, 0.0, 0.0, -20, -18, 8.2, 1.0, Shapes.solid(-8635730));
            Shapes.box(band, -2, -21, -9, 1, -18, -9, Shapes.solid(-1522584));
            h.add(b).add(band);
            break;
         }
         case "cat_ears":
            h.add(ears(-14015680, -11911830, -24625, 3.6, 7, 0));
            break;
         case "fox_ears": {
            VoxelModel.Builder b = ears(-1543126, -24765, -2838, 3.8, 8, 0);
            h.add(b);
            break;
         }
         case "bunny_ears": {
            VoxelModel.Builder b = nb();
            Shapes.Paint fur = Shapes.shaded(-724746, -34.0, -16.0);
            Shapes.curve(b, new double[][]{{-4.0, -16.0, 0.0}, {-4.5, -24.0, 0.5}, {-4.0, -33.0, 1.0}}, 2.4, 1.8, fur);
            Shapes.curve(b, new double[][]{{4.0, -16.0, 0.0}, {5.0, -24.0, 0.5}, {8.0, -28.0, 1.0}, {12.0, -24.0, 1.5}}, 2.4, 1.8, fur);
            VoxelModel.Builder pink = nb();
            Shapes.curve(pink, new double[][]{{-4.0, -18.0, -1.8}, {-4.5, -24.0, -1.4}, {-4.0, -31.0, -1.0}}, 1.1, 0.8, Shapes.solid(-18222));
            h.add(b).add(pink);
            break;
         }
         case "devil_horns": {
            VoxelModel.Builder b = nb();

            for (int s = -1; s <= 1; s += 2) {
               Shapes.curve(
                  b,
                  new double[][]{{s * 4.5, -15.0, -3.0}, {s * 6, -20.0, -3.5}, {s * 7.5, -24.0, -2.0}, {s * 6.5, -27.0, -4.5}},
                  2.0,
                  0.4,
                  (xx, y, zx) -> Shapes.mix(-7729638, -45747, (-y - 15.0) / 12.0)
               );
            }

            h.add(b);
            break;
         }
         case "ram_horns": {
            VoxelModel.Builder b = nb();

            for (int s = -1; s <= 1; s += 2) {
               double[][] pts = new double[9][];

               for (int i = 0; i < 9; i++) {
                  double t = i / 8.0;
                  double ang = (Math.PI * 3.0 / 5.0) + t * Math.PI * 1.7;
                  double r = 6.5 - t * 3.2;
                  pts[i] = new double[]{s * (8.0 + Math.cos(ang) * r * 0.45), -12.0 + Math.sin(ang) * r, -1.0 + Math.cos(ang) * r};
               }

               Shapes.curve(b, pts, 2.3, 0.8, (xx, y, zx) -> ((int)Math.floor(y + zx) & 1) == 0 ? -1647420 : -3556196);
            }

            h.add(b);
            break;
         }
         case "antlers": {
            VoxelModel.Builder b = nb();
            Shapes.Paint wood = Shapes.shaded(-7706038, -36.0, -16.0);

            for (int s = -1; s <= 1; s += 2) {
               Shapes.curve(b, new double[][]{{s * 4.5, -15.0, 0.0}, {s * 7, -22.0, 1.0}, {s * 11, -29.0, 2.5}, {s * 13, -35.0, 4.0}}, 1.4, 0.6, wood);
               Shapes.capsule(b, s * 7, -22.0, 1.0, s * 6, -28.0, -1.0, 0.9, 0.5, wood);
               Shapes.capsule(b, s * 10.5, -28.0, 2.3, s * 9.5, -34.0, 0.0, 0.8, 0.4, wood);
               Shapes.capsule(b, s * 9, -25.0, 1.8, s * 13, -26.0, -0.5, 0.8, 0.4, wood);
            }

            h.add(b);
            break;
         }
         case "flower_crown":
            VoxelModel.Builder vine = nb();
            Shapes.torus(vine, 0.0, -16.0, 0.0, 8.8, 0.8, Shapes.solid(-11624870));
            VoxelModel.Builder flowers = nb();
            int[] petals = new int[]{-28728, -1, -4745985, -7420417, -16246};

            for (int i = 0; i < 9; i++) {
               double a = i * Math.PI * 2.0 / 9.0 + 0.2;
               double cx = Math.cos(a) * 8.8;
               double cz = Math.sin(a) * 8.8;

               for (int k = 0; k < 5; k++) {
                  double pa = k * Math.PI * 2.0 / 5.0;
                  Shapes.sphere(flowers, cx + Math.cos(pa) * 1.3, -17.0 + Math.sin(pa) * 1.3, cz, 1.0, Shapes.solid(petals[i % petals.length]));
               }

               Shapes.sphere(flowers, cx, -17.0, cz - 0.4, 0.8, Shapes.solid(-8054));
               Shapes.ellipsoid(vine, Math.cos(a + 0.35) * 9.2, -15.5, Math.sin(a + 0.35) * 9.2, 1.2, 0.6, 1.2, Shapes.solid(-9649542));
            }

            h.add(vine).add(flowers);
            break;
         case "viking": {
            VoxelModel.Builder b = nb();
            dome(b, 0.0, -14.0, 0.0, 9.4, 8.5, 9.4, (xx, y, zx) -> Shapes.mix(-3156514, -8748400, (y + 22.0) / 10.0 + xx * 0.02));
            VoxelModel.Builder band = nb();
            Shapes.cylinder(band, 0.0, 0.0, -15, -13, 9.6, 1.2, Shapes.shaded(-8758726, -15.0, -13.0));

            for (int i = 0; i < 12; i++) {
               double a = i * Math.PI / 6.0;
               band.set((int)Math.round(Math.cos(a) * 9.6), -14, (int)Math.round(Math.sin(a) * 9.6), -1517400);
            }

            Shapes.box(band, -1, -14, -10, 0, -7, -10, Shapes.solid(-6643024));
            VoxelModel.Builder horns = nb();

            for (int s = -1; s <= 1; s += 2) {
               Shapes.curve(
                  horns,
                  new double[][]{{s * 8.5, -17.0, 0.0}, {s * 12, -20.0, 0.0}, {s * 14, -25.0, -1.0}, {s * 13, -29.0, -2.0}},
                  1.8,
                  0.5,
                  (xx, y, zx) -> Shapes.mix(-857386, -4674418, (-y - 17.0) / 12.0)
               );
            }

            h.add(b).add(band).add(horns);
            break;
         }
         case "beanie": {
            VoxelModel.Builder b = nb();
            dome(b, 0.0, -14.0, 0.0, 9.2, 8.0, 9.2, (xx, y, zx) -> (int)Math.floor(-y) / 2 % 2 == 0 ? -12948760 : -14005576);
            Shapes.cylinder(b, 0.0, 0.0, -16, -12, 9.6, 1.6, (xx, y, zx) -> (int)Math.floor(Math.atan2(zx, xx) * 8.0) % 2 == 0 ? -1251081 : -2699034);
            VoxelModel.Builder pom = nb();
            Shapes.sphere(pom, 0.0, -24.0, 0.0, 3.4, noise(-1, -2235146, 3));
            h.add(b).add(pom);
            break;
         }
         case "headphones": {
            VoxelModel.Builder b = nb();
            Shapes.curve(
               b,
               new double[][]{{-9.5, -8.0, 0.0}, {-8.0, -15.0, 0.0}, {0.0, -18.5, 0.0}, {8.0, -15.0, 0.0}, {9.5, -8.0, 0.0}},
               1.1,
               1.1,
               Shapes.solid(-14013900)
            );

            for (int s = -1; s <= 1; s += 2) {
               Shapes.ellipsoid(b, s * 9.6, -7.0, 0.0, 1.8, 3.8, 3.4, Shapes.shaded(-14803418, -11.0, -3.0));
            }

            VoxelModel.Builder lights = nb();

            for (int s = -1; s <= 1; s += 2) {
               Shapes.ellipsoid(lights, s * 11.2, -7.0, 0.0, 0.6, 2.4, 2.2, Shapes.solid(-8622849));
            }

            h.add(b).glow(lights);
            break;
         }
         case "party_hat": {
            VoxelModel.Builder b = nb();
            Shapes.cone(b, 0.0, 0.0, -16, 15, 6.5, 0.6, 2.0, 0.0, (xx, y, zx) -> {
               int bandx = (int)Math.floor((-y + Math.atan2(zx, xx) * 2.0) / 2.5);
               return new int[]{-45715, -14249, -12737025, -13703779}[Math.floorMod(bandx, 4)];
            });
            VoxelModel.Builder pom = nb();
            Shapes.sphere(pom, 2.0, -32.0, 0.0, 2.0, noise(-1, -8054, 1));
            h.add(b).glow(pom);
            break;
         }
         case "propeller": {
            VoxelModel.Builder cap = nb();
            dome(
               cap,
               0.0,
               -14.0,
               0.0,
               9.0,
               6.5,
               9.0,
               (xx, y, zx) -> new int[]{-45715, -14249, -12737025, -13703779}[Math.floorMod((int)Math.floor((Math.atan2(zx, xx) + Math.PI) / (Math.PI / 2)), 4)]
            );
            Shapes.cylinder(cap, 0.0, 0.0, -23, -20, 0.8, 0.0, Shapes.solid(-4208942));
            VoxelModel.Builder blade = nb();
            Shapes.ellipsoid(blade, 0.0, -23.5, 0.0, 9.0, 0.6, 1.6, Shapes.solid(-1251081));
            Shapes.sphere(blade, 0.0, -24.0, 0.0, 1.0, Shapes.solid(-1560502));
            h.add(cap).anim(blade, false, 1, 0.0F, 0.0F);
            break;
         }
         case "planet": {
            VoxelModel.Builder b = nb();
            Shapes.sphere(b, 0.0, 0.0, 0.0, 3.4, (xx, y, zx) -> ((int)Math.floor(y * 1.2) & 1) == 0 ? -4745985 : -8622849);

            for (int a = 0; a < 360; a += 4) {
               double r = Math.toRadians(a);
               int x = (int)Math.round(Math.cos(r) * 6.0);
               int zx = (int)Math.round(Math.sin(r) * 6.0);
               b.set(x, (int)Math.round(x * 0.35), zx, -8054);
            }

            h.anim(b, true, 2, 0.0F, 0.0F);
            break;
         }
         case "mushroom": {
            VoxelModel.Builder b = nb();
            dome(b, 0.0, -15.0, 0.0, 11.5, 7.0, 11.5, (xx, y, zx) -> {
               int hsh = (int)Math.floor(xx / 3.0) * 7 + (int)Math.floor(zx / 3.0) * 13 + (int)Math.floor(y / 3.0) * 5 & 7;
               return hsh == 0 ? -1 : Shapes.scale(-1560502, (float)(1.1 - (y + 22.0) * 0.02));
            });
            Shapes.ring(b, 0.0, -15, 0.0, 11.5, 0.0, Shapes.solid(-858420));
            h.add(b);
            break;
         }
         case "cowboy": {
            VoxelModel.Builder b = nb();

            for (int x = -13; x <= 13; x++) {
               for (int z = -11; z <= 11; z++) {
                  double e = x / 13.0 * (x / 13.0) + z / 11.0 * (z / 11.0);
                  if (e <= 1.0) {
                     int lift = (int)Math.round(Math.pow(Math.abs(x) / 13.0, 3.0) * 3.0);
                     b.set(x, -17 - lift, z, Shapes.scale(-7710162, (float)(1.05 - e * 0.15)));
                  }
               }
            }

            Shapes.cylinder(b, 0.0, 0.0, -26, -18, 7.6, 0.0, Shapes.shaded(-6658508, -26.0, -18.0));
            Shapes.cylinder(b, 0.0, 0.0, -27, -26, 5.6, 0.0, Shapes.solid(-8761818));
            VoxelModel.Builder band = nb();
            Shapes.cylinder(band, 0.0, 0.0, -20, -18, 7.9, 1.0, Shapes.solid(-12966892));
            Shapes.box(band, -1, -20, -9, 1, -18, -9, Shapes.solid(-1522584));
            h.add(b).add(band);
            break;
         }
         case "chef": {
            VoxelModel.Builder b = nb();
            Shapes.cylinder(b, 0.0, 0.0, -22, -16, 8.4, 0.0, Shapes.shaded(-723720, -22.0, -16.0));
            Shapes.Paint puff = noise(-1, -1644306, 4);
            Shapes.sphere(b, 0.0, -28.0, 0.0, 7.0, puff);

            for (int i = 0; i < 4; i++) {
               double a = i * Math.PI / 2.0 + (Math.PI / 4);
               Shapes.sphere(b, Math.cos(a) * 4.6, -26.5, Math.sin(a) * 4.6, 4.6, puff);
            }

            h.add(b);
            break;
         }
         case "grad_cap": {
            VoxelModel.Builder b = nb();
            Shapes.cylinder(b, 0.0, 0.0, -20, -16, 8.2, 0.0, Shapes.shaded(-14803418, -20.0, -16.0));
            Shapes.box(b, -11, -22, -11, 10, -21, 10, Shapes.solid(-15329764));
            VoxelModel.Builder tassel = nb();
            Shapes.sphere(tassel, 0.0, -23.0, 0.0, 1.2, Shapes.solid(-1522584));
            Shapes.curve(
               tassel, new double[][]{{0.0, -23.0, 0.0}, {6.0, -22.5, -6.0}, {10.5, -21.5, -10.5}, {11.0, -15.0, -11.0}}, 0.6, 0.6, Shapes.solid(-1522584)
            );
            Shapes.capsule(tassel, 11.0, -15.0, -11.0, 11.0, -11.0, -11.0, 1.1, 1.4, noise(-11670, -1525686, 3));
            h.add(b).add(tassel);
            break;
         }
         case "frog": {
            VoxelModel.Builder b = nb();
            dome(b, 0.0, -15.0, 0.0, 9.2, 6.2, 9.2, Shapes.shaded(-10698150, -21.0, -15.0));
            Shapes.ring(b, 0.0, -15, 0.0, 9.2, 0.0, Shapes.solid(-12674494));

            for (int s = -1; s <= 1; s += 2) {
               Shapes.sphere(b, s * 4.6, -21.5, -3.5, 3.2, Shapes.solid(-10698150));
               Shapes.sphere(b, s * 4.6, -22.0, -5.6, 2.3, Shapes.solid(-1));
               Shapes.sphere(b, s * 4.6, -22.0, -7.4, 1.2, Shapes.solid(-15461350));
               Shapes.sphere(b, s * 6.8, -16.5, -7.6, 1.1, Shapes.solid(-28760));
            }

            h.add(b);
            break;
         }
         case "pirate": {
            VoxelModel.Builder b = nb();
            Shapes.Paint felt = Shapes.shaded(-14015440, -24.0, -15.0);
            dome(b, 0.0, -15.0, 0.0, 8.4, 6.0, 8.4, felt);

            for (int a = 0; a < 360; a += 6) {
               double r = Math.toRadians(a);
               double rad = 11.0 + 2.2 * Math.cos(3.0 * r);

               for (double k = 8.0; k <= rad; k += 0.8) {
                  int x = (int)Math.round(Math.cos(r) * k);
                  int z = (int)Math.round(Math.sin(r) * k);
                  int lift = (int)Math.round((k - 8.0) * 0.55 * (1.0 + Math.cos(3.0 * r)) / 2.0);
                  b.set(x, -16 - lift, z, k > rad - 1.0 ? -1522584 : -14409942);
               }
            }

            h.add(b);
            VoxelModel.Builder skull = nb();
            Shapes.box(skull, -2, -20, -9, 1, -18, -9, Shapes.solid(-856346));
            skull.set(-1, -19, -10, -15658735).set(0, -19, -10, -15658735);
            Shapes.box(skull, -1, -17, -9, 0, -17, -9, Shapes.solid(-856346));
            h.add(skull);
            break;
         }
         case "bow": {
            VoxelModel.Builder b = nb();
            Shapes.Paint pink = Shapes.shaded(-36944, -24.0, -12.0);
            Shapes.ellipsoid(b, 4.0, -18.0, -2.0, 3.2, 2.6, 1.4, pink);
            Shapes.ellipsoid(b, 11.0, -18.0, -2.0, 3.2, 2.6, 1.4, pink);
            Shapes.sphere(b, 7.5, -18.0, -2.0, 1.5, Shapes.solid(-1555313));
            Shapes.capsule(b, 7.0, -17.0, -2.0, 5.0, -12.0, -1.0, 0.9, 0.6, pink);
            Shapes.capsule(b, 8.0, -17.0, -2.0, 10.0, -12.0, -1.0, 0.9, 0.6, pink);
            h.add(b);
            break;
         }
         case "headband": {
            VoxelModel.Builder b = nb();
            Shapes.Paint red = Shapes.solid(-2544070);
            Shapes.cylinder(b, 0.0, 0.0, -12, -10, 8.8, 1.2, red);
            Shapes.box(b, -2, -12, -10, 1, -10, -10, Shapes.solid(-4208942));
            Shapes.curve(b, new double[][]{{2.0, -11.0, 9.0}, {4.0, -9.0, 12.0}, {5.0, -6.0, 14.0}, {6.0, -4.0, 15.0}}, 0.9, 0.6, red);
            Shapes.curve(b, new double[][]{{-1.0, -11.0, 9.0}, {-2.0, -8.0, 12.0}, {-2.0, -5.0, 14.0}, {-3.0, -3.0, 15.0}}, 0.9, 0.6, red);
            h.add(b);
            break;
         }
         case "beret": {
            VoxelModel.Builder b = nb();
            dome(b, 1.5, -15.0, -0.5, 9.8, 3.6, 9.4, Shapes.shaded(0xFFB3262E, -19.0, -15.0));
            Shapes.cylinder(b, 0.0, 0.0, -16, -15, 8.6, 0.8, Shapes.solid(0xFF8C1C22));
            Shapes.cylinder(b, 1.5, -0.5, -20, -18, 0.9, 0.0, Shapes.solid(0xFF8C1C22));
            h.add(b);
            break;
         }
         case "jester": {
            VoxelModel.Builder b = nb();
            Shapes.cylinder(b, 0.0, 0.0, -18, -15, 8.8, 1.0, Shapes.solid(0xFFE0B040));
            dome(b, 0.0, -16.0, 0.0, 8.0, 3.0, 8.0, Shapes.solid(0xFF6A2C9A));
            Shapes.curve(b, new double[][]{{-3.0, -18.0, 0.0}, {-8.0, -26.0, 0.0}, {-14.0, -26.0, 0.0}, {-17.0, -20.0, 0.0}}, 3.0, 1.0, Shapes.shaded(0xFF6A2C9A, -26.0, -18.0));
            Shapes.curve(b, new double[][]{{3.0, -18.0, 0.0}, {8.0, -26.0, 0.0}, {14.0, -26.0, 0.0}, {17.0, -20.0, 0.0}}, 3.0, 1.0, Shapes.shaded(0xFF2E8A4A, -26.0, -18.0));
            VoxelModel.Builder bells = nb();
            Shapes.sphere(bells, -17.0, -19.0, 0.0, 1.6, Shapes.solid(0xFFFFD45A));
            Shapes.sphere(bells, 17.0, -19.0, 0.0, 1.6, Shapes.solid(0xFFFFD45A));
            h.add(b).add(bells);
            break;
         }
         case "star_crown": {
            VoxelModel.Builder ring = nb();
            Shapes.torus(ring, 0.0, -18.0, 0.0, 8.8, 0.8, (xx, y, zx) -> Shapes.mix(-3408, -14249, (Math.atan2(zx, xx) + Math.PI) / (Math.PI * 2)));

            for (int i = 0; i < 6; i++) {
               double a = i * Math.PI / 3.0;
               Shapes.cone(ring, Math.cos(a) * 8.8, Math.sin(a) * 8.8, -19, 3, 1.0, 0.2, 0.0, 0.0, Shapes.solid(-8054));
            }

            h.glow(ring);
            VoxelModel.Builder stars = nb();

            for (int i = 0; i < 5; i++) {
               double a = i * 2 * Math.PI / 5.0;
               star(stars, Math.cos(a) * 4.0, i % 2 * 2, Math.sin(a) * 4.0, i % 2 == 0 ? -1 : -4663041);
            }

            h.anim(stars, true, 2, 0.0F, 0.0F);
            VoxelModel.Builder top = nb();
            star(top, 0.0, -31.0, 0.0, -8054);
            Shapes.sphere(top, 0.0, -31.0, 0.0, 1.6, Shapes.solid(-1));
            h.anim(top, true, 3, 0.0F, 0.0F);
            break;
         }
         default: {
            VoxelModel.Builder b = nb();
            Shapes.cone(b, 0.0, 0.0, -17, 14, 8.2, 1.2, 9.0, 3.0, Shapes.shaded(-2611142, -31.0, -17.0));
            VoxelModel.Builder fur = nb();
            Shapes.torus(fur, 0.0, -16.5, 0.0, 8.6, 1.8, noise(-1, -1643790, 5));
            Shapes.sphere(fur, 9.0, -31.0, 3.0, 2.4, noise(-1, -1643790, 6));
            h.add(b).add(fur);
         }
      }

      return h;
   }

   private static void star(VoxelModel.Builder b, double cx, double cy, double cz, int c) {
      Shapes.sphere(b, cx, cy, cz, 1.1, Shapes.solid(c));
      Shapes.capsule(b, cx - 2.6, cy, cz, cx + 2.6, cy, cz, 0.5, 0.5, Shapes.solid(c));
      Shapes.capsule(b, cx, cy - 2.6, cz, cx, cy + 2.6, cz, 0.5, 0.5, Shapes.solid(c));
   }

   private static VoxelModel.Builder ears(int outer, int light, int inner, double base, int height, int lean) {
      VoxelModel.Builder b = nb();

      for (int s = -1; s <= 1; s += 2) {
         double cx = s * 5.2;

         for (int i = 0; i <= height; i++) {
            double t = (double)i / height;
            double r = base * (1.0 - t) + 0.4;

            for (int x = (int)Math.floor(cx - r); x <= Math.ceil(cx + r); x++) {
               for (int z = -2; z <= 1; z++) {
                  if (Math.abs(x + 0.5 - cx - s * t * 1.2) <= r) {
                     int c = t > 0.8 ? light : outer;
                     if (z == -2 && Math.abs(x + 0.5 - cx - s * t * 1.2) < r - 1.0 && t < 0.75) {
                        c = inner;
                     }

                     b.set(x, -16 - i, z, c);
                  }
               }
            }
         }
      }

      return b;
   }

   public static final class Hat {
      public final List<Hats.Part> parts = new ArrayList<>();

      Hats.Hat add(VoxelModel.Builder b) {
         this.parts.add(new Hats.Part(b.build(), false, 0, 0.0F, 0.0F));
         return this;
      }

      Hats.Hat glow(VoxelModel.Builder b) {
         this.parts.add(new Hats.Part(b.build(), true, 0, 0.0F, 0.0F));
         return this;
      }

      Hats.Hat anim(VoxelModel.Builder b, boolean glow, int anim, float px, float pz) {
         this.parts.add(new Hats.Part(b.build(), glow, anim, px, pz));
         return this;
      }
   }

   public static final class Part {
      public final VoxelModel model;
      public final boolean glow;
      public final int anim;
      public final float px;
      public final float pz;

      Part(VoxelModel model, boolean glow, int anim, float px, float pz) {
         this.model = model;
         this.glow = glow;
         this.anim = anim;
         this.px = px;
         this.pz = pz;
      }
   }
}
