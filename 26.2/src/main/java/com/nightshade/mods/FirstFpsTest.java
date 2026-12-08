package com.nightshade.mods;

import com.nightshade.NightshadeClient;
import com.nightshade.util.Log;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/** Runs one quiet 15 second FPS test the first time someone plays, then suggests a preset. It never changes settings by itself. */
public final class FirstFpsTest {
   private static final int DELAY_TICKS = 400;
   private static int inWorldTicks;
   private static Boolean done;

   private FirstFpsTest() {
   }

   private static Path marker() {
      return FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("first-fps-test.done");
   }

   public static void tick(Minecraft mc) {
      if (done == null) {
         done = Files.exists(marker()) || PerformancePack.latest() != null;
      }

      if (done || mc.level == null || mc.player == null) {
         inWorldTicks = 0;
      } else if (++inWorldTicks >= DELAY_TICKS && mc.gui.screen() == null && !PerformancePack.testing()) {
         done = true;

         try {
            Files.createDirectories(marker().getParent());
            Files.writeString(marker(), "1");
         } catch (Exception e) {
            Log.warn("Could not save the first FPS test marker: {}", e.toString());
         }

         NightshadeClient.client().notifications().info("Quick FPS test", "Checking your FPS for 15 seconds to suggest settings - nothing will change");
         PerformancePack.startTest(r -> {
            if (r != null) {
               NightshadeClient.client().notifications().success("Quick FPS test", message(r.fps(), r.low()));
            }
         });
      }
   }

   static String message(double fps, double low) {
      SmartPreset.Tier now = SmartPreset.current(Minecraft.getInstance().options);
      SmartPreset.Tier sug = SmartPreset.recommend(now, fps, low, 60);
      String head = Math.round(fps) + " fps on average. ";
      return sug == now
         ? head + "Your settings suit your PC."
         : head + "Try the " + sug.label + " preset in Options > Boost FPS.";
   }
}
