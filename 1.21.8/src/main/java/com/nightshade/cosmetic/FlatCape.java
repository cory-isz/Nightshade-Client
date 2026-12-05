package com.nightshade.cosmetic;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

public final class FlatCape {
   public static final int TEX_W = 320;
   public static final int TEX_H = 416;
   public static final int FRONT_W = 240;
   public static final int FRONT_H = 408;
   private static final Set<String> STYLES = Set.of("moon", "stars", "dusk", "tattered", "royal", "checker", "aurora", "ember", "galaxy", "sakura", "storm");
   private static final Set<String> GLOWING = Set.of("moon", "stars", "aurora", "ember", "galaxy", "storm");

   private FlatCape() {
   }

   public static boolean has(String style) {
      return STYLES.contains(style);
   }

   public static boolean hasGlow(String style) {
      return GLOWING.contains(style);
   }

   public static ResourceLocation texture(String style) {
      return ResourceLocation.fromNamespaceAndPath("nightshade", "textures/cape2d/" + style + ".png");
   }

   public static ResourceLocation glow(String style) {
      return ResourceLocation.fromNamespaceAndPath("nightshade", "textures/cape2d/" + style + "_glow.png");
   }

   public static void render(Pose pose, VertexConsumer vc, int light, int overlay, boolean glowLayer) {
      float s = 0.0625F;
      float x0 = -5.0F * s;
      float x1 = 5.0F * s;
      float y0 = 0.0F;
      float y1 = 17.0F * s;
      float z0 = 0.0F;
      float fu = 0.75F;
      float fv = 0.9807692F;
      if (glowLayer) {
         float z = s + 0.0015F;
         quad(pose, vc, light, overlay, x0, y0, z, x1, y0, z, x1, y1, z, x0, y1, z, 0.0F, 0.0F, fu, fv, 0.0F, 0.0F, 1.0F);
      } else {
         quad(pose, vc, light, overlay, x0, y0, s, x1, y0, s, x1, y1, s, x0, y1, s, 0.0F, 0.0F, fu, fv, 0.0F, 0.0F, 1.0F);
         quad(pose, vc, light, overlay, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, fu, 0.0F, 1.0F, fv, 0.0F, 0.0F, -1.0F);
         float e1 = fu + 0.01875F;
         quad(pose, vc, light, overlay, x0, y0, z0, x0, y0, s, x0, y1, s, x0, y1, z0, fu, 0.0F, e1, fv, -1.0F, 0.0F, 0.0F);
         quad(pose, vc, light, overlay, x1, y0, s, x1, y0, z0, x1, y1, z0, x1, y1, s, fu, 0.0F, e1, fv, 1.0F, 0.0F, 0.0F);
         quad(pose, vc, light, overlay, x0, y0, z0, x1, y0, z0, x1, y0, s, x0, y0, s, fu, 0.0F, 1.0F, 0.014423077F, 0.0F, -1.0F, 0.0F);
         quad(pose, vc, light, overlay, x0, y1, s, x1, y1, s, x1, y1, z0, x0, y1, z0, fu, 0.0F, 1.0F, 0.014423077F, 0.0F, 1.0F, 0.0F);
      }
   }

   private static void quad(
      Pose pose,
      VertexConsumer vc,
      int light,
      int overlay,
      float ax,
      float ay,
      float az,
      float bx,
      float by,
      float bz,
      float cx,
      float cy,
      float cz,
      float dx,
      float dy,
      float dz,
      float u0,
      float v0,
      float u1,
      float v1,
      float nx,
      float ny,
      float nz
   ) {
      vertex(pose, vc, ax, ay, az, u0, v0, light, overlay, nx, ny, nz);
      vertex(pose, vc, bx, by, bz, u1, v0, light, overlay, nx, ny, nz);
      vertex(pose, vc, cx, cy, cz, u1, v1, light, overlay, nx, ny, nz);
      vertex(pose, vc, dx, dy, dz, u0, v1, light, overlay, nx, ny, nz);
   }

   private static void vertex(Pose pose, VertexConsumer vc, float x, float y, float z, float u, float v, int light, int overlay, float nx, float ny, float nz) {
      vc.addVertex(pose, x, y, z).setColor(-1).setUv(u, v).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
   }
}
