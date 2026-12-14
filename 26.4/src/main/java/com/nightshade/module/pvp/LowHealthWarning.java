package com.nightshade.module.pvp;

import com.nightshade.event.events.HudRenderEvent;
import com.nightshade.event.events.TickEvent;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.render.ColorUtil;
import com.nightshade.util.EffectProbe;
import com.nightshade.util.Sounds;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class LowHealthWarning extends Module {
   private final NumberSetting hearts = this.add(new NumberSetting("Hearts", "Warn at or below this many hearts", 4.0, 1.0, 10.0, 0.5, " hearts"));
   private final BooleanSetting absorption = this.add(new BooleanSetting("Count Absorption", "Include golden hearts", true));
   private final ColorSetting color = this.add(new ColorSetting("Color", "Glow colour", -1325457344));
   private final NumberSetting thickness = this.add(new NumberSetting("Thickness", "Width of the glow", 40.0, 10.0, 120.0, 5.0, "px"));
   private final BooleanSetting pulse = this.add(new BooleanSetting("Pulse", "Pulse the glow", true));
   private final BooleanSetting heartbeat = this.add(new BooleanSetting("Heartbeat", "Play a soft heartbeat sound", false));
   private int beatTicks;

   public LowHealthWarning() {
      super("Low Health Warning", "Screen glow and heartbeat at low health", ModuleCategory.PVP);
      this.listen(HudRenderEvent.class, event -> this.render(event.context()));
      this.listen(TickEvent.Post.class, event -> this.tick());
   }

   public boolean isLow() {
      if (mc.player != null && !mc.player.isCreative() && !mc.player.isSpectator() && !mc.player.isDeadOrDying()) {
         float health = mc.player.getHealth() + (this.absorption.get() ? mc.player.getAbsorptionAmount() : 0.0F);
         return health <= this.hearts.get() * 2.0;
      } else {
         return false;
      }
   }

   private void tick() {
      if (this.heartbeat.get() && this.isLow()) {
         if (--this.beatTicks <= 0) {
            Sounds.play("Hat", 0.6F, 0.5F);
            this.beatTicks = 20;
         }
      } else {
         this.beatTicks = 0;
      }
   }

   private void render(GuiGraphicsExtractor ctx) {
      if (this.isLow() && !mc.gui.hud.isHidden()) {
         float strength = 1.0F;
         if (this.pulse.get()) {
            strength = 0.55F + 0.45F * (float)Math.abs(Math.sin(System.currentTimeMillis() / 300.0));
         }

         EffectProbe.hit("Low Health Warning");
         int base = this.color.argb();
         int edge = ColorUtil.fade(base, strength);
         int clear = base & 16777215;
         int w = ctx.guiWidth();
         int h = ctx.guiHeight();
         int t = this.thickness.get().intValue();
         ctx.fillGradient(0, 0, w, t, edge, clear);
         ctx.fillGradient(0, h - t, w, h, clear, edge);
         int steps = Math.max(1, t / 2);

         for (int i = 0; i < steps; i++) {
            int c = ColorUtil.fade(edge, 1.0F - (float)i / steps);
            int x = i * t / steps;
            int x2 = (i + 1) * t / steps;
            ctx.fill(x, 0, x2, h, c);
            ctx.fill(w - x2, 0, w - x, h, c);
         }
      }
   }
}
