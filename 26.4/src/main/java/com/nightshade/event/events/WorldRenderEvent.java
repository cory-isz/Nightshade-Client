package com.nightshade.event.events;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelSubmitContext;

public final class WorldRenderEvent {
   private LevelSubmitContext context;

   public WorldRenderEvent set(LevelSubmitContext context) {
      this.context = context;
      return this;
   }

   public LevelSubmitContext context() {
      return this.context;
   }
}
