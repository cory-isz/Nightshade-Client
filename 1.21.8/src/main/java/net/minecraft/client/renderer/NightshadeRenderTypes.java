package net.minecraft.client.renderer;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;
import net.minecraft.client.renderer.RenderStateShard.LineStateShard;
import net.minecraft.client.renderer.RenderType.CompositeState;
import net.minecraft.resources.ResourceLocation;

public final class NightshadeRenderTypes {
   private static final RenderPipeline OVERLAY_LINES = RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
      .withLocation(ResourceLocation.fromNamespaceAndPath("nightshade", "pipeline/overlay_lines"))
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .build();
   private static final Map<Long, RenderType> CACHE = new HashMap<>();

   private NightshadeRenderTypes() {
   }

   public static synchronized RenderType lines(float width, boolean throughWalls) {
      float w = Math.round(Math.max(0.5F, width) * 2.0F) / 2.0F;
      long key = (long)(w * 2.0F) << 1 | (throughWalls ? 1 : 0);
      return CACHE.computeIfAbsent(
         key,
         k -> RenderType.create(
            throughWalls ? "nightshade_overlay_lines" : "nightshade_lines",
            1536,
            throughWalls ? OVERLAY_LINES : RenderPipelines.LINES,
            CompositeState.builder()
               .setLineState(new LineStateShard(OptionalDouble.of(w)))
               .setLayeringState(RenderStateShard.VIEW_OFFSET_Z_LAYERING)
               .setOutputState(RenderStateShard.ITEM_ENTITY_TARGET)
               .createCompositeState(false)
         )
      );
   }
}
