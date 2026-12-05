package com.nightshade.mods;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nightshade.NightshadeClient;
import com.nightshade.net.Http;
import com.nightshade.util.Log;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.ConnectException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.net.http.HttpClient.Redirect;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.net.ssl.SSLHandshakeException;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import net.minecraft.SharedConstants;
import org.jetbrains.annotations.Nullable;

public final class ModrinthClient {
   private static final String API = "https://api.modrinth.com/v2";
   private final HttpClient http = Http.client(Duration.ofSeconds(15L)).followRedirects(Redirect.NORMAL).build();
   private final String gameVersion = SharedConstants.getCurrentVersion().name();
   public static final String[] SORTS = new String[]{"Popular", "Relevance", "Most followed", "Newest", "Recently updated"};
   private static final String[] SORT_INDEX = new String[]{"downloads", "relevance", "follows", "newest", "updated"};

   private String userAgent() {
      return "Nightshade-Client/" + NightshadeClient.VERSION + " (Minecraft " + this.gameVersion + ")";
   }

   private static String enc(String value) {
      return URLEncoder.encode(value, StandardCharsets.UTF_8);
   }

   private HttpResponse<String> sendWithRetry(HttpRequest request) throws IOException, InterruptedException {
      IOException last = null;

      for (int attempt = 0; attempt < 3; attempt++) {
         if (attempt > 0) {
            Thread.sleep(attempt * 1500L);
         }

         try {
            HttpResponse<String> response = this.http.send(request, BodyHandlers.ofString());
            int code = response.statusCode();
            if (code != 429 && code < 500 || attempt >= 2) {
               return response;
            }

            last = new IOException("Modrinth returned HTTP " + code);
         } catch (ConnectException | HttpTimeoutException var6) {
            last = var6;
         } catch (IOException var7) {
            if (var7 instanceof SSLHandshakeException) {
               throw var7;
            }

            last = var7;
         }
      }

      throw last;
   }

   private JsonElement get(String path) throws IOException, InterruptedException {
      HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.modrinth.com/v2" + path))
         .timeout(Duration.ofSeconds(25L))
         .header("User-Agent", this.userAgent())
         .GET()
         .build();
      HttpResponse<String> response = this.sendWithRetry(request);
      if (response.statusCode() == 404) {
         return null;
      } else if (response.statusCode() != 200) {
         throw new IOException("Modrinth returned HTTP " + response.statusCode());
      } else {
         return JsonParser.parseString(response.body());
      }
   }

   private JsonElement post(String path, JsonObject body) throws IOException, InterruptedException {
      HttpRequest request = HttpRequest.newBuilder(URI.create("https://api.modrinth.com/v2" + path))
         .timeout(Duration.ofSeconds(25L))
         .header("User-Agent", this.userAgent())
         .header("Content-Type", "application/json")
         .POST(BodyPublishers.ofString(body.toString()))
         .build();
      HttpResponse<String> response = this.sendWithRetry(request);
      if (response.statusCode() != 200) {
         throw new IOException("Modrinth returned HTTP " + response.statusCode());
      } else {
         return JsonParser.parseString(response.body());
      }
   }

   public List<ModrinthClient.SearchHit> search(String query, int offset) throws IOException, InterruptedException {
      return this.search(query, offset, "[[\"versions:" + this.gameVersion + "\"],[\"categories:fabric\"],[\"project_type:mod\"]]");
   }

   public List<ModrinthClient.SearchHit> searchResourcePacks(String query, int offset) throws IOException, InterruptedException {
      return this.search(query, offset, "[[\"versions:" + this.gameVersion + "\"],[\"project_type:resourcepack\"]]");
   }

   public List<ModrinthClient.SearchHit> search(String query, int offset, @Nullable String category, int sort) throws IOException, InterruptedException {
      String facets = "[[\"versions:"
         + this.gameVersion
         + "\"],[\"categories:fabric\"],[\"project_type:mod\"]"
         + (category == null ? "" : ",[\"categories:" + category + "\"]")
         + "]";
      return this.search(query, offset, facets, SORT_INDEX[Math.floorMod(sort, SORT_INDEX.length)]);
   }

