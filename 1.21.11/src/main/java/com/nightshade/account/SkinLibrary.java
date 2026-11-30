package com.nightshade.account;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Saved skins you can switch between with one click. Each skin is a PNG in config/nightshade/skins plus an entry in
 * skins.json (name, model, where it came from). Nothing here talks to the network.
 */
public final class SkinLibrary {
    public static final int MAX = 60;

    /** One saved skin. {@code source} is "file", "player:Name" or "current". */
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

    private static final class Data {
        List<Entry> skins = new ArrayList<>();
        String worn;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static SkinLibrary instance;

    private final Path dir;
    private Data data = new Data();

    private SkinLibrary(Path dir) {
        this.dir = dir;
        load();
    }

    public static synchronized SkinLibrary get() {
        if (instance == null) {
            instance = new SkinLibrary(FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("skins"));
        }
        return instance;
    }

    private Path index() {
        return dir.resolve("skins.json");
    }

    private Path file(Entry entry) {
        return dir.resolve(entry.id + ".png");
    }

    private void load() {
        try {
            if (Files.exists(index())) {
                Data loaded = GSON.fromJson(Files.readString(index(), StandardCharsets.UTF_8), new TypeToken<Data>() { }.getType());
                if (loaded != null && loaded.skins != null) {
                    loaded.skins.removeIf(e -> e == null || e.id == null || !e.id.matches("[a-z0-9]{1,32}") || !Files.exists(dir.resolve(e.id + ".png")));
                    data = loaded;
                }
            }
        } catch (Exception e) {
            data = new Data();
        }
    }

    private void save() {
        try {
            Files.createDirectories(dir);
            Path tmp = dir.resolve("skins.json.tmp");
            Files.writeString(tmp, GSON.toJson(data), StandardCharsets.UTF_8);
            Files.move(tmp, index(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ignored) {
            // the library is a convenience: losing a save is not worth crashing over
        }
    }

    public synchronized List<Entry> entries() {
        return List.copyOf(data.skins);
    }

    @Nullable
    public synchronized Entry byId(@Nullable String id) {
        for (Entry e : data.skins) {
            if (e.id.equals(id)) {
                return e;
            }
        }
        return null;
    }

    /** Id of the skin last worn with Nightshade (it gets a "Wearing" tag), or null. */
    @Nullable
    public synchronized String worn() {
        return data.worn;
    }

    public synchronized void markWorn(@Nullable Entry entry) {
        data.worn = entry == null ? null : entry.id;
        save();
    }

    /**
     * Saves a skin. If the same picture is already saved, that entry is returned (renamed/remodelled) instead of a copy.
     * Throws with a readable message when the PNG is not a skin or the library is full.
     */
    public synchronized Entry add(String name, byte[] png, boolean slim, String source) throws IOException {
        String problem = validate(png);
        if (problem != null) {
            throw new IOException(problem);
        }
        for (Entry e : data.skins) {
            try {
                if (java.util.Arrays.equals(Files.readAllBytes(file(e)), png)) {
                    e.slim = slim;
                    save();
                    return e;
                }
            } catch (IOException ignored) {
                // unreadable file: treat as different
            }
        }
        if (data.skins.size() >= MAX) {
            throw new IOException("Your skin library is full (" + MAX + ") - delete one first");
        }
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 16).toLowerCase(Locale.ROOT);
        Entry entry = new Entry(id, cleanName(name), slim, System.currentTimeMillis(), source);
        Files.createDirectories(dir);
        Files.write(file(entry), png);
        data.skins.add(0, entry);
        save();
        return entry;
    }

    public synchronized byte[] png(Entry entry) throws IOException {
        return Files.readAllBytes(file(entry));
    }

    public synchronized void remove(Entry entry) {
        data.skins.removeIf(e -> e.id.equals(entry.id));
        if (entry.id.equals(data.worn)) {
            data.worn = null;
        }
        try {
            Files.deleteIfExists(file(entry));
        } catch (IOException ignored) {
            // left behind; load() skips files without an entry anyway
        }
        save();
    }

    public synchronized void setSlim(Entry entry, boolean slim) {
        Entry e = byId(entry.id);
        if (e != null) {
            e.slim = slim;
            save();
        }
    }

    public synchronized void rename(Entry entry, String name) {
        Entry e = byId(entry.id);
        if (e != null) {
            e.name = cleanName(name);
            save();
        }
    }

    static String cleanName(String name) {
        String n = name == null ? "" : name.replaceAll("(?i)\\.png$", "").replaceAll("[\\p{Cntrl}]", "").trim();
        if (n.isEmpty()) {
            n = "Skin";
        }
        return n.length() > 24 ? n.substring(0, 24) : n;
    }

    /** Reads the size from the PNG header. Returns an error message, or null for a valid 64x64 / 64x32 skin. */
    @Nullable
    public static String validate(byte[] png) {
        if (png == null || png.length < 24 || (png[0] & 0xFF) != 0x89 || png[1] != 'P' || png[2] != 'N' || png[3] != 'G'
                || png[12] != 'I' || png[13] != 'H' || png[14] != 'D' || png[15] != 'R') {
            return "Not a valid PNG image";
        }
        if (png.length > 256 * 1024) {
            return "That file is too big for a skin";
        }
        int w = ((png[16] & 0xFF) << 24) | ((png[17] & 0xFF) << 16) | ((png[18] & 0xFF) << 8) | (png[19] & 0xFF);
        int h = ((png[20] & 0xFF) << 24) | ((png[21] & 0xFF) << 16) | ((png[22] & 0xFF) << 8) | (png[23] & 0xFF);
        if (w != 64 || (h != 64 && h != 32)) {
            return "A skin must be 64x64 (or old-style 64x32) pixels - this one is " + w + "x" + h;
        }
        return null;
    }

    /** Whether the PNG is an old-style 64x32 skin. Assumes {@link #validate} passed. */
    public static boolean legacy(byte[] png) {
        return png.length >= 24 && (png[23] & 0xFF) == 32 && png[20] == 0 && png[21] == 0 && png[22] == 0;
    }

    /** Test hook: start from an empty library in the given folder. */
    public static synchronized void resetForTest(Path dir) {
        instance = new SkinLibrary(dir);
    }
}
