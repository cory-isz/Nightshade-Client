package com.nightshade.event.events;

import com.nightshade.event.Cancellable;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;

public final class BlockOutlineEvent extends Cancellable {
   private final LevelSubmitContext context;
   private final BlockOutlineRenderState outline;

   public BlockOutlineEvent(LevelSubmitContext context, BlockOutlineRenderState outline) {
      this.context = context;
      this.outline = outline;
   }

   public LevelSubmitContext context() {
      return this.context;
   }

   public BlockOutlineRenderState outline() {
      return this.outline;
   }
}
