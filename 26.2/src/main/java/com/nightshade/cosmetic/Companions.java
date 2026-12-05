package com.nightshade.cosmetic;

import java.util.ArrayList;
import java.util.List;

public final class Companions {
   public static final float UNIT = 0.03125F;
   public static final int STILL = 0;
   public static final int SPIN = 1;
   public static final int BOB = 3;
   public static final int FLAP = 4;

   private Companions() {
   }

   private static VoxelModel.Builder nb() {
      return VoxelModel.builder();
   }

   private static VoxelModel.Builder wing(int side, double rootX, double y, double length, double width, Shapes.Paint p) {
      VoxelModel.Builder b = nb();
      Shapes.ellipsoid(b, rootX + side * length / 2.0, y, 0.5, length / 2.0, 0.6, width / 2.0, p);
      return b;
   }

   public static Companions.Companion build(String id) {
      Companions.Companion c = new Companions.Companion();
      switch (id) {
         case "pet_wisp":
            VoxelModel.Builder core = nb();
            Shapes.sphere(core, 0.0, 0.0, 0.0, 2.6, (xx, y, zx) -> Shapes.mix(-1, -7350017, Math.min(1.0, Math.sqrt(xx * xx + y * y + zx * zx) / 2.6)));
            c.glow(core);
            VoxelModel.Builder ring = nb();

            for (int a = 0; a < 360; a += 30) {
               double r = Math.toRadians(a);
               ring.set((int)Math.round(Math.cos(r) * 5.0), a % 60 == 0 ? -1 : 1, (int)Math.round(Math.sin(r) * 5.0), a % 60 == 0 ? -4199937 : -10503937);
            }

            c.anim(ring, true, 1, 0.0F, 0.0F, 0.0F);
            break;
         case "pet_slime":
            VoxelModel.Builder outer = nb();
            Shapes.box(outer, -4, -4, -4, 3, 3, 3, (xx, y, zx) -> ((int)Math.floor(xx * 3.0 + y * 5.0 + zx * 7.0) & 3) == 0 ? -7674486 : -9710741);
            Shapes.box(outer, -2, -2, -5, -1, -1, -5, Shapes.solid(-15323110));
            Shapes.box(outer, 1, -2, -5, 2, -1, -5, Shapes.solid(-15323110));
            Shapes.box(outer, 0, 1, -5, 0, 1, -5, Shapes.solid(-15323110));
            c.anim(outer, false, 3, 0.0F, 0.0F, 0.0F);
            break;
         case "pet_ghost": {
            VoxelModel.Builder body = nb();
            Shapes.Paint sheet = Shapes.shaded(-724737, -6.0, 6.0);
            Shapes.ellipsoid(body, 0.0, -1.0, 0.0, 4.2, 5.0, 4.2, sheet);

            for (int i = 0; i < 5; i++) {
               double a = i * Math.PI * 2.0 / 5.0;
               Shapes.capsule(body, Math.cos(a) * 2.8, 2.5, Math.sin(a) * 2.8, Math.cos(a) * 3.2, 6 + (i & 1), Math.sin(a) * 3.2, 1.5, 0.3, sheet);
            }

            Shapes.box(body, -2, -3, -5, -1, -1, -5, Shapes.solid(-14673872));
            Shapes.box(body, 1, -3, -5, 2, -1, -5, Shapes.solid(-14673872));
            Shapes.box(body, -1, 1, -5, 0, 1, -5, Shapes.solid(-14673872));
            Shapes.capsule(body, -4.0, 0.0, 0.0, -6.0, 1.0, -1.0, 1.0, 0.8, sheet);
            Shapes.capsule(body, 4.0, 0.0, 0.0, 6.0, 1.0, -1.0, 1.0, 0.8, sheet);
            c.anim(body, false, 3, 0.0F, 0.0F, 0.0F);
            break;
         }
         case "pet_bee": {
            VoxelModel.Builder body = nb();
            Shapes.ellipsoid(body, 0.0, 0.0, 0.5, 3.4, 3.0, 4.8, (xx, y, zx) -> ((int)Math.floor(zx + 10.0) / 2 & 1) == 0 ? -14020 : -14016488);
            Shapes.capsule(body, 0.0, 0.5, 5.0, 0.0, 1.0, 7.5, 0.8, 0.2, Shapes.solid(-15068144));
            Shapes.sphere(body, 0.0, -0.5, -4.3, 2.4, Shapes.solid(-14016488));
            Shapes.box(body, -2, -1, -6, -1, 0, -6, Shapes.solid(-1));
            Shapes.box(body, 1, -1, -6, 2, 0, -6, Shapes.solid(-1));
            Shapes.capsule(body, -1.0, -2.5, -4.5, -2.0, -5.0, -5.0, 0.4, 0.3, Shapes.solid(-15068144));
            Shapes.capsule(body, 1.0, -2.5, -4.5, 2.0, -5.0, -5.0, 0.4, 0.3, Shapes.solid(-15068144));
            c.add(body);
            Shapes.Paint glass = (xx, y, zx) -> -2690561;
            c.anim(wing(-1, -2.0, -3.2, 6.0, 4.0, glass), false, 4, -2.0F, -3.0F, 0.0F);
            c.anim(wing(1, 2.0, -3.2, 6.0, 4.0, glass), false, 4, 2.0F, -3.0F, 0.0F);
            c.flapSpeed = 2.4F;
            break;
         }
         case "pet_bat": {
            VoxelModel.Builder body = nb();
            Shapes.sphere(body, 0.0, 0.0, 0.0, 3.0, Shapes.solid(-13753293));
            Shapes.cone(body, -1.6, -1.0, -3, 3, 1.0, 0.2, 0.0, 0.0, Shapes.solid(-13753293));
            Shapes.cone(body, 1.6, -1.0, -3, 3, 1.0, 0.2, 0.0, 0.0, Shapes.solid(-13753293));
            c.add(body);
            VoxelModel.Builder eyes = nb();
            eyes.set(-1, -1, -3, -50355).set(1, -1, -3, -50355);
            c.glow(eyes);
            Shapes.Paint membrane = (xx, y, zx) -> (int)Math.floor(Math.abs(xx)) % 3 == 0 ? -15068130 : -11913904;
            c.anim(wing(-1, -2.0, -0.5, 8.0, 5.0, membrane), false, 4, -2.0F, -0.5F, 0.0F);
            c.anim(wing(1, 2.0, -0.5, 8.0, 5.0, membrane), false, 4, 2.0F, -0.5F, 0.0F);
            c.flapSpeed = 1.6F;
            break;
         }
         case "pet_dragon": {
            VoxelModel.Builder body = nb();
            Shapes.Paint scales = (xx, y, zx) -> ((int)Math.floor(xx * 2.0) + (int)Math.floor(zx * 2.0) & 1) == 0 ? -9814064 : -11193680;
            Shapes.ellipsoid(body, 0.0, 1.0, 1.0, 3.2, 3.0, 4.6, scales);
            Shapes.ellipsoid(body, 0.0, 2.6, 0.6, 2.0, 1.2, 3.6, Shapes.solid(-3557633));
            Shapes.sphere(body, 0.0, -2.2, -4.2, 2.8, scales);
            Shapes.ellipsoid(body, 0.0, -1.4, -7.0, 1.5, 1.2, 1.8, scales);
            Shapes.cone(body, -1.4, -4.4, -4, 3, 0.8, 0.1, 0.0, 0.8, Shapes.solid(-1516108));
            Shapes.cone(body, 1.4, -4.4, -4, 3, 0.8, 0.1, 0.0, 0.8, Shapes.solid(-1516108));
            Shapes.curve(body, new double[][]{{0.0, 2.0, 5.0}, {0.0, 3.5, 8.0}, {1.5, 3.0, 10.5}, {2.5, 1.5, 11.5}}, 1.3, 0.4, scales);
            Shapes.capsule(body, 2.5, 1.5, 11.5, 3.6, 0.5, 13.5, 1.0, 0.2, Shapes.solid(-4745985));

            for (int i = 0; i < 4; i++) {
               body.set(0, -2 + i, 4 + i * 2 - 7, -4745985);
            }

            c.add(body);
            VoxelModel.Builder eyes = nb();
            eyes.set(-2, -3, -6, -8054).set(1, -3, -6, -8054);
            c.glow(eyes);
            Shapes.Paint wingSkin = (xx, y, zx) -> (int)Math.floor(Math.abs(xx) * 0.8) % 3 == 0 ? -12769920 : -6652688;
            c.anim(wing(-1, -2.5, -1.5, 9.0, 6.0, wingSkin), false, 4, -2.5F, -1.5F, 0.0F);
            c.anim(wing(1, 2.5, -1.5, 9.0, 6.0, wingSkin), false, 4, 2.5F, -1.5F, 0.0F);
            c.flapSpeed = 0.9F;
            break;
         }
         case "pet_book":
            VoxelModel.Builder book = nb();

            for (int side = -1; side <= 1; side += 2) {
               for (int x = 0; x <= 6; x++) {
                  int y = (int)Math.round(x * 0.35);

                  for (int z = -4; z <= 4; z++) {
                     book.set(side * x - (side < 0 ? 1 : 0), y, z, -9754054);
                     if (x <= 5 && Math.abs(z) <= 3) {
                        book.set(side * x - (side < 0 ? 1 : 0), y - 1, z, x != 5 && Math.abs(z) != 3 ? -594212 : -1648456);
                     }
                  }
               }
            }

            c.anim(book, false, 3, 0.0F, 0.0F, 0.0F);
            VoxelModel.Builder runes = nb();

            for (int a = 0; a < 360; a += 45) {
               double r = Math.toRadians(a);
               runes.set((int)Math.round(Math.cos(r) * 7.0), -4 - a / 45 % 2 * 2, (int)Math.round(Math.sin(r) * 7.0), a % 90 == 0 ? -4745985 : -8054);
            }

            c.anim(runes, true, 1, 0.0F, 0.0F, 0.0F);
            break;
         case "pet_crystal":
            VoxelModel.Builder gem = nb();
            Shapes.Paint facets = (xx, y, zx) -> Math.floorMod((int)Math.floor((Math.atan2(zx, xx) + Math.PI) / (Math.PI / 3)), 2) == 0 ? -4745985 : -8635649;
            Shapes.cone(gem, 0.0, 0.0, 0, 6, 3.2, 0.1, 0.0, 0.0, facets);

            for (int y = 0; y <= 4; y++) {
               double r = 3.2 * (1.0 - y / 4.5);
               Shapes.ring(gem, 0.0, y, 0.0, Math.max(0.6, r), r, facets);
            }

            c.anim(gem, false, 1, 0.0F, 0.0F, 0.0F);
            VoxelModel.Builder inner = nb();
            Shapes.sphere(inner, 0.0, -0.5, 0.0, 1.2, Shapes.solid(-989441));
            c.glow(inner);
            VoxelModel.Builder shards = nb();

            for (int i = 0; i < 3; i++) {
               double a = i * Math.PI * 2.0 / 3.0;
               int x = (int)Math.round(Math.cos(a) * 7.0);
               int z = (int)Math.round(Math.sin(a) * 7.0);
               shards.set(x, -1, z, -1648385).set(x, 0, z, -4745985).set(x, 1, z, -8635649);
            }

            c.anim(shards, true, 1, 0.0F, 0.0F, 0.0F);
      }

      return c;
   }

   public static final class Companion {
      public final List<Companions.Part> parts = new ArrayList<>();
      public float flapSpeed = 1.0F;

      Companions.Companion add(VoxelModel.Builder b) {
         this.parts.add(new Companions.Part(b.build(), false, 0, 0.0F, 0.0F, 0.0F));
         return this;
      }

      Companions.Companion glow(VoxelModel.Builder b) {
         this.parts.add(new Companions.Part(b.build(), true, 0, 0.0F, 0.0F, 0.0F));
         return this;
      }

      Companions.Companion anim(VoxelModel.Builder b, boolean glow, int anim, float px, float py, float pz) {
         this.parts.add(new Companions.Part(b.build(), glow, anim, px, py, pz));
         return this;
      }
   }

   public static final class Part {
      public final VoxelModel model;
      public final boolean glow;
      public final int anim;
      public final float px;
      public final float py;
      public final float pz;

      Part(VoxelModel model, boolean glow, int anim, float px, float py, float pz) {
         this.model = model;
         this.glow = glow;
         this.anim = anim;
         this.px = px;
         this.py = py;
         this.pz = pz;
      }
   }
}