   private List<ModrinthClient.SearchHit> search(String query, int offset, String facets) throws IOException, InterruptedException {
      return this.search(query, offset, facets, query.isBlank() ? "downloads" : "relevance");
   }

   public List<ModrinthClient.SearchHit> projects(List<String> idsOrSlugs) throws IOException, InterruptedException {
      JsonArray ids = new JsonArray();
      idsOrSlugs.forEach(ids::add);
      JsonElement root = this.get("/projects?ids=" + enc(ids.toString()));
      List<ModrinthClient.SearchHit> out = new ArrayList<>();
      if (root != null && root.isJsonArray()) {
         Map<String, ModrinthClient.SearchHit> bySlug = new HashMap<>();

         for (JsonElement element : root.getAsJsonArray()) {
            JsonObject o = element.getAsJsonObject();
            if (contains(o, "game_versions", this.gameVersion) && contains(o, "loaders", "fabric")) {
               ModrinthClient.SearchHit hit = new ModrinthClient.SearchHit(
                  str(o, "id"),
                  str(o, "slug"),
                  str(o, "title"),
                  str(o, "description"),
                  "",
                  o.has("downloads") ? o.get("downloads").getAsLong() : 0L,
                  o.has("icon_url") && !o.get("icon_url").isJsonNull() ? o.get("icon_url").getAsString() : null
               );
               bySlug.put(hit.slug(), hit);
               bySlug.put(hit.projectId(), hit);
            }
         }

         for (String key : idsOrSlugs) {
            ModrinthClient.SearchHit hit = bySlug.get(key);
            if (hit != null && !out.contains(hit)) {
               out.add(hit);
            }
         }

         return out;
      } else {
         return out;
      }
   }

