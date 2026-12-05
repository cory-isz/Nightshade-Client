package com.nightshade.waypoint;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.nightshade.manager.ConfigManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.server.IntegratedServer;
import org.jetbrains.annotations.Nullable;

public final class WaypointManager {
   private static final int[] PALETTE = new int[]{-4745985, -10754917, -14249, -12868368, -41862, -24765};
   private final ConfigManager config;
   private final Path file;
   private final Map<String, List<Waypoint>> byWorld = new LinkedHashMap<>();
   private boolean loaded;

   public WaypointManager(ConfigManager config, Path configRoot) {
      this.config = config;
      this.file = configRoot.resolve("waypoints.json");
   }

   @Nullable
   public static String currentWorldKey() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.level == null) {
         return null;
      } else {
         IntegratedServer server = mc.getSingleplayerServer();
         if (server != null) {
            return "sp:" + server.getWorldData().getLevelName();
         } else {
            ServerData info = mc.getCurrentServer();
            return info != null ? "mp:" + info.ip.toLowerCase(Locale.ROOT) : "mp:unknown";
         }
      }
   }

   @Nullable
   public static String currentDimension() {
      Minecraft mc = Minecraft.getInstance();
      return mc.level == null ? null : mc.level.dimension().identifier().toString();
   }

   private void ensureLoaded() {
      if (!this.loaded) {
         this.loaded = true;
         if (Files.exists(this.file)) {
            JsonObject root = this.config.readJson(this.file);
            if (root != null) {
               for (Entry<String, JsonElement> world : root.entrySet()) {
                  if (world.getValue().isJsonArray()) {
                     List<Waypoint> list = new ArrayList<>();

                     for (JsonElement element : world.getValue().getAsJsonArray()) {
                        try {
                           JsonObject o = element.getAsJsonObject();
                           Waypoint waypoint = new Waypoint(
                              o.get("name").getAsString(),
                              o.get("x").getAsInt(),
                              o.get("y").getAsInt(),
                              o.get("z").getAsInt(),
                              o.get("dimension").getAsString(),
                              (int)Long.parseLong(o.get("color").getAsString(), 16)
                           );
                           waypoint.setVisible(!o.has("visible") || o.get("visible").getAsBoolean());
                           list.add(waypoint);
                        } catch (RuntimeException var9) {
                        }
                     }

                     this.byWorld.put(world.getKey(), list);
                  }
               }
            }
         }
      }
   }

   public List<Waypoint> current() {
      this.ensureLoaded();
      String key = currentWorldKey();
      return key == null ? List.of() : this.byWorld.computeIfAbsent(key, k -> new ArrayList<>());
   }

   public List<Waypoint> inDimension() {
      String dimension = currentDimension();
      List<Waypoint> result = new ArrayList<>();

      for (Waypoint waypoint : this.current()) {
         if (waypoint.dimension().equals(dimension)) {
            result.add(waypoint);
         }
      }

      return result;
   }

   @Nullable
   public Waypoint addHere(String name) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && currentWorldKey() != null) {
         List<Waypoint> list = this.current();
         String finalName = name != null && !name.isBlank() ? name.trim() : "Waypoint " + (list.size() + 1);
         Waypoint waypoint = new Waypoint(
            finalName, mc.player.getBlockX(), mc.player.getBlockY(), mc.player.getBlockZ(), currentDimension(), PALETTE[list.size() % PALETTE.length]
         );
         list.add(waypoint);
         this.save();
         return waypoint;
      } else {
         return null;
      }
   }

   @Nullable
   public Waypoint addAt(String name, int x, int y, int z) {
      if (currentWorldKey() == null) {
         return null;
      } else {
         List<Waypoint> list = this.current();
         String finalName = name != null && !name.isBlank() ? name.trim() : "Waypoint " + (list.size() + 1);
         Waypoint waypoint = new Waypoint(finalName, x, y, z, currentDimension(), PALETTE[list.size() % PALETTE.length]);
         list.add(waypoint);
         this.save();
         return waypoint;
      }
   }

   @Nullable
   public Waypoint replaceNamed(String name, int x, int y, int z, String dimension, int color) {
      if (currentWorldKey() == null) {
         return null;
      } else {
         List<Waypoint> list = this.current();
         list.removeIf(w -> w.name().equals(name));
         Waypoint waypoint = new Waypoint(name, x, y, z, dimension, color);
         list.add(waypoint);
         this.save();
         return waypoint;
      }
   }

   public void remove(Waypoint waypoint) {
      this.current().remove(waypoint);
      this.save();
   }

   public void save() {
      JsonObject root = new JsonObject();

      for (Entry<String, List<Waypoint>> world : this.byWorld.entrySet()) {
         JsonArray array = new JsonArray();

         for (Waypoint w : world.getValue()) {
            JsonObject o = new JsonObject();
            o.addProperty("name", w.name());
            o.addProperty("x", w.x());
            o.addProperty("y", w.y());
            o.addProperty("z", w.z());
            o.addProperty("dimension", w.dimension());
            o.addProperty("color", String.format("%08X", w.color()));
            o.addProperty("visible", w.visible());
            array.add(o);
         }

         if (!array.isEmpty()) {
            root.add(world.getKey(), array);
         }
      }

      this.config.write(this.file, root);
   }
}
