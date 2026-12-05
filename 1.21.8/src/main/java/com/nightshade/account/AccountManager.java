package com.nightshade.account;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftSessionService;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.minecraft.UserApiService.UserProperties;
import com.mojang.authlib.yggdrasil.ProfileResult;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import com.nightshade.mixin.accessor.MinecraftClientSessionAccessor;
import com.nightshade.net.Http;
import com.nightshade.util.Log;
import com.nightshade.util.NotificationManager;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.User.Type;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.resources.PlayerSkin;
import org.jetbrains.annotations.Nullable;

public final class AccountManager {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
   private final Minecraft mc = Minecraft.getInstance();
   private final Path file;
   private final NotificationManager notifications;
   private final MicrosoftAuth auth = new MicrosoftAuth();
   private final List<Account> accounts = new ArrayList<>();
   private final Map<UUID, PlayerSkin> skins = new ConcurrentHashMap<>();
   private final Map<UUID, Boolean> skinRequests = new ConcurrentHashMap<>();
   private Account launcherAccount;
   private User launcherSession;
   private Account active;
   @Nullable
   private String savedActiveKey;
   private volatile boolean switching;
   private YggdrasilAuthenticationService authService;

   public AccountManager(Path configRoot, NotificationManager notifications) {
      this.file = configRoot.resolve("accounts.json");
      this.notifications = notifications;
   }

   public void ensureInit() {
      if (this.launcherAccount == null) {
         this.init();
      }
   }

   private void init() {
      this.launcherSession = this.mc.getUser();
      UUID uuid = this.launcherSession.getProfileId() != null ? this.launcherSession.getProfileId() : Account.offlineUuid(this.launcherSession.getName());
      this.launcherAccount = new Account(Account.Type.LAUNCHER, this.launcherSession.getName(), uuid, null);
      this.launcherAccount.setLauncherToken(this.launcherSession.getAccessToken());
      this.accounts.add(this.launcherAccount);
      this.active = this.launcherAccount;
      this.load();
   }

   public void restoreActive() {
      this.ensureInit();
      if (this.savedActiveKey != null && !this.savedActiveKey.equals(this.launcherAccount.key())) {
         for (Account account : this.accounts) {
            if (account.key().equals(this.savedActiveKey)) {
               this.switchTo(account, success -> {
                  if (!success) {
                     this.notifications.warn("Accounts", "Could not restore " + account.name() + ", using launcher account");
                  }
               });
               return;
            }
         }
      }
   }

   public List<Account> accounts() {
      this.ensureInit();
      return Collections.unmodifiableList(this.accounts);
   }

   public Account active() {
      this.ensureInit();
      return this.active;
   }

   public boolean isSwitching() {
      return this.switching;
   }

   public MicrosoftAuth auth() {
      return this.auth;
   }

   public boolean isPremium() {
      this.ensureInit();
      return this.active.type() == Account.Type.MICROSOFT || this.active.type() == Account.Type.LAUNCHER && hasRealToken(this.launcherSession);
   }

   public PlayerSkin skin(Account account) {
      if (account.type() == Account.Type.OFFLINE) {
         return DefaultPlayerSkin.get(account.uuid());
      } else {
         PlayerSkin cached = this.skins.get(account.uuid());
         if (cached != null) {
            return cached;
         } else {
            if (this.skinRequests.putIfAbsent(account.uuid(), Boolean.TRUE) == null) {
               CompletableFuture.<ProfileResult>supplyAsync(() -> this.sessionService().fetchProfile(account.uuid(), false), Util.nonCriticalIoPool())
                  .thenCompose(
                     result -> result == null
                        ? CompletableFuture.completedFuture(DefaultPlayerSkin.get(account.uuid()))
                        : this.mc
                           .getSkinManager()
                           .getOrLoad(result.profile())
                           .thenApply(optional -> optional.orElseGet(() -> DefaultPlayerSkin.get(account.uuid())))
                  )
                  .whenComplete((textures, error) -> {
                     if (textures != null) {
                        this.skins.put(account.uuid(), textures);
                     }
                  });
            }

            return DefaultPlayerSkin.get(account.uuid());
         }
      }
   }

   public void forgetSkin(Account account) {
      this.skins.remove(account.uuid());
      this.skinRequests.remove(account.uuid());
   }