   private static boolean contains(JsonObject o, String key, String value) {
      if (o.has(key) && o.get(key).isJsonArray()) {
         for (JsonElement e : o.getAsJsonArray(key)) {
            if (value.equals(e.getAsString())) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public ModrinthClient.ProjectDetails details(String projectId) throws IOException, InterruptedException {
      JsonElement root = this.get("/project/" + enc(projectId));
      if (root != null && root.isJsonObject()) {
         JsonObject o = root.getAsJsonObject();
         List<String> categories = new ArrayList<>();
         if (o.has("categories") && o.get("categories").isJsonArray()) {
            for (JsonElement e : o.getAsJsonArray("categories")) {
               categories.add(e.getAsString());
            }
         }

         String license = o.has("license") && o.get("license").isJsonObject() ? str(o.getAsJsonObject("license"), "id") : "";
         String updated = str(o, "updated");
         List<String> dependencyNames = new ArrayList<>();
         ModrinthClient.Version version = this.latestVersion(projectId);
         if (version != null && !version.requiredProjects().isEmpty()) {
            FabricLoader loader = FabricLoader.getInstance();

            for (ModrinthClient.SearchHit dep : this.projectsAnyVersion(version.requiredProjects())) {
               if (!loader.isModLoaded(dep.slug()) && !loader.isModLoaded(dep.slug().replace('-', '_'))) {
                  dependencyNames.add(dep.title());
               }
            }
         }

         return new ModrinthClient.ProjectDetails(
            str(o, "body"),
            categories,
            o.has("followers") ? o.get("followers").getAsLong() : 0L,
            license,
            updated.length() >= 10 ? updated.substring(0, 10) : updated,
            str(o, "client_side"),
            str(o, "server_side"),
            dependencyNames
         );
      } else {
         throw new IOException("Project not found");
      }
   }

   private List<ModrinthClient.SearchHit> projectsAnyVersion(List<String> ids) throws IOException, InterruptedException {
      JsonArray array = new JsonArray();
      ids.forEach(array::add);
      JsonElement root = this.get("/projects?ids=" + enc(array.toString()));
      List<ModrinthClient.SearchHit> out = new ArrayList<>();
      if (root != null && root.isJsonArray()) {
         for (JsonElement element : root.getAsJsonArray()) {
            JsonObject o = element.getAsJsonObject();
            out.add(new ModrinthClient.SearchHit(str(o, "id"), str(o, "slug"), str(o, "title"), "", "", 0L, null));
         }
      }

      return out;
   }

   private List<ModrinthClient.SearchHit> search(String query, int offset, String facets, String index) throws IOException, InterruptedException {
      JsonElement root = this.get("/search?limit=25&offset=" + offset + "&index=" + index + "&query=" + enc(query) + "&facets=" + enc(facets));
      List<ModrinthClient.SearchHit> hits = new ArrayList<>();
      if (root == null) {
         return hits;
      } else {
         for (JsonElement element : root.getAsJsonObject().getAsJsonArray("hits")) {
            JsonObject o = element.getAsJsonObject();
            hits.add(
               new ModrinthClient.SearchHit(
                  str(o, "project_id"),
                  str(o, "slug"),
                  str(o, "title"),
                  str(o, "description"),
                  str(o, "author"),
                  o.has("downloads") ? o.get("downloads").getAsLong() : 0L,
                  o.has("icon_url") && !o.get("icon_url").isJsonNull() ? o.get("icon_url").getAsString() : null
               )
            );
         }

         return hits;
      }
   }

   public List<ModrinthClient.Version> candidateVersions(String projectId) throws IOException, InterruptedException {
      JsonElement root = this.get(
         "/project/" + enc(projectId) + "/version?loaders=" + enc("[\"fabric\"]") + "&game_versions=" + enc("[\"" + this.gameVersion + "\"]")
      );
      List<ModrinthClient.Version> releases = new ArrayList<>();
      List<ModrinthClient.Version> others = new ArrayList<>();
      if (root != null && root.isJsonArray()) {
         for (JsonElement element : root.getAsJsonArray()) {
            ModrinthClient.Version version = parseVersion(element.getAsJsonObject());
            if (version != null) {
               (version.versionType().equals("release") ? releases : others).add(version);
            }
         }
      }

      releases.addAll(others);
      return releases;
   }

   static void checkJarRunsHere(Path jar, String fileName) throws IOException {
      try (ZipFile zip = new ZipFile(jar.toFile())) {
         ZipEntry entry = zip.getEntry("fabric.mod.json");
         if (entry != null) {
            JsonObject meta;
            try (InputStream in = zip.getInputStream(entry)) {
               meta = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            }

            if (meta.has("depends") && meta.get("depends").isJsonObject() && meta.getAsJsonObject("depends").has("minecraft")) {
               JsonElement req = meta.getAsJsonObject("depends").get("minecraft");
               List<String> ranges = new ArrayList<>();
               if (req.isJsonArray()) {
                  req.getAsJsonArray().forEach(ex -> ranges.add(ex.getAsString()));
               } else {
                  ranges.add(req.getAsString());
               }

               net.fabricmc.loader.api.Version game = FabricLoader.getInstance()
                  .getModContainer("minecraft")
                  .map(c -> c.getMetadata().getVersion())
                  .orElse(null);
               if (game != null) {
                  for (String range : ranges) {
                     try {
                        if (VersionPredicate.parse(range).test(game)) {
                           return;
                        }
                     } catch (Exception var14) {
                        return;
                     }
                  }

                  throw new ModrinthClient.IncompatibleJarException(
                     fileName + " needs Minecraft " + String.join(" or ", ranges) + " (you have " + game.getFriendlyString() + ")"
                  );
               }
            }
         }
      } catch (ModrinthClient.IncompatibleJarException var16) {
         throw var16;
      } catch (Exception var17) {
      }
   }

   @Nullable
   public ModrinthClient.Version latestVersion(String projectId) throws IOException, InterruptedException {
      JsonElement root = this.get(
         "/project/" + enc(projectId) + "/version?loaders=" + enc("[\"fabric\"]") + "&game_versions=" + enc("[\"" + this.gameVersion + "\"]")
      );
      if (root != null && root.isJsonArray() && !root.getAsJsonArray().isEmpty()) {
         ModrinthClient.Version fallback = null;

         for (JsonElement element : root.getAsJsonArray()) {
            ModrinthClient.Version version = parseVersion(element.getAsJsonObject());
            if (version != null) {
               if (version.versionType().equals("release")) {
                  return version;
               }

               if (fallback == null) {
                  fallback = version;
               }
            }
         }

         return fallback;
      } else {
         return null;
      }
   }

   @Nullable
   public ModrinthClient.Version latestResourcePackVersion(String projectId) throws IOException, InterruptedException {
      JsonElement root = this.get("/project/" + enc(projectId) + "/version?game_versions=" + enc("[\"" + this.gameVersion + "\"]"));
      if (root != null && root.isJsonArray()) {
         ModrinthClient.Version fallback = null;

         for (JsonElement element : root.getAsJsonArray()) {
            ModrinthClient.Version version = parseVersion(element.getAsJsonObject());
            if (version != null && version.file().filename().toLowerCase(Locale.ROOT).endsWith(".zip")) {
               if (version.versionType().equals("release")) {
                  return version;
               }

               if (fallback == null) {
                  fallback = version;
               }
            }
         }

         return fallback;
      } else {
         return null;
      }
   }

   @Nullable
   public String installResourcePack(String projectId, Path packsDir, Consumer<String> status) throws IOException, InterruptedException {
      status.accept("Finding a version...");
      ModrinthClient.Version version = this.latestResourcePackVersion(projectId);
      if (version == null) {
         throw new IOException("No version for Minecraft " + this.gameVersion);
      } else {
         String name = safeFileName(version.file().filename());
         Path existing = packsDir.resolve(name);
         if (Files.exists(existing) && hash(existing, "SHA-512").equalsIgnoreCase(version.file().sha512())) {
            return null;
         } else {
            status.accept("Downloading " + name + "...");
            this.download(version.file(), packsDir, ".zip");
            return name;
         }
      }
   }

   @Nullable
   private static ModrinthClient.Version parseVersion(JsonObject o) {
      JsonArray files = o.getAsJsonArray("files");
      JsonObject chosen = null;

      for (JsonElement f : files) {
         JsonObject file = f.getAsJsonObject();
         if (chosen == null || file.has("primary") && file.get("primary").getAsBoolean()) {
            chosen = file;
         }
      }

      if (chosen == null) {
         return null;
      } else {
         JsonObject hashes = chosen.getAsJsonObject("hashes");
         ModrinthClient.RemoteFile file = new ModrinthClient.RemoteFile(str(chosen, "url"), str(chosen, "filename"), str(hashes, "sha512"), str(hashes, "sha1"));
         List<String> required = new ArrayList<>();
         if (o.has("dependencies")) {
            for (JsonElement d : o.getAsJsonArray("dependencies")) {
               JsonObject dep = d.getAsJsonObject();
               if ("required".equals(str(dep, "dependency_type")) && dep.has("project_id") && !dep.get("project_id").isJsonNull()) {
                  required.add(dep.get("project_id").getAsString());
               }
            }
         }

         return new ModrinthClient.Version(str(o, "id"), str(o, "project_id"), str(o, "version_number"), str(o, "version_type"), file, required);
      }
   }

   private static String str(JsonObject o, String key) {
      return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : "";
   }

   public static Map<String, Path> hashModsFolder(Path modsDir) {
      Map<String, Path> result = new HashMap<>();
      if (!Files.isDirectory(modsDir)) {
         return result;
      } else {
         try (DirectoryStream<Path> stream = Files.newDirectoryStream(modsDir)) {
            for (Path path : stream) {
               String name = path.getFileName().toString();
               if (name.endsWith(".jar") || name.endsWith(".jar.disabled")) {
                  result.put(hash(path, "SHA-1"), path);
               }
            }
         } catch (IOException var8) {
            Log.warn("Could not hash mods folder: {}", var8.toString());
         }

         return result;
      }
   }

   public List<ModrinthClient.InstalledMatch> identify(Map<String, Path> hashes) throws IOException, InterruptedException {
      List<ModrinthClient.InstalledMatch> matches = new ArrayList<>();
      if (hashes.isEmpty()) {
         return matches;
      } else {
         JsonObject body = new JsonObject();
         JsonArray array = new JsonArray();
         hashes.keySet().forEach(array::add);
         body.add("hashes", array);
         body.addProperty("algorithm", "sha1");
         JsonObject root = this.post("/version_files", body).getAsJsonObject();

         for (Entry<String, JsonElement> entry : root.entrySet()) {
            ModrinthClient.Version version = parseVersion(entry.getValue().getAsJsonObject());
            if (version != null) {
               matches.add(new ModrinthClient.InstalledMatch(hashes.get(entry.getKey()), entry.getKey(), version));
            }
         }

         return matches;
      }
   }

   public Map<String, ModrinthClient.Version> findUpdates(Map<String, Path> hashes) throws IOException, InterruptedException {
      Map<String, ModrinthClient.Version> updates = new HashMap<>();
      if (hashes.isEmpty()) {
         return updates;
      } else {
         JsonObject body = new JsonObject();
         JsonArray array = new JsonArray();
         hashes.keySet().forEach(array::add);
         body.add("hashes", array);
         body.addProperty("algorithm", "sha1");
         JsonArray loaders = new JsonArray();
         loaders.add("fabric");
         body.add("loaders", loaders);
         JsonArray versions = new JsonArray();
         versions.add(this.gameVersion);
         body.add("game_versions", versions);
         JsonObject root = this.post("/version_files/update", body).getAsJsonObject();

         for (Entry<String, JsonElement> entry : root.entrySet()) {
            ModrinthClient.Version latest = parseVersion(entry.getValue().getAsJsonObject());
            if (latest != null && !latest.file().sha1().equalsIgnoreCase(entry.getKey())) {
               updates.put(entry.getKey(), latest);
            }
         }

         return updates;
      }
   }

   public List<String> install(String projectId, Path modsDir, Consumer<String> status) throws IOException, InterruptedException {
      Map<String, Path> hashes = hashModsFolder(modsDir);
      Set<String> installedProjects = new HashSet<>();

      for (ModrinthClient.InstalledMatch match : this.identify(hashes)) {
         installedProjects.add(match.current().projectId());
      }

      List<String> written = new ArrayList<>();
      this.installRecursive(projectId, modsDir, installedProjects, written, status, 0);
      return written;
   }

   private void installRecursive(String projectId, Path modsDir, Set<String> installed, List<String> written, Consumer<String> status, int depth) throws IOException, InterruptedException {
      if (!installed.contains(projectId) && depth <= 6) {
         if (depth > 0 && this.isLoadedUnderSlug(projectId)) {
            installed.add(projectId);
         } else {
            List<ModrinthClient.Version> candidates = this.candidateVersions(projectId);
            if (candidates.isEmpty()) {
               if (depth == 0) {
                  throw new IOException("No version for Fabric " + this.gameVersion);
               } else {
                  Log.warn("Required dependency {} has no Fabric {} version", projectId, this.gameVersion);
               }
            } else {
               ModrinthClient.IncompatibleJarException lastIncompatible = null;

               for (ModrinthClient.Version version : candidates.subList(0, Math.min(8, candidates.size()))) {
                  installed.add(projectId);
                  installed.add(version.projectId());

                  for (String dependency : version.requiredProjects()) {
                     this.installRecursive(dependency, modsDir, installed, written, status, depth + 1);
                  }

                  status.accept("Downloading " + version.file().filename());

                  try {
                     this.download(version.file(), modsDir);
                     written.add(version.file().filename());
                     return;
                  } catch (ModrinthClient.IncompatibleJarException var13) {
                     lastIncompatible = var13;
                     Log.info("Skipped {}: {}", version.file().filename(), var13.getMessage());
                  }
               }

               if (depth == 0 && lastIncompatible != null) {
                  throw new IOException("No build of this mod runs on Minecraft " + this.gameVersion + " yet (" + lastIncompatible.getMessage() + ")");
               }
            }
         }
      }
   }

   private boolean isLoadedUnderSlug(String projectId) throws IOException, InterruptedException {
      JsonElement project = this.get("/project/" + enc(projectId));
      if (project == null) {
         return false;
      } else {
         String slug = str(project.getAsJsonObject(), "slug");
         FabricLoader loader = FabricLoader.getInstance();
         return !slug.isEmpty() && (loader.isModLoaded(slug) || loader.isModLoaded(slug.replace('-', '_')));
      }
   }

   public Path download(ModrinthClient.RemoteFile file, Path modsDir) throws IOException, InterruptedException {
      return this.download(file, modsDir, ".jar");
   }

   public Path download(ModrinthClient.RemoteFile file, Path modsDir, String extension) throws IOException, InterruptedException {
      String name = safeFileName(file.filename());
      if (!name.toLowerCase(Locale.ROOT).endsWith(extension)) {
         throw new IOException("Refusing to download " + name + " (expected a " + extension + " file)");
      } else {
         Files.createDirectories(modsDir);
         Path target = modsDir.resolve(name);
         if (Files.exists(target) && hash(target, "SHA-512").equalsIgnoreCase(file.sha512())) {
            return target;
         } else {
            HttpRequest request = HttpRequest.newBuilder(URI.create(file.url()))
               .timeout(Duration.ofMinutes(2L))
               .header("User-Agent", this.userAgent())
               .GET()
               .build();
            HttpResponse<InputStream> response = this.http.send(request, BodyHandlers.ofInputStream());
            if (response.statusCode() != 200) {
               throw new IOException("Download failed (HTTP " + response.statusCode() + ")");
            } else {
               Path temp = modsDir.resolve(name + ".part");

               try (InputStream in = response.body()) {
                  Files.copy(in, temp, StandardCopyOption.REPLACE_EXISTING);
               }

               String actual = hash(temp, "SHA-512");
               if (!actual.equalsIgnoreCase(file.sha512())) {
                  Files.deleteIfExists(temp);
                  throw new IOException("Checksum mismatch for " + name + " - download discarded");
               } else {
                  if (extension.equals(".jar")) {
                     try {
                        checkJarRunsHere(temp, name);
                     } catch (ModrinthClient.IncompatibleJarException var13) {
                        Files.deleteIfExists(temp);
                        throw var13;
                     }
                  }

                  Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                  return target;
               }
            }
         }
      }
   }

   public static String safeFileName(String raw) {
      String noCodes = raw.replaceAll("§.", "");
      StringBuilder out = new StringBuilder(noCodes.length());

      for (char c : noCodes.toCharArray()) {
         boolean ok = c >= ' ' && c < 127 && c != '/' && c != '\\' && c != ':' && c != '*' && c != '?' && c != '"' && c != '<' && c != '>' && c != '|';
         out.append(ok ? c : '_');
      }

      String name = out.toString().trim();
      return !name.isEmpty() && !name.startsWith(".") ? name : "download" + name;
   }

   public static String hash(Path file, String algorithm) {
      try {
         String var6;
         try (InputStream in = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance(algorithm);
            byte[] buffer = new byte[65536];

            int read;
            while ((read = in.read(buffer)) > 0) {
               digest.update(buffer, 0, read);
            }

            var6 = HexFormat.of().formatHex(digest.digest());
         }

         return var6;
      } catch (NoSuchAlgorithmException | IOException var9) {
         return "";
      }
   }

   public static final class IncompatibleJarException extends IOException {
      public IncompatibleJarException(String message) {
         super(message);
      }
   }

   public record InstalledMatch(Path jar, String sha1, ModrinthClient.Version current) {
   }

   public record ProjectDetails(
      String body, List<String> categories, long followers, String license, String updated, String clientSide, String serverSide, List<String> dependencyNames
   ) {
   }

   public record RemoteFile(String url, String filename, String sha512, String sha1) {
   }

   public record SearchHit(String projectId, String slug, String title, String description, String author, long downloads, @Nullable String iconUrl) {
   }

   public record Version(String id, String projectId, String versionNumber, String versionType, ModrinthClient.RemoteFile file, List<String> requiredProjects) {
   }
}
