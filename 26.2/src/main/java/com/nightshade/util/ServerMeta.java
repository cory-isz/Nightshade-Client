package com.nightshade.util;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.Map.Entry;
import net.fabricmc.loader.api.FabricLoader;

public final class ServerMeta {
   private static final Gson GSON = new Gson();
   private static JsonObject data;

   private ServerMeta() {
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("servers.json");
   }

   private static String key(String ip) {
      return ip == null ? "" : ip.trim().toLowerCase(Locale.ROOT);
   }

   private static synchronized JsonObject data() {
      if (data == null) {
         try {
            Path f = file();
            data = Files.isRegularFile(f) ? (JsonObject)GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), JsonObject.class) : new JsonObject();
         } catch (Exception var1) {
            data = new JsonObject();
         }

         if (data == null) {
            data = new JsonObject();
         }
      }

      return data;
   }

   private static JsonObject entry(String ip) {
      JsonObject d = data();
      String k = key(ip);
      if (!d.has(k) || !d.get(k).isJsonObject()) {
         d.add(k, new JsonObject());
      }

      return d.getAsJsonObject(k);
   }

   private static synchronized void save() {
      try {
         Files.createDirectories(file().getParent());
         Files.writeString(file(), GSON.toJson(data()), StandardCharsets.UTF_8);
      } catch (Exception var1) {
         Log.warn("Could not save server data: " + var1.getMessage());
      }
   }

   public static synchronized void recordJoin(String ip) {
      entry(ip).addProperty("last", System.currentTimeMillis());
      save();
   }

   public static synchronized long lastJoined(String ip) {
      JsonObject d = data();
      String k = key(ip);
      return d.has(k) && d.getAsJsonObject(k).has("last") ? d.getAsJsonObject(k).get("last").getAsLong() : 0L;
   }

   public static synchronized String folder(String ip) {
      JsonObject d = data();
      String k = key(ip);
      return d.has(k) && d.getAsJsonObject(k).has("folder") ? d.getAsJsonObject(k).get("folder").getAsString() : "";
   }

   public static synchronized void setFolder(String ip, String folder) {
      if (folder != null && !folder.isBlank()) {
         entry(ip).addProperty("folder", folder.trim());
      } else {
         entry(ip).remove("folder");
      }

      save();
   }

   public static synchronized List<String> folders() {
      TreeSet<String> out = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

      for (Entry<String, JsonElement> e : data().entrySet()) {
         if (e.getValue().isJsonObject() && e.getValue().getAsJsonObject().has("folder")) {
            out.add(e.getValue().getAsJsonObject().get("folder").getAsString());
         }
      }

      return new ArrayList<>(out);
   }
}
