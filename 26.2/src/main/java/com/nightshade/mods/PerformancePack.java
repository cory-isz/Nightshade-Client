package com.nightshade.mods;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.nightshade.NightshadeClient;
import com.nightshade.util.Log;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import org.jetbrains.annotations.Nullable;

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

/**
 * Performance Pack: the well-known Fabric performance mods, installed from Modrinth in one click as separate jars
 * (Nightshade neither bundles nor changes them), plus a 15-second FPS test to show the difference.
 */
public final class PerformancePack {
    /** One mod of the pack. {@code conflicts} are mod ids it can't run next to. */
    public record Part(String slug, String modId, String name, String what, List<String> conflicts) {
    }

    public static final List<Part> PARTS = List.of(
            new Part("sodium", "sodium", "Sodium", "Much faster rendering - usually the biggest FPS gain", List.of("optifabric")),
            new Part("lithium", "lithium", "Lithium", "Faster game logic: mobs, physics, redstone", List.of()),
            new Part("ferrite-core", "ferritecore", "FerriteCore", "Uses a lot less memory", List.of()),
            new Part("immediatelyfast", "immediatelyfast", "ImmediatelyFast", "Faster HUD, text and menu drawing", List.of("optifabric")),
            new Part("modernfix", "modernfix", "ModernFix", "Faster loading and fewer stutters", List.of("optifabric")),
            new Part("entityculling", "entityculling", "Entity Culling", "Skips mobs and chests hidden behind walls", List.of()));

    public enum State {
        CHECKING("Checking..."), READY("Will install"), LOADED("Installed"), RESTART("Restart to load"),
        UNAVAILABLE("Not out for this version yet"), CONFLICT("Skipped"), FAILED("Failed");

        public final String label;

        State(String label) {
            this.label = label;
        }
    }

    /** An FPS test result. */
    public record Result(double fps, double low, long when, int packMods) {
    }

    private static final class Data {
        Map<String, List<String>> files = new LinkedHashMap<>();
        Result before;
        Result after;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final long TEST_NANOS = 15_000_000_000L;
    private static Data data;
    private static Path file;

    // FPS test (render thread only)
    private static long testStart = -1L;
    private static long lastFrame = -1L;
    private static long[] samples = new long[4096];
    private static int count;
    private static long total;
    @Nullable
    private static Consumer<Result> onDone;

    private PerformancePack() {
    }

    // ------------------------------------------------------------------ saved state

    private static synchronized Data data() {
        if (data == null) {
            file = FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("performance-pack.json");
            try {
                data = Files.exists(file) ? GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Data.class) : null;
            } catch (Exception e) {
                data = null;
            }
            if (data == null) {
                data = new Data();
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
        } catch (IOException e) {
            Log.warn("Could not save the Performance Pack state: {}", e.toString());
        }
    }

    public static String gameVersion() {
        return SharedConstants.getCurrentVersion().name();
    }

    public static boolean loaded(Part part) {
        return FabricLoader.getInstance().isModLoaded(part.modId());
    }

    /** How many pack mods are running right now. */
    public static int loadedCount() {
        int n = 0;
        for (Part p : PARTS) {
            if (loaded(p)) {
                n++;
            }
        }
        return n;
    }

