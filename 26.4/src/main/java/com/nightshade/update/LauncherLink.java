package com.nightshade.update;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** Launcher Link (1.57): the Nightshade Launcher writes launcher.json before it starts the game; the game asks it for updates with update-request.json. */
public final class LauncherLink {
   private LauncherLink() {
   }

   private static Path dir() {
      return FabricLoader.getInstance().getConfigDir().resolve("nightshade");
   }

   /** True when this game was started by the Nightshade Launcher. */
   public static boolean present() {
      return Files.isRegularFile(dir().resolve("launcher.json"));
   }

   public static boolean updateRequested() {
      return Files.isRegularFile(dir().resolve("update-request.json"));
   }

   /** Asks the launcher to install the newest Nightshade once the game closes. The game never replaces its own jar. */
   public static boolean requestUpdate(String version) {
      try {
         Files.createDirectories(dir());
         Files.writeString(dir().resolve("update-request.json"), "{\"version\":\"" + version.replaceAll("[^0-9A-Za-z.+-]", "") + "\"}", StandardCharsets.UTF_8);
         return true;
      } catch (Exception var2) {
         return false;
      }
   }
}
