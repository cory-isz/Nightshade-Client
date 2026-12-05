package com.nightshade.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline.Snippet;
import java.util.Arrays;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class WorldRenderUtil {
   private static final RenderPipeline OVERLAY_LINES = RenderPipeline.builder(new Snippet[]{RenderPipelines.LINES_SNIPPET})
      .withLocation(Identifier.fromNamespaceAndPath("nightshade", "pipeline/overlay_lines"))
      .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
      .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
      .withCull(false)
      .build();
   private static final RenderType OVERLAY_LAYER = RenderType.create("nightshade_overlay_lines", RenderSetup.builder(OVERLAY_LINES).createRenderSetup());

   private WorldRenderUtil() {
   }

   public static RenderType throughWallsLines() {
      return OVERLAY_LAYER;
   }

   public static WorldRenderUtil.LineBatch begin(LevelRenderContext context, float lineWidth) {
      return new WorldRenderUtil.LineBatch(context, lineWidth);
   }

   public static final class LineBatch {
      private final Vec3 camera;
      private final PoseStack stack;
      private final SubmitNodeCollector collector;
      private final float width;
      private float[] data = new float[448];
      private int count;

      private LineBatch(LevelRenderContext context, float width) {
         this.camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
         this.stack = context.poseStack() != null ? context.poseStack() : new PoseStack();
         this.collector = context.submitNodeCollector();
         this.width = width;
      }

      private void segment(float x1, float y1, float z1, float x2, float y2, float z2, int color) {
         float dx = x2 - x1;
         float dy = y2 - y1;
         float dz = z2 - z1;
         if (!(dx * dx + dy * dy + dz * dz < 1.0E-12F)) {
            if ((this.count + 1) * 7 > this.data.length) {
               this.data = Arrays.copyOf(this.data, this.data.length * 2);
            }

            int o = this.count * 7;
            this.data[o] = x1;
            this.data[o + 1] = y1;
            this.data[o + 2] = z1;
            this.data[o + 3] = x2;
            this.data[o + 4] = y2;
            this.data[o + 5] = z2;
            this.data[o + 6] = Float.intBitsToFloat(color);
            this.count++;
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
         if (this.count != 0 && this.collector != null) {
            float[] segments = Arrays.copyOf(this.data, this.count * 7);
            int n = this.count;
            float lineWidth = this.width;
            this.collector.submitCustomGeometry(this.stack, WorldRenderUtil.OVERLAY_LAYER, (pose, buffer) -> {
               Vector3f normal = new Vector3f();

               for (int k = 0; k < n; k++) {
                  int o = k * 7;
                  int color = Float.floatToRawIntBits(segments[o + 6]);
                  normal.set(segments[o + 3] - segments[o], segments[o + 4] - segments[o + 1], segments[o + 5] - segments[o + 2]).normalize();
                  buffer.addVertex(pose, segments[o], segments[o + 1], segments[o + 2]).setColor(color).setNormal(pose, normal).setLineWidth(lineWidth);
                  buffer.addVertex(pose, segments[o + 3], segments[o + 4], segments[o + 5]).setColor(color).setNormal(pose, normal).setLineWidth(lineWidth);
               }
            });
            this.count = 0;
         }
      }

      public boolean isEmpty() {
         return this.count == 0;
      }
   }
}
