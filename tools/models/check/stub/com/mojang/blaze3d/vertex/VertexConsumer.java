package com.mojang.blaze3d.vertex;

/** Test stand-in for Minecraft's VertexConsumer: records vertex positions. */
public interface VertexConsumer {
   VertexConsumer addVertex(PoseStack.Pose pose, float x, float y, float z);
   default VertexConsumer setColor(int c) { return this; }
   default VertexConsumer setUv(float u, float v) { return this; }
   default VertexConsumer setOverlay(int o) { return this; }
   default VertexConsumer setLight(int l) { return this; }
   default VertexConsumer setNormal(PoseStack.Pose pose, float x, float y, float z) { return this; }
}
