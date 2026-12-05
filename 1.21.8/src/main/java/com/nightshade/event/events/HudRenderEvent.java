package com.nightshade.event.events;

import net.minecraft.client.gui.GuiGraphics;

public final class HudRenderEvent {
   private GuiGraphics context;
   private float tickDelta;

   public HudRenderEvent set(GuiGraphics context, float tickDelta) {
      this.context = context;
      this.tickDelta = tickDelta;
      return this;
   }

   public GuiGraphics context() {
      return this.context;
   }

   public float tickDelta() {
      return this.tickDelta;
   }
}
