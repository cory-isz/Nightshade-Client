package com.nightshade.module.utility;

import com.nightshade.NightshadeClient;
import com.nightshade.event.events.TickEvent;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.replay.ReplayRecorder;
import com.nightshade.util.EffectProbe;
import java.nio.file.Path;

public final class FightReplay extends Module {
   private final NumberSetting length = this.add(new NumberSetting("Length", "How many seconds a saved clip covers", 30.0, 10.0, 60.0, 5.0, "s"));
   private final NumberSetting radius = this.add(new NumberSetting("Radius", "Record players within this distance", 32.0, 8.0, 64.0, 4.0, " blocks"));

   public FightReplay() {
      super("Fight Replay", "Records the last seconds of nearby players so you can save and rewatch fights", ModuleCategory.UTILITY);
      this.listen(TickEvent.Post.class, event -> {
         ReplayRecorder.tick(this.length.intValue(), this.radius.get());
         if (ReplayRecorder.bufferedTicks() > 0) {
            EffectProbe.hit("Fight Replay");
         }
      });
   }

   @Override
   protected void onDisable() {
      ReplayRecorder.clear();
   }

   public static void saveClip() {
      try {
         Path file = ReplayRecorder.save();
         if (file == null) {
            NightshadeClient.client().notifications().warn("Fight Replay", "Nothing recorded yet - turn on Fight Replay first");
         } else {
            NightshadeClient.client().notifications().success("Fight Replay", "Saved " + file.getFileName() + " - watch it in Replays");
         }
      } catch (Exception var1) {
         NightshadeClient.client().notifications().warn("Fight Replay", "Could not save: " + var1.getMessage());
      }
   }
}
