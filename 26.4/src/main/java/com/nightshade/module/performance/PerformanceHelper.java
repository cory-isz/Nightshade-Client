package com.nightshade.module.performance;

import com.nightshade.NightshadeClient;
import com.nightshade.event.events.TickEvent;
import com.nightshade.mods.SmartPreset;
import com.nightshade.mods.SpikeWatch;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;

/** Spots what makes the game stutter and gives tips. It only ever suggests: it never changes a setting by itself. */
public final class PerformanceHelper extends Module {
   private final BooleanSetting spikeAlerts = this.add(new BooleanSetting("Lag Spike Alerts", "After a big stutter, tell me what caused it", true));
   private final BooleanSetting memoryCheck = this.add(new BooleanSetting("Memory Check", "Warn if Minecraft has too little or far too much memory", true));
   private final BooleanSetting lowFpsTips = this.add(new BooleanSetting("Low FPS Tips", "Suggest a lighter preset if FPS stays low for a while", true));
   private SpikeWatch.Spike told;
   private long lastAlert;
   private boolean memoryChecked;
   private boolean tipGiven;
   private int lowChecks;
   private int ticks;

   public PerformanceHelper() {
      super("Lag Spike Finder", "Finds what causes lag spikes, checks Minecraft's memory and suggests a lighter preset when FPS stays low", ModuleCategory.PERFORMANCE);
      this.enabledByDefault();
      this.listen(TickEvent.Post.class, event -> this.onTick());
   }

   private void onTick() {
      if (mc.level == null || mc.player == null) {
         this.lowChecks = 0;
         return;
      }

      if (this.spikeAlerts.get()) {
         SpikeWatch.Spike s = SpikeWatch.last();
         long now = System.currentTimeMillis();
         if (s != null && s != this.told && now - s.at() < 5000L) {
            this.told = s;
            if (now - this.lastAlert > 20000L) {
               this.lastAlert = now;
               NightshadeClient.client().notifications().warn("Lag spike: " + Math.round(s.ms()) + " ms", "Caused by " + s.cause());
            }
         }
      }

      if (this.memoryCheck.get() && !this.memoryChecked && ++this.ticks > 200) {
         this.memoryChecked = true;
         String tip = SpikeWatch.memoryTip(Runtime.getRuntime().maxMemory(), SpikeWatch.physicalMemory());
         if (tip != null) {
            NightshadeClient.client().notifications().warn("Memory check", tip);
         }
      }

      if (this.lowFpsTips.get() && !this.tipGiven && mc.player.tickCount % 200 == 0) {
         double[] st = new double[4];
         NightshadeClient.client().frameTimes().stats(st);
         this.lowChecks = st[0] > 0.0 && st[0] < 40.0 ? this.lowChecks + 1 : 0;
         if (this.lowChecks >= 12) { // two minutes in a row
            this.tipGiven = true;
            SmartPreset.Tier now = SmartPreset.current(mc.options);
            SmartPreset.Tier better = SmartPreset.recommend(now, st[0], st[1], 60);
            if (better.ordinal() > now.ordinal()) {
               NightshadeClient.client().notifications().info("FPS has been low",
                  "About " + Math.round(st[0]) + " FPS for 2 minutes. The " + better.label + " preset in Options > Boost FPS could help. Nothing was changed.");
            }
         }
      }
   }
}
