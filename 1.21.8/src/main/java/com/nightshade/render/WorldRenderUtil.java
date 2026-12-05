package com.nightshade.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.NightshadeRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class WorldRenderUtil {
   private WorldRenderUtil() {
   }

   public static RenderType throughWallsLines(float width) {
      return NightshadeRenderTypes.lines(width, true);
   }

   public static WorldRenderUtil.LineBatch begin(WorldRenderContext context, float lineWidth) {
      return new WorldRenderUtil.LineBatch(context, lineWidth);
   }

   public static final class LineBatch {
      private final Vec3 camera;
      private final Pose entry;
      private final BufferSource consumers;
      private final VertexConsumer buffer;
      private final Vector3f normal = new Vector3f();
      private final RenderType layer;
      private boolean empty = true;

      private LineBatch(WorldRenderContext context, float width) {
         this.camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
         this.entry = new PoseStack().last();
         this.consumers = context.consumers() instanceof BufferSource immediate ? immediate : Minecraft.getInstance().renderBuffers().bufferSource();
         this.layer = WorldRenderUtil.throughWallsLines(width);
         this.buffer = this.consumers.getBuffer(this.layer);
      }

      private void segment(float x1, float y1, float z1, float x2, float y2, float z2, int color) {
         this.normal.set(x2 - x1, y2 - y1, z2 - z1);
         if (!(this.normal.lengthSquared() < 1.0E-12F)) {
            this.normal.normalize();
            this.buffer.addVertex(this.entry, x1, y1, z1).setColor(color).setNormal(this.entry, this.normal);
            this.buffer.addVertex(this.entry, x2, y2, z2).setColor(color).setNormal(this.entry, this.normal);
            this.empty = false;
         }
      }

      public void line(double x1, double y1, double z1, double x2, double y2, double z2, int color) {
         this.segment(
            (float)(x1 - this.camera.x),
            (float)(y1 - this.camera.y),
            (float)(z1 - this.camera.z),
            (float)(x2 - this.camera.x),
            (float)(y2 - this.camera.y),
            (float)(z2 - this.camera.z),
            color
         );
      }

      public void lineFromCamera(Vec3 relativeStart, double x2, double y2, double z2, int color) {
         this.segment(
            (float)relativeStart.x,
            (float)relativeStart.y,
            (float)relativeStart.z,
            (float)(x2 - this.camera.x),
            (float)(y2 - this.camera.y),
            (float)(z2 - this.camera.z),
            color
         );
      }

      public void box(AABB box, int color) {
         double x1 = box.minX;
         double y1 = box.minY;
         double z1 = box.minZ;
         double x2 = box.maxX;
         double y2 = box.maxY;
         double z2 = box.maxZ;
         this.line(x1, y1, z1, x2, y1, z1, color);
         this.line(x2, y1, z1, x2, y1, z2, color);
         this.line(x2, y1, z2, x1, y1, z2, color);
         this.line(x1, y1, z2, x1, y1, z1, color);
         this.line(x1, y2, z1, x2, y2, z1, color);
         this.line(x2, y2, z1, x2, y2, z2, color);
         this.line(x2, y2, z2, x1, y2, z2, color);
         this.line(x1, y2, z2, x1, y2, z1, color);
         this.line(x1, y1, z1, x1, y2, z1, color);
         this.line(x2, y1, z1, x2, y2, z1, color);
         this.line(x2, y1, z2, x2, y2, z2, color);
         this.line(x1, y1, z2, x1, y2, z2, color);
      }

      public void draw(float ignoredWidth) {
         this.consumers.endBatch(this.layer);
      }

      public boolean isEmpty() {
         return this.empty;
      }
   }
}