   public Account launcherAccount() {
      this.ensureInit();
      return this.launcherAccount;
   }

   @Nullable
   public String addOffline(String name) {
      this.ensureInit();
      String trimmed = name == null ? "" : name.trim();
      if (!Account.isValidOfflineName(trimmed)) {
         return "Use 3-16 letters, numbers or underscores";
      } else {
         for (Account account : this.accounts) {
            if (account.type() == Account.Type.OFFLINE && account.name().equalsIgnoreCase(trimmed)) {
               return "That offline account already exists";
            }
         }

         this.accounts.add(Account.offline(trimmed));
         this.save();
         return null;
      }
   }

   public Account addMicrosoft(MicrosoftAuth.Result result) {
      this.ensureInit();

      for (Account account : this.accounts) {
         if (account.type() == Account.Type.MICROSOFT && account.uuid().equals(result.uuid())) {
            account.updateFromLogin(result);
            this.save();
            return account;
         }
      }

      Account accountx = new Account(Account.Type.MICROSOFT, result.name(), result.uuid(), result.refreshToken());
      accountx.updateFromLogin(result);
      this.accounts.add(accountx);
      this.save();
      return accountx;
   }

   public boolean remove(Account account) {
      if (account.type() == Account.Type.LAUNCHER) {
         return false;
      } else {
         if (account == this.active) {
            this.apply(this.launcherAccount);
         }

         this.accounts.remove(account);
         TokenVault.forget(account.storedToken());
         this.save();
         return true;
      }
   }

   public void switchTo(Account account, Consumer<Boolean> callback) {
      if (this.switching) {
         callback.accept(false);
      } else if (this.mc.level != null) {
         this.notifications.warn("Accounts", "Leave the world before switching accounts");
         callback.accept(false);
      } else if (account.type() == Account.Type.MICROSOFT && !account.hasValidAccessToken()) {
         this.switching = true;
         CompletableFuture.<MicrosoftAuth.Result>supplyAsync(() -> {
            try {
               return this.auth.refresh(account.refreshToken(), message -> {});
            } catch (Exception var3) {
               throw new RuntimeException(Http.describe(var3), var3);
            }
         }, Util.nonCriticalIoPool()).whenComplete((result, error) -> this.mc.execute(() -> {
            this.switching = false;
            if (error != null) {
               Throwable cause = error.getCause() != null ? error.getCause() : error;
               this.notifications.error("Accounts", cause.getMessage());
               callback.accept(false);
            } else {
               account.updateFromLogin(result);
               this.save();
               this.apply(account);
               callback.accept(true);
            }
         }));
      } else {
         this.apply(account);
         callback.accept(true);
      }
   }

   private void apply(Account account) {
      MinecraftClientSessionAccessor accessor = (MinecraftClientSessionAccessor)this.mc;
      User session;
      UserApiService api;
      ProfileKeyPairManager keys;
      CompletableFuture<ProfileResult> profile;
      CompletableFuture<UserProperties> properties;
      switch (account.type()) {
         case LAUNCHER:
            session = this.launcherSession;
            api = this.createApi(this.launcherSession);
            keys = api == UserApiService.OFFLINE
               ? ProfileKeyPairManager.EMPTY_KEY_MANAGER
               : ProfileKeyPairManager.create(api, session, this.mc.gameDirectory.toPath());
            profile = this.fetchProfileAsync(session);
            properties = fetchPropertiesAsync(api);
            break;
         case MICROSOFT:
            session = new User(
               account.name(), account.uuid(), account.accessToken(), Optional.ofNullable(account.xuid()).filter(s -> !s.isEmpty()), Optional.empty(), Type.MSA
            );
            api = this.createApi(session);
            keys = ProfileKeyPairManager.create(api, session, this.mc.gameDirectory.toPath());
            profile = this.fetchProfileAsync(session);
            properties = fetchPropertiesAsync(api);
            break;
         default:
            session = new User(account.name(), account.uuid(), "0", Optional.empty(), Optional.empty(), Type.LEGACY);
            api = UserApiService.OFFLINE;
            keys = ProfileKeyPairManager.EMPTY_KEY_MANAGER;
            profile = CompletableFuture.completedFuture(new ProfileResult(new GameProfile(account.uuid(), account.name())));
            properties = CompletableFuture.completedFuture(UserApiService.OFFLINE_PROPERTIES);
      }

      accessor.nightshade$setSession(session);
      accessor.nightshade$setUserApiService(api);
      accessor.nightshade$setProfileKeys(keys);
      accessor.nightshade$setGameProfileFuture(profile);
      accessor.nightshade$setUserPropertiesFuture(properties);
      this.active = account;
      this.savedActiveKey = account.key();
      this.save();
      Log.info("Switched to {} account {}", account.type().label(), account.name());
      this.notifications.success("Accounts", "Playing as " + account.name() + " (" + account.type().label() + ")");
   }

