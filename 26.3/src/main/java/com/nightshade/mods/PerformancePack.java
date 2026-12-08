package com.nightshade.mods;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.nightshade.NightshadeClient;
import com.nightshade.util.Log;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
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
   public static final int HISTORY_MAX = 10;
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

         if (data.history == null) {
            data.history = new ArrayList<>();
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
         int low01N = Math.max(1, count / 1000);
         long low01Total = 0L;

         for (int i = count - low01N; i < count; i++) {
            low01Total += sorted[i];
         }

         record(r);
         addBench(
            new PerformancePack.Bench(
               r.fps(),
               r.low(),
               1.0E9 / ((double)low01Total / low01N),
               (double)total / count / 1000000.0,
               r.when(),
               r.packMods(),
               renderDistance(),
               gameVersion(),
               NightshadeClient.VERSION,
               FabricLoader.getInstance().isModLoaded("sodium")
            )
         );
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

   private static int renderDistance() {
      try {
         return (Integer)Minecraft.getInstance().options.renderDistance().get();
      } catch (Exception var1) {
         return 0;
      }
   }

   public static synchronized void addBench(PerformancePack.Bench b) {
      data().history.add(0, b);

      while (data().history.size() > 10) {
         data().history.remove(data().history.size() - 1);
      }

      save();
   }

   public static synchronized List<PerformancePack.Bench> history() {
      return List.copyOf(data().history);
   }

   @Nullable
   public static synchronized PerformancePack.Bench latest() {
      return data().history.isEmpty() ? null : data().history.get(0);
   }

   public static String report(PerformancePack.Bench b) {
      StringBuilder out = new StringBuilder();
      out.append("Nightshade FPS test (").append(b.version() == null ? NightshadeClient.VERSION : b.version()).append(", Minecraft ").append(b.mc() == null ? gameVersion() : b.mc()).append(")\n");
      out.append("Average ")
         .append(Math.round(b.fps()))
         .append(" fps (")
         .append(String.format(Locale.ROOT, "%.1f", b.frameMs()))
         .append(" ms a frame), 1% low ")
         .append(Math.round(b.low()))
         .append(", 0.1% low ")
         .append(Math.round(b.low01()))
         .append("\n");
      out.append("Render distance ")
         .append(b.renderDistance())
         .append(", ")
         .append(b.packMods())
         .append(" of ")
         .append(PARTS.size())
         .append(" Performance Pack mods");
      if (b.sodium()) {
         out.append(" (Sodium on)");
      }

      out.append("\n");
      PerformancePack.Result before = before();
      if (before != null && b.packMods() > 0 && before.fps() > 0.0) {
         int gain = (int)Math.round((b.fps() - before.fps()) / before.fps() * 100.0);
         out.append(gain >= 0 ? "+" : "").append(gain).append("% vs before (").append(Math.round(before.fps())).append(" fps without the pack)\n");
      }

      Runtime rt = Runtime.getRuntime();
      out.append("Java ")
         .append(Runtime.version().feature())
         .append(", ")
         .append(rt.availableProcessors())
         .append(" CPU threads, ")
         .append(rt.maxMemory() / 1048576L)
         .append(" MB memory, ")
         .append(System.getProperty("os.name"))
         .append(" ")
         .append(System.getProperty("os.arch"));
      out.append("\n")
         .append(
            DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH)
               .format(LocalDateTime.ofInstant(Instant.ofEpochMilli(b.when()), ZoneId.systemDefault()))
         );
      return out.toString();
   }

   @Nullable
   public static Path saveReport(PerformancePack.Bench b) {
      try {
         Path dir = FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("benchmarks");
         Files.createDirectories(dir);
         String name = "fps-"
            + DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss").format(LocalDateTime.ofInstant(Instant.ofEpochMilli(b.when()), ZoneId.systemDefault()))
            + ".txt";
         Path f = dir.resolve(name);
         Files.writeString(f, report(b) + "\n", StandardCharsets.UTF_8);
         return f;
      } catch (IOException var4) {
         Log.warn("Could not save the FPS report: {}", var4.toString());
         return null;
      }
   }

   public static synchronized void resetForTest() {
      data = null;
      data().files.clear();
      data().before = null;
      data().after = null;
      data().history.clear();
      save();
   }

   public record Bench(
      double fps, double low, double low01, double frameMs, long when, int packMods, int renderDistance, String mc, String version, boolean sodium
   ) {
   }

   private static final class Data {
      Map<String, List<String>> files = new LinkedHashMap<>();
      PerformancePack.Result before;
      PerformancePack.Result after;
      List<PerformancePack.Bench> history = new ArrayList<>();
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