    /** Files Nightshade installed for this part that are still in the mods folder (installed, waiting for a restart or running). */
    public static synchronized List<String> installedFiles(Part part) {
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
        for (Part p : PARTS) {
            if (!installedFiles(p).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    @Nullable
    public static synchronized Result before() {
        return data().before;
    }

    @Nullable
    public static synchronized Result after() {
        return data().after;
    }

    /** Percentage gain of the after-test over the before-test, or null when either is missing. */
    @Nullable
    public static synchronized Integer gainPercent() {
        Data d = data();
        if (d.before == null || d.after == null || d.before.fps() <= 0) {
            return null;
        }
        return (int) Math.round((d.after.fps() / d.before.fps() - 1.0) * 100.0);
    }

    private static Path modsDir() {
        return NightshadeClient.client().mods().modsDir();
    }

    // ------------------------------------------------------------------ check / install / remove

    /** Works out what each mod's state is (talks to Modrinth for the ones that aren't installed). Call off the render thread. */
    public static Map<Part, State> check(ModrinthClient modrinth) {
        Map<Part, State> out = new LinkedHashMap<>();
        for (Part p : PARTS) {
            out.put(p, stateOf(p, modrinth));
        }
        return out;
    }

    private static State stateOf(Part p, ModrinthClient modrinth) {
        if (loaded(p)) {
            return State.LOADED;
        }
        if (!installedFiles(p).isEmpty()) {
            return State.RESTART;
        }
        if (conflict(p) != null) {
            return State.CONFLICT;
        }
        try {
            return modrinth.candidateVersions(p.slug()).isEmpty() ? State.UNAVAILABLE : State.READY;
        } catch (Exception e) {
            return State.FAILED;
        }
    }

    /** Name of an installed mod this part can't run next to, or null. */
    @Nullable
    public static String conflict(Part p) {
        for (String id : p.conflicts()) {
            if (FabricLoader.getInstance().isModLoaded(id)) {
                return FabricLoader.getInstance().getModContainer(id).map(c -> c.getMetadata().getName()).orElse(id);
            }
        }
        return null;
    }

    /** Installs one part (and anything it needs). Returns the files written. Call off the render thread. */
    public static List<String> install(Part p, ModrinthClient modrinth, Consumer<String> status) throws IOException, InterruptedException {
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

    /** Removes every jar the pack installed (now, or when the game closes if Windows keeps it locked). Returns how many. */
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

    // ------------------------------------------------------------------ FPS test

    public static boolean testing() {
        return testStart >= 0L;
    }

    /** Seconds left in the running test. */
    public static int secondsLeft() {
        return testing() ? (int) Math.max(0, (TEST_NANOS - (System.nanoTime() - testStart) + 999_999_999L) / 1_000_000_000L) : 0;
    }

    /** Starts a 15-second FPS test; frames are counted while you're in a world. */
    public static void startTest(@Nullable Consumer<Result> done) {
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

    /** Called once per frame drawn in a world (from the HUD hook). */
    public static void onFrame() {
        if (testStart < 0L) {
            return;
        }
        long now = System.nanoTime();
        if (lastFrame >= 0L) {
            long d = now - lastFrame;
            if (d < 1_000_000_000L) { // ignore pauses (menus, alt-tab)
                if (count == samples.length) {
                    samples = Arrays.copyOf(samples, samples.length * 2);
                }
                samples[count++] = d;
                total += d;
            }
        }
        lastFrame = now;
        if (now - testStart >= TEST_NANOS) {
            finishTest();
        }
    }

    private static void finishTest() {
        Consumer<Result> done = onDone;
        testStart = -1L;
        onDone = null;
        if (count < 10) {
            if (done != null) {
                done.accept(null);
            }
            return;
        }
        long[] sorted = Arrays.copyOf(samples, count);
        Arrays.sort(sorted);
        int lowN = Math.max(1, count / 100);
        long lowTotal = 0L;
        for (int i = count - lowN; i < count; i++) {
            lowTotal += sorted[i];
        }
        Result r = new Result(1e9 / (total / (double) count), 1e9 / (lowTotal / (double) lowN), System.currentTimeMillis(), loadedCount());
        record(r);
        if (done != null) {
            done.accept(r);
        }
    }

    /** Saves a result as the "before" test (no pack mods running) or the "after" test. */
    public static synchronized void record(Result r) {
        if (r.packMods() == 0) {
            data().before = r;
            data().after = null;
        } else {
            data().after = r;
        }
        save();
    }

    /** Test hook: forget everything saved. */
    public static synchronized void resetForTest() {
        data = null;
        data().files.clear();
        data().before = null;
        data().after = null;
        save();
    }
}
