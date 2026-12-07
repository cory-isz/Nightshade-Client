package com.nightshade.util;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.Map.Entry;
import net.fabricmc.loader.api.FabricLoader;

/** Resource pack favourites, folders and saved pack sets (config/nightshade/packs.json). */
public final class PackMeta {
   private static final Gson GSON = new Gson();
   private static JsonObject data;

   private PackMeta() {
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("packs.json");
   }

   private static synchronized JsonObject data() {
      if (data == null) {
         try {
            Path f = file();
            data = Files.isRegularFile(f) ? GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), JsonObject.class) : null;
         } catch (Exception e) {
            data = null;
         }

         if (data == null) {
            data = new JsonObject();
         }

         for (String k : new String[]{"packs", "sets"}) {
            if (!data.has(k) || !data.get(k).isJsonObject()) {
               data.add(k, new JsonObject());
            }
         }
      }

      return data;
   }

   private static JsonObject packs() {
      return data().getAsJsonObject("packs");
   }

   private static JsonObject entry(String id) {
      JsonObject p = packs();
      if (!p.has(id) || !p.get(id).isJsonObject()) {
         p.add(id, new JsonObject());
      }

      return p.getAsJsonObject(id);
   }

   private static synchronized void save() {
      try {
         Files.createDirectories(file().getParent());
         Files.writeString(file(), GSON.toJson(data()), StandardCharsets.UTF_8);
      } catch (Exception e) {
         Log.warn("Could not save pack data: " + e.getMessage());
      }
   }

   public static synchronized boolean favourite(String id) {
      JsonObject p = packs();
      return p.has(id) && p.getAsJsonObject(id).has("fav");
   }

   public static synchronized void setFavourite(String id, boolean fav) {
      if (fav) {
         entry(id).addProperty("fav", true);
      } else {
         entry(id).remove("fav");
      }

      save();
   }

   public static synchronized String folder(String id) {
      JsonObject p = packs();
      return p.has(id) && p.getAsJsonObject(id).has("folder") ? p.getAsJsonObject(id).get("folder").getAsString() : "";
   }

   public static synchronized void setFolder(String id, String folder) {
      if (folder != null && !folder.isBlank()) {
         entry(id).addProperty("folder", folder.trim());
      } else {
         entry(id).remove("folder");
      }

      save();
   }

   public static synchronized List<String> folders() {
      TreeSet<String> out = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

      for (Entry<String, JsonElement> e : packs().entrySet()) {
         if (e.getValue().isJsonObject() && e.getValue().getAsJsonObject().has("folder")) {
            out.add(e.getValue().getAsJsonObject().get("folder").getAsString());
         }
      }

      return new ArrayList<>(out);
   }

   /** Saved sets in the order they were made; each value is the selected pack ids, lowest priority first. */
   public static synchronized Map<String, List<String>> sets() {
      Map<String, List<String>> out = new LinkedHashMap<>();

      for (Entry<String, JsonElement> e : data().getAsJsonObject("sets").entrySet()) {
         if (e.getValue().isJsonArray()) {
            List<String> ids = new ArrayList<>();
            e.getValue().getAsJsonArray().forEach(x -> ids.add(x.getAsString()));
            out.put(e.getKey(), ids);
         }
      }

      return out;
   }

   public static synchronized void saveSet(String name, List<String> ids) {
      JsonArray arr = new JsonArray();
      ids.forEach(arr::add);
      data().getAsJsonObject("sets").add(name.trim(), arr);
      save();
   }

   public static synchronized void deleteSet(String name) {
      data().getAsJsonObject("sets").remove(name);
      save();
   }
}
