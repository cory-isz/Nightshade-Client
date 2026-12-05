package com.nightshade.mods;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.nightshade.NightshadeClient;
import com.nightshade.util.Log;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import org.jetbrains.annotations.Nullable;

public final class PerformancePack {
   public static final List<PerformancePack.Part> PARTS = List.of(
      new PerformancePack.Part("sodium", "sodium", "Sodium", "Much faster rendering - usually the biggest FPS gain", List.of("optifabric")),
      new PerformancePack.Part("lithium", "lithium", "Lithium", "Faster game logic: mobs, physics, redstone", List.of()),
      new PerformancePack.Part("ferrite-core", "ferritecore", "FerriteCore", "Uses a lot less memory", List.of()),
      new PerformancePack.Part("immediatelyfast", "immediatelyfast", "ImmediatelyFast", "Faster HUD, text and menu drawing", List.of("optifabric")),
      new PerformancePack.Part("modernfix", "modernfix", "ModernFix", "Faster loading and fewer stutters", List.of("optifabric")),
      new PerformancePack.Part("entityculling", "entityculling", "Entity Culling", "Skips mobs and chests hidden behind walls", List.of())
   );
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final long TEST_NANOS = 15000000000L;
   private static PerformancePack.Data data;
   private static Path file;
   private static long testStart = -1L;
   private static long lastFrame = -1L;
   private static long[] samples = new long[4096];
   private static int count;
   private static long total;
   @Nullable
   private static Consumer<PerformancePack.Result> onDone;

   private PerformancePack() {
   }

   private static synchronized PerformancePack.Data data() {
      if (data == null) {
         file = FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("performance-pack.json");

         try {
            data = Files.exists(file) ? (PerformancePack.Data)GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), PerformancePack.Data.class) : null;
         } catch (Exception var1) {
            data = null;
         }

         if (data == null) {
            data = new PerformancePack.Data();
         }

