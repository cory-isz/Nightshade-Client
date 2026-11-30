package com.nightshade.account;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nightshade.net.Http;
import org.jetbrains.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;

/**
 * Talks to Minecraft's official services: uploads or resets the skin of a Microsoft account, reads the skin you wear
 * now, and looks up another player's skin by name (for "Copy a player"). The same calls the Minecraft Launcher makes.
 */
public final class SkinService {
    /** A downloaded skin: the PNG and whether it uses the slim (thin-arm) model. */
    public record Fetched(String name, byte[] png, boolean slim) {
    }

    // Overridable so the self-test can point them at a local stand-in server.
    private static String services() {
        return System.getProperty("nightshade.skins.services", "https://api.minecraftservices.com");
    }

    private static String mojang() {
        return System.getProperty("nightshade.skins.mojang", "https://api.mojang.com");
    }

    private static String sessions() {
        return System.getProperty("nightshade.skins.sessions", "https://sessionserver.mojang.com");
    }

    private final HttpClient http = Http.client(Duration.ofSeconds(15)).followRedirects(HttpClient.Redirect.NORMAL).build();

    /** Uploads PNG bytes as the account's skin. {@code slim} selects the thin-arm (Alex) model. */
    public void upload(String accessToken, byte[] png, boolean slim) throws IOException, InterruptedException {
        String boundary = "----Nightshade" + UUID.randomUUID().toString().replace("-", "");
        ByteArrayOutputStream body = new ByteArrayOutputStream();
        String head = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\n" + (slim ? "slim" : "classic") + "\r\n"
                + "--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\nContent-Type: image/png\r\n\r\n";
        body.write(head.getBytes(StandardCharsets.UTF_8));
        body.write(png);
        body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));
        HttpRequest request = HttpRequest.newBuilder(URI.create(services() + "/minecraft/profile/skins")).timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + accessToken)
                .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())).build();
        check(http.send(request, HttpResponse.BodyHandlers.ofString()));
    }

    /** Resets the account to the default skin. */
    public void reset(String accessToken) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(services() + "/minecraft/profile/skins/active")).timeout(Duration.ofSeconds(30))
                .header("Authorization", "Bearer " + accessToken).DELETE().build();
        check(http.send(request, HttpResponse.BodyHandlers.ofString()));
    }

    /** The skin the signed-in account wears right now, or null when it uses a default skin. */
    @Nullable
    public Fetched current(String accessToken, String accountName) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(services() + "/minecraft/profile")).timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + accessToken).GET().build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        check(response);
        JsonObject profile = JsonParser.parseString(response.body()).getAsJsonObject();
        JsonArray skins = profile.has("skins") ? profile.getAsJsonArray("skins") : new JsonArray();
        for (JsonElement el : skins) {
            JsonObject skin = el.getAsJsonObject();
            if ("ACTIVE".equalsIgnoreCase(str(skin, "state")) && str(skin, "url") != null) {
                boolean slim = "SLIM".equalsIgnoreCase(str(skin, "variant"));
                return new Fetched(accountName, download(str(skin, "url")), slim);
            }
        }
        return null;
    }

    /** Looks up a player by name and downloads their skin. */
    public Fetched player(String name) throws IOException, InterruptedException {
        String clean = name == null ? "" : name.trim();
        if (!clean.matches("[A-Za-z0-9_]{1,16}")) {
            throw new IOException("That isn't a valid Minecraft name");
        }
        HttpResponse<String> lookup = http.send(HttpRequest.newBuilder(URI.create(mojang() + "/users/profiles/minecraft/" + clean))
                .timeout(Duration.ofSeconds(15)).GET().build(), HttpResponse.BodyHandlers.ofString());
        if (lookup.statusCode() == 204 || lookup.statusCode() == 404) {
            throw new IOException("No Minecraft player is called " + clean);
        }
        check(lookup);
        JsonObject who = JsonParser.parseString(lookup.body()).getAsJsonObject();
        String id = str(who, "id");
        String realName = str(who, "name") != null ? str(who, "name") : clean;
        if (id == null || !id.matches("[0-9a-fA-F-]{32,36}")) {
            throw new IOException("No Minecraft player is called " + clean);
        }
        HttpResponse<String> prof = http.send(HttpRequest.newBuilder(URI.create(sessions() + "/session/minecraft/profile/" + id.replace("-", "")))
                .timeout(Duration.ofSeconds(15)).GET().build(), HttpResponse.BodyHandlers.ofString());
        check(prof);
        JsonObject profile = JsonParser.parseString(prof.body()).getAsJsonObject();
        if (profile.has("properties")) {
            for (JsonElement el : profile.getAsJsonArray("properties")) {
                JsonObject p = el.getAsJsonObject();
                if (!"textures".equals(str(p, "name")) || str(p, "value") == null) {
                    continue;
                }
                JsonObject tex = JsonParser.parseString(new String(Base64.getDecoder().decode(str(p, "value")), StandardCharsets.UTF_8)).getAsJsonObject();
                JsonObject textures = tex.has("textures") ? tex.getAsJsonObject("textures") : new JsonObject();
                if (textures.has("SKIN")) {
                    JsonObject skin = textures.getAsJsonObject("SKIN");
                    boolean slim = skin.has("metadata") && "slim".equalsIgnoreCase(str(skin.getAsJsonObject("metadata"), "model"));
                    return new Fetched(realName, download(str(skin, "url")), slim);
                }
            }
        }
        throw new IOException(realName + " uses a default skin - nothing to copy");
    }

    private byte[] download(@Nullable String url) throws IOException, InterruptedException {
        if (url == null) {
            throw new IOException("Skin picture is missing");
        }
        if (url.startsWith("http://textures.minecraft.net/")) {
            url = "https://" + url.substring("http://".length());
        }
        HttpResponse<byte[]> response = http.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20)).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) {
            throw new IOException("Couldn't download the skin (HTTP " + response.statusCode() + ")");
        }
        String problem = SkinLibrary.validate(response.body());
        if (problem != null) {
            throw new IOException(problem);
        }
        return response.body();
    }

    @Nullable
    private static String str(JsonObject o, String key) {
        return o != null && o.has(key) && o.get(key).isJsonPrimitive() ? o.get(key).getAsString() : null;
    }

    private static void check(HttpResponse<String> response) throws IOException {
        int code = response.statusCode();
        if (code == 401) {
            throw new IOException("Session expired - switch to the account again and retry");
        }
        if (code == 429) {
            throw new RateLimited();
        }
        if (code == 400 && response.body() != null && response.body().toLowerCase(java.util.Locale.ROOT).contains("image")) {
            throw new IOException("Minecraft didn't accept that picture as a skin");
        }
        if (code < 200 || code >= 300) {
            throw new IOException("Minecraft services returned HTTP " + code);
        }
    }

    /** Minecraft only allows a few skin changes per minute. */
    public static final class RateLimited extends IOException {
        public RateLimited() {
            super("Too many skin changes - wait a minute and retry");
        }
    }
}
