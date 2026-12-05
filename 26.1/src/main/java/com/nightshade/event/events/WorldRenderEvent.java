package com.nightshade.event.events;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;

public final class WorldRenderEvent {
   private LevelRenderContext context;

   public WorldRenderEvent set(LevelRenderContext context) {
      this.context = context;
      return this;
   }

   public LevelRenderContext context() {
      return this.context;
   }
}
