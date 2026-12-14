package com.nightshade.account;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;
import org.jetbrains.annotations.Nullable;

public final class SkinLibrary {
   public static final int MAX = 60;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static SkinLibrary instance;
   private final Path dir;
   private SkinLibrary.Data data = new SkinLibrary.Data();

   private SkinLibrary(Path dir) {
      this.dir = dir;
      this.load();
   }

   public static synchronized SkinLibrary get() {
      if (instance == null) {
         instance = new SkinLibrary(FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("skins"));
      }

      return instance;
   }

   private Path index() {
      return this.dir.resolve("skins.json");
   }

   private Path file(SkinLibrary.Entry entry) {
      return this.dir.resolve(entry.id + ".png");
   }

   private void load() {
      try {
         if (Files.exists(this.index())) {
            SkinLibrary.Data loaded = (SkinLibrary.Data)GSON.fromJson(
               Files.readString(this.index(), StandardCharsets.UTF_8), (new TypeToken<SkinLibrary.Data>() {
                  {
                     Objects.requireNonNull(SkinLibrary.this);
                  }
               }).getType()
            );
            if (loaded != null && loaded.skins != null) {
               loaded.skins.removeIf(ex -> ex == null || ex.id == null || !ex.id.matches("[a-z0-9]{1,32}") || !Files.exists(this.dir.resolve(ex.id + ".png")));
               this.data = loaded;
            }
         }
      } catch (Exception var2) {
         this.data = new SkinLibrary.Data();
      }
   }

   private void save() {
      try {
         Files.createDirectories(this.dir);
         Path tmp = this.dir.resolve("skins.json.tmp");
         Files.writeString(tmp, GSON.toJson(this.data), StandardCharsets.UTF_8);
         Files.move(tmp, this.index(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
      } catch (IOException var2) {
      }
   }

   public synchronized List<SkinLibrary.Entry> entries() {
      return List.copyOf(this.data.skins);
   }

   @Nullable
   public synchronized SkinLibrary.Entry byId(@Nullable String id) {
      for (SkinLibrary.Entry e : this.data.skins) {
         if (e.id.equals(id)) {
            return e;
         }
      }

      return null;
   }

   @Nullable
   public synchronized String worn() {
      return this.data.worn;
   }

   public synchronized void markWorn(@Nullable SkinLibrary.Entry entry) {
      this.data.worn = entry == null ? null : entry.id;
      this.save();
   }

   public synchronized SkinLibrary.Entry add(String name, byte[] png, boolean slim, String source) throws IOException {
      String problem = validate(png);
      if (problem != null) {
         throw new IOException(problem);
      } else {
         for (SkinLibrary.Entry e : this.data.skins) {
            try {
               if (Arrays.equals(Files.readAllBytes(this.file(e)), png)) {
                  e.slim = slim;
                  this.save();
                  return e;
               }
            } catch (IOException var9) {
            }
         }

         if (this.data.skins.size() >= 60) {
            throw new IOException("Your skin library is full (60) - delete one first");
         } else {
            String id = UUID.randomUUID().toString().replace("-", "").substring(0, 16).toLowerCase(Locale.ROOT);
            SkinLibrary.Entry entry = new SkinLibrary.Entry(id, cleanName(name), slim, System.currentTimeMillis(), source);
            Files.createDirectories(this.dir);
            Files.write(this.file(entry), png);
            this.data.skins.add(0, entry);
            this.save();
            return entry;
         }
      }
   }

   public synchronized byte[] png(SkinLibrary.Entry entry) throws IOException {
      return Files.readAllBytes(this.file(entry));
   }

   public synchronized void remove(SkinLibrary.Entry entry) {
      this.data.skins.removeIf(e -> e.id.equals(entry.id));
      if (entry.id.equals(this.data.worn)) {
         this.data.worn = null;
      }

      try {
         Files.deleteIfExists(this.file(entry));
      } catch (IOException var3) {
      }

      this.save();
   }

   public synchronized void setSlim(SkinLibrary.Entry entry, boolean slim) {
      SkinLibrary.Entry e = this.byId(entry.id);
      if (e != null) {
         e.slim = slim;
         this.save();
      }
   }

   public synchronized void rename(SkinLibrary.Entry entry, String name) {
      SkinLibrary.Entry e = this.byId(entry.id);
      if (e != null) {
         e.name = cleanName(name);
         this.save();
      }
   }

   static String cleanName(String name) {
      String n = name == null ? "" : name.replaceAll("(?i)\\.png$", "").replaceAll("[\\p{Cntrl}]", "").trim();
      if (n.isEmpty()) {
         n = "Skin";
      }

      return n.length() > 24 ? n.substring(0, 24) : n;
   }

   @Nullable
   public static String validate(byte[] png) {
      if (png == null
         || png.length < 24
         || (png[0] & 255) != 137
         || png[1] != 80
         || png[2] != 78
         || png[3] != 71
         || png[12] != 73
         || png[13] != 72
         || png[14] != 68
         || png[15] != 82) {
         return "Not a valid PNG image";
      } else if (png.length > 262144) {
         return "That file is too big for a skin";
      } else {
         int w = (png[16] & 255) << 24 | (png[17] & 255) << 16 | (png[18] & 255) << 8 | png[19] & 255;
         int h = (png[20] & 255) << 24 | (png[21] & 255) << 16 | (png[22] & 255) << 8 | png[23] & 255;
         return w == 64 && (h == 64 || h == 32) ? null : "A skin must be 64x64 (or old-style 64x32) pixels - this one is " + w + "x" + h;
      }
   }

   public static boolean legacy(byte[] png) {
      return png.length >= 24 && (png[23] & 255) == 32 && png[20] == 0 && png[21] == 0 && png[22] == 0;
   }

   public static synchronized void resetForTest(Path dir) {
      instance = new SkinLibrary(dir);
   }

   private static final class Data {
      List<SkinLibrary.Entry> skins = new ArrayList<>();
      String worn;
   }

   public static final class Entry {
      public String id;
      public String name;
      public boolean slim;
      public long added;
      public String source;

      Entry(String id, String name, boolean slim, long added, String source) {
         this.id = id;
         this.name = name;
         this.slim = slim;
         this.added = added;
         this.source = source;
      }
   }
}
