package com.nightshade.util;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.ClickGuiScreen;
import com.nightshade.module.Module;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * The 2.0 "every module checked" pass, for testing only: when config/nightshade/module-check.request exists, it waits
 * in a world, turns every module on for 30 seconds, opens the Modules menu, turns them back off, writes
 * module-check.txt (which modules failed) and closes the game. Without that file it does nothing.
 */
public final class ModuleCheck {
   private static int state = -1; // -1 unknown, 0 waiting, 1 running, 2 done/off
   private static int ticks;
   private static final List<Module> turnedOn = new ArrayList<>();

   private ModuleCheck() {
   }

   private static Path dir() {
      return FabricLoader.getInstance().getConfigDir().resolve("nightshade");
   }

   public static void tick(Minecraft mc) {
      if (state == 2) {
         return;
      } else if (state == -1) {
         state = Files.exists(dir().resolve("module-check.request")) ? 0 : 2;
         return;
      } else if (mc.level == null || mc.player == null) {
         return;
      }

      ticks++;
      var modules = NightshadeClient.client().modules();
      if (ticks == 100) {
         for (Module m : modules.getModules()) {
            if (m.isToggleable() && !m.isEnabled() && modules.setEnabled(m, true)) {
               turnedOn.add(m);
            }
         }

         Log.info("Module check: turned on " + turnedOn.size() + " modules");
      } else if (ticks == 700) {
         Screens.open(new ClickGuiScreen());
      } else if (ticks == 760) {
         Screens.open(null);
      } else if (ticks == 800) {
         List<String> failed = new ArrayList<>();
         for (Module m : turnedOn) {
            if (!m.isEnabled()) {
               failed.add(m.getName()); // switched off by the crash guard
            } else {
               modules.setEnabled(m, false);
            }
         }

         String report = "modules: " + modules.getModules().size() + "\nturned on: " + turnedOn.size() + "\nfailed: " + failed.size()
            + (failed.isEmpty() ? "" : "\n" + String.join("\n", failed)) + "\n";
         try {
            Files.writeString(dir().resolve("module-check.txt"), report, StandardCharsets.UTF_8);
            Files.deleteIfExists(dir().resolve("module-check.request"));
         } catch (Exception e) {
            Log.warn("Module check: could not write the report: {}", e.toString());
         }

         Log.info("Module check done: " + report.replace('\n', ' '));
         state = 2;
         mc.stop();
      }
   }
}