   private UserApiService createApi(User session) {
      if (!hasRealToken(session)) {
         return UserApiService.OFFLINE;
      } else {
         try {
            return this.authenticationService().createUserApiService(session.getAccessToken());
         } catch (Exception var3) {
            Log.warn("Could not create user API service: {}", var3.toString());
            return UserApiService.OFFLINE;
         }
      }
   }

   private static boolean hasRealToken(User session) {
      String token = session.getAccessToken();
      return token != null && token.length() > 20 && !token.equals("0");
   }

   private MinecraftSessionService sessionService() {
      return this.mc.getMinecraftSessionService();
   }

   private YggdrasilAuthenticationService authenticationService() {
      if (this.authService == null) {
         this.authService = new YggdrasilAuthenticationService(this.mc.getProxy());
      }

      return this.authService;
   }

   private CompletableFuture<ProfileResult> fetchProfileAsync(User session) {
      UUID uuid = session.getProfileId();
      return uuid == null ? CompletableFuture.completedFuture(null) : CompletableFuture.supplyAsync(() -> {
         try {
            return this.sessionService().fetchProfile(uuid, true);
         } catch (RuntimeException var3) {
            return null;
         }
      }, Util.nonCriticalIoPool());
   }

   private static CompletableFuture<UserProperties> fetchPropertiesAsync(UserApiService api) {
      return CompletableFuture.supplyAsync(() -> {
         try {
            return api.fetchProperties();
         } catch (Exception var2) {
            return UserApiService.OFFLINE_PROPERTIES;
         }
      }, Util.nonCriticalIoPool());
   }

   private void load() {
      if (Files.exists(this.file)) {
         try {
            JsonElement root = JsonParser.parseString(Files.readString(this.file, StandardCharsets.UTF_8));
            JsonObject object = root.getAsJsonObject();
            if (object.has("active")) {
               this.savedActiveKey = object.get("active").getAsString();
            }

            if (object.has("accounts")) {
               for (JsonElement element : object.getAsJsonArray("accounts")) {
                  if (element.isJsonObject()) {
                     Account account = Account.fromJson(element.getAsJsonObject());
                     if (account != null) {
                        this.accounts.add(account);
                     }
                  }
               }
            }
         } catch (Exception var7) {
            Path backup = this.file.resolveSibling("accounts.corrupt-" + System.currentTimeMillis() + ".json");

            try {
               Files.move(this.file, backup);
            } catch (IOException var6) {
            }

            Log.warn("accounts.json was unreadable and has been moved to {}", backup.getFileName());
         }
      }
   }

   public void save() {
      JsonObject root = new JsonObject();
      root.addProperty("version", 1);
      if (this.savedActiveKey != null) {
         root.addProperty("active", this.savedActiveKey);
      }

      JsonArray array = new JsonArray();

      for (Account account : this.accounts) {
         if (account.type() != Account.Type.LAUNCHER) {
            array.add(account.toJson());
         }
      }

      root.add("accounts", array);

      try {
         Files.createDirectories(this.file.getParent());
         Path temp = this.file.resolveSibling("accounts.json.tmp");
         Files.writeString(temp, GSON.toJson(root), StandardCharsets.UTF_8);

         try {
            Files.setPosixFilePermissions(temp, PosixFilePermissions.fromString("rw-------"));
         } catch (IOException | UnsupportedOperationException var6) {
         }

         try {
            Files.move(temp, this.file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
         } catch (AtomicMoveNotSupportedException var5) {
            Files.move(temp, this.file, StandardCopyOption.REPLACE_EXISTING);
         }
      } catch (IOException var7) {
         Log.error("Failed to save accounts", var7);
      }
   }
}
