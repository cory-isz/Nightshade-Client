package com.nightshade.util;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

public final class LastPlayed {
   private static final Gson GSON = new Gson();
   private static LastPlayed.Entry cached;
   private static boolean loaded;

   private LastPlayed() {
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("last_played.json");
   }

   public static synchronized LastPlayed.Entry get() {
      if (!loaded) {
         loaded = true;

         try {
            Path f = file();
            if (Files.isRegularFile(f)) {
               JsonObject o = (JsonObject)GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), JsonObject.class);
               cached = new LastPlayed.Entry(
                  LastPlayed.Kind.valueOf(o.get("kind").getAsString()), o.get("id").getAsString(), o.get("name").getAsString(), o.get("time").getAsLong()
               );
            }
         } catch (Exception var2) {
            cached = null;
         }
      }

      return cached != null
            && cached.kind() == LastPlayed.Kind.WORLD
            && !Files.isDirectory(Minecraft.getInstance().gameDirectory.toPath().resolve("saves").resolve(cached.id()))
         ? null
         : cached;
   }

   public static synchronized void recordJoin(Minecraft mc) {
      try {
         LastPlayed.Entry entry = null;
         MinecraftServer server = mc.getSingleplayerServer();
         if (server != null) {
            Path root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
            String folder = root.getFileName().toString();
            entry = new LastPlayed.Entry(LastPlayed.Kind.WORLD, folder, server.getWorldData().getLevelName(), System.currentTimeMillis());
         } else {
            ServerData data = mc.getCurrentServer();
            if (data != null && data.ip != null && !data.ip.isBlank()) {
               ServerMeta.recordJoin(data.ip);
               entry = new LastPlayed.Entry(
                  LastPlayed.Kind.SERVER, data.ip, data.name != null && !data.name.isBlank() ? data.name : data.ip, System.currentTimeMillis()
               );
            }
         }

         if (entry == null) {
            return;
         }

         cached = entry;
         loaded = true;
         JsonObject o = new JsonObject();
         o.addProperty("kind", entry.kind().name());
         o.addProperty("id", entry.id());
         o.addProperty("name", entry.name());
         o.addProperty("time", entry.time());
         Path f = file();
         Files.createDirectories(f.getParent());
         Files.writeString(f, GSON.toJson(o), StandardCharsets.UTF_8);
      } catch (Exception var5) {
         Log.warn("Could not remember the last played world: " + var5.getMessage());
      }
   }

   public record Entry(LastPlayed.Kind kind, String id, String name, long time) {
   }

   public static enum Kind {
      WORLD,
      SERVER;
   }
}