         if (data.files == null) {
            data.files = new LinkedHashMap<>();
         }
      }

      return data;
   }

   private static synchronized void save() {
      try {
         Files.createDirectories(file.getParent());
         Files.writeString(file, GSON.toJson(data), StandardCharsets.UTF_8);
      } catch (IOException var1) {
         Log.warn("Could not save the Performance Pack state: {}", var1.toString());
      }
   }

   public static String gameVersion() {
      return SharedConstants.getCurrentVersion().name();
   }

   public static boolean loaded(PerformancePack.Part part) {
      return FabricLoader.getInstance().isModLoaded(part.modId());
   }

   public static int loadedCount() {
      int n = 0;

      for (PerformancePack.Part p : PARTS) {
         if (loaded(p)) {
            n++;
         }
      }

      return n;
   }

   public static synchronized List<String> installedFiles(PerformancePack.Part part) {
      Path mods = modsDir();
      List<String> out = new ArrayList<>();

      for (String f : data().files.getOrDefault(part.slug(), List.of())) {
         if (Files.exists(mods.resolve(f))) {
            out.add(f);
         }
      }

      return out;
   }

   public static synchronized boolean anyInstalledByUs() {
      for (PerformancePack.Part p : PARTS) {
         if (!installedFiles(p).isEmpty()) {
            return true;
         }
      }

      return false;
   }

   @Nullable
   public static synchronized PerformancePack.Result before() {
      return data().before;
   }

   @Nullable
   public static synchronized PerformancePack.Result after() {
      return data().after;
   }

   @Nullable
   public static synchronized Integer gainPercent() {
      PerformancePack.Data d = data();
      return d.before != null && d.after != null && !(d.before.fps() <= 0.0) ? (int)Math.round((d.after.fps() / d.before.fps() - 1.0) * 100.0) : null;
   }

   private static Path modsDir() {
      return NightshadeClient.client().mods().modsDir();
   }

   public static Map<PerformancePack.Part, PerformancePack.State> check(ModrinthClient modrinth) {
      Map<PerformancePack.Part, PerformancePack.State> out = new LinkedHashMap<>();

      for (PerformancePack.Part p : PARTS) {
         out.put(p, stateOf(p, modrinth));
      }

      return out;
   }

   private static PerformancePack.State stateOf(PerformancePack.Part p, ModrinthClient modrinth) {
      if (loaded(p)) {
         return PerformancePack.State.LOADED;
      } else if (!installedFiles(p).isEmpty()) {
         return PerformancePack.State.RESTART;
      } else if (conflict(p) != null) {
         return PerformancePack.State.CONFLICT;
      } else {
         try {
            return modrinth.candidateVersions(p.slug()).isEmpty() ? PerformancePack.State.UNAVAILABLE : PerformancePack.State.READY;
         } catch (Exception var3) {
            return PerformancePack.State.FAILED;
         }
      }
   }

   @Nullable
   public static String conflict(PerformancePack.Part p) {
      for (String id : p.conflicts()) {
         if (FabricLoader.getInstance().isModLoaded(id)) {
            return FabricLoader.getInstance().getModContainer(id).map(c -> c.getMetadata().getName()).orElse(id);
         }
      }

      return null;
   }

   public static List<String> install(PerformancePack.Part p, ModrinthClient modrinth, Consumer<String> status) throws IOException, InterruptedException {
      List<String> written = modrinth.install(p.slug(), modsDir(), status);
      if (!written.isEmpty()) {
         synchronized (PerformancePack.class) {
            List<String> list = new ArrayList<>(data().files.getOrDefault(p.slug(), List.of()));

            for (String w : written) {
               if (!list.contains(w)) {
                  list.add(w);
               }
            }

            data().files.put(p.slug(), list);
            save();
         }
      }

      return written;
   }

   public static synchronized int uninstall() {
      int n = 0;
      Path mods = modsDir();

      for (List<String> files : data().files.values()) {
         for (String f : files) {
            Path jar = mods.resolve(f);
            if (Files.exists(jar)) {
               NightshadeClient.client().mods().deleteFile(jar);
               n++;
            }
         }
      }

      data().files.clear();
      data().after = null;
      save();
      return n;
   }

   public static boolean testing() {
      return testStart >= 0L;
   }

   public static int secondsLeft() {
      return testing() ? (int)Math.max(0L, (15000000000L - (System.nanoTime() - testStart) + 999999999L) / 1000000000L) : 0;
   }

   public static void startTest(@Nullable Consumer<PerformancePack.Result> done) {
      testStart = System.nanoTime();
      lastFrame = -1L;
      count = 0;
      total = 0L;
      onDone = done;
   }

   public static void cancelTest() {
      testStart = -1L;
      onDone = null;
   }

   public static void onFrame() {
      if (testStart >= 0L) {
         long now = System.nanoTime();
         if (lastFrame >= 0L) {
            long d = now - lastFrame;
            if (d < 1000000000L) {
               if (count == samples.length) {
                  samples = Arrays.copyOf(samples, samples.length * 2);
               }

               samples[count++] = d;
               total += d;
            }
         }

         lastFrame = now;
         if (now - testStart >= 15000000000L) {
            finishTest();
         }
      }
   }

   private static void finishTest() {
      Consumer<PerformancePack.Result> done = onDone;
      testStart = -1L;
      onDone = null;
      if (count < 10) {
         if (done != null) {
            done.accept(null);
         }
      } else {
         long[] sorted = Arrays.copyOf(samples, count);
         Arrays.sort(sorted);
         int lowN = Math.max(1, count / 100);
         long lowTotal = 0L;

         for (int i = count - lowN; i < count; i++) {
            lowTotal += sorted[i];
         }

         PerformancePack.Result r = new PerformancePack.Result(
            1.0E9 / ((double)total / count), 1.0E9 / ((double)lowTotal / lowN), System.currentTimeMillis(), loadedCount()
         );
         record(r);
         if (done != null) {
            done.accept(r);
         }
      }
   }

   public static synchronized void record(PerformancePack.Result r) {
      if (r.packMods() == 0) {
         data().before = r;
         data().after = null;
      } else {
         data().after = r;
      }

      save();
   }

   public static synchronized void resetForTest() {
      data = null;
      data().files.clear();
      data().before = null;
      data().after = null;
      save();
   }

   private static final class Data {
      Map<String, List<String>> files = new LinkedHashMap<>();
      PerformancePack.Result before;
      PerformancePack.Result after;
   }

   public record Part(String slug, String modId, String name, String what, List<String> conflicts) {
   }

   public record Result(double fps, double low, long when, int packMods) {
   }

   public static enum State {
      CHECKING("Checking..."),
      READY("Will install"),
      LOADED("Installed"),
      RESTART("Restart to load"),
      UNAVAILABLE("Not out for this version yet"),
      CONFLICT("Skipped"),
      FAILED("Failed");

      public final String label;

      private State(String label) {
         this.label = label;
      }
   }
}
