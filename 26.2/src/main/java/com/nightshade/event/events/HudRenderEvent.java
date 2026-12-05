package com.nightshade.event.events;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class HudRenderEvent {
   private GuiGraphicsExtractor context;
   private float tickDelta;

   public HudRenderEvent set(GuiGraphicsExtractor context, float tickDelta) {
      this.context = context;
      this.tickDelta = tickDelta;
      return this;
   }

   public GuiGraphicsExtractor context() {
      return this.context;
   }

   public float tickDelta() {
      return this.tickDelta;
   }
}
