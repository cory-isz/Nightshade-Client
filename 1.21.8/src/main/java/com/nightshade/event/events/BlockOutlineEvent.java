package com.nightshade.event.events;

import com.nightshade.event.Cancellable;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BlockOutlineEvent extends Cancellable {
   private final WorldRenderContext context;
   private final BlockOutlineEvent.Outline outline;

   public BlockOutlineEvent(WorldRenderContext context, BlockOutlineEvent.Outline outline) {
      this.context = context;
      this.outline = outline;
   }

   public WorldRenderContext context() {
      return this.context;
   }

   public BlockOutlineEvent.Outline outline() {
      return this.outline;
   }

   public record Outline(BlockPos pos, VoxelShape shape) {
   }
}
