package com.nightshade.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.nightshade.NightshadeClient;
import com.nightshade.module.utility.HypixelTools;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerData.Type;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import org.jetbrains.annotations.Nullable;

public final class RecentGames {
   public static final int MAX = 6;
   static final long SEND_DELAY_MS = 2500L;
   static final long PENDING_TIMEOUT_MS = 90000L;
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static RecentGames.Data data;
   @Nullable
   private static RecentGames.Game pending;
   private static long pendingSince;
   private static long joinedAt;
   public static volatile String lastSentForTest;

   private RecentGames() {
   }

   private static Path file() {
      return FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("recent_games.json");
   }

   private static synchronized RecentGames.Data data() {
      if (data == null) {
         try {
            data = Files.exists(file()) ? (RecentGames.Data)GSON.fromJson(Files.readString(file(), StandardCharsets.UTF_8), RecentGames.Data.class) : null;
         } catch (Exception var1) {
            data = null;
         }

         if (data == null) {
            data = new RecentGames.Data();
         }

         if (data.games == null) {
            data.games = new ArrayList<>();
         }

         data.games.removeIf(g -> g == null || g.label() == null || g.command() == null || g.server() == null);
      }

      return data;
   }

   private static synchronized void save() {
      try {
         Files.createDirectories(file().getParent());
         Path tmp = file().resolveSibling("recent_games.json.tmp");
         Files.writeString(tmp, GSON.toJson(data()), StandardCharsets.UTF_8);
         Files.move(tmp, file(), StandardCopyOption.REPLACE_EXISTING);
      } catch (Exception var1) {
      }
   }

   public static synchronized List<RecentGames.Game> list() {
      return List.copyOf(data().games);
   }

   public static synchronized void remember(String label, String command, String server, String serverName) {
      data().games.removeIf(g -> g.command().equalsIgnoreCase(command) && g.server().equalsIgnoreCase(server));
      data().games.add(0, new RecentGames.Game(label, command, server, serverName, System.currentTimeMillis()));

      while (data().games.size() > 6) {
         data().games.remove(data().games.size() - 1);
      }

      save();
   }

   public static synchronized void clear() {
      data().games.clear();
      save();
   }

   static boolean onServer(Minecraft mc, String server) {
      if (HypixelTools.testHypixel && server.contains("hypixel")) {
         return mc.getConnection() != null;
      } else {
         ServerData current = mc.getCurrentServer();
         if (mc.getConnection() != null && current != null && current.ip != null) {
            String want = server.toLowerCase(Locale.ROOT);
            String root = !want.startsWith("mc.") && !want.startsWith("play.") ? want : want.substring(want.indexOf(46) + 1);
            return current.ip.toLowerCase(Locale.ROOT).contains(root);
         } else {
            return false;
         }
      }
   }

   public static void play(RecentGames.Game game, @Nullable Screen from) {
      Minecraft mc = Minecraft.getInstance();
      remember(game.label(), game.command(), game.server(), game.serverName());
      if (onServer(mc, game.server())) {
         send(mc, game.command());
         notify("Joining " + game.label());
         mc.setScreen(null);
      } else {
         synchronized (RecentGames.class) {
            pending = game;
            pendingSince = System.currentTimeMillis();
            joinedAt = 0L;
         }

         connect(mc, from, game.serverName(), game.server());
      }
   }

   public static void connect(Minecraft mc, @Nullable Screen from, String name, String address) {
      Screen back = (Screen)(mc.level == null && from != null ? from : new TitleScreen());
      if (mc.level != null) {
         PauseScreen.disconnectFromWorld(mc, ClientLevel.DEFAULT_QUIT_MESSAGE);
      }

      ServerData data = new ServerData(name, address, Type.OTHER);
      ConnectScreen.startConnecting(back, mc, ServerAddress.parseString(address), data, false, null);
   }

   private static void send(Minecraft mc, String command) {
      lastSentForTest = command;
      if (mc.getConnection() != null) {
         mc.getConnection().sendCommand(command);
      }
   }

   private static void notify(String message) {
      try {
         NightshadeClient.client().notifications().success("Quick Play", message);
      } catch (Exception var2) {
      }
   }

   public static void tick(Minecraft mc) {
      RecentGames.Game game;
      synchronized (RecentGames.class) {
         game = pending;
      }

      if (game != null) {
         long now = System.currentTimeMillis();
         if (now - pendingSince > 90000L) {
            synchronized (RecentGames.class) {
               pending = null;
            }
         } else if (mc.player == null || !onServer(mc, game.server())) {
            joinedAt = 0L;
         } else if (joinedAt == 0L) {
            joinedAt = now;
         } else {
            if (now - joinedAt >= 2500L) {
               synchronized (RecentGames.class) {
                  pending = null;
               }

               send(mc, game.command());
               notify("Joining " + game.label());
            }
         }
      }
   }

   @Nullable
   public static synchronized RecentGames.Game pendingForTest() {
      return pending;
   }

   public static synchronized void queueForTest(RecentGames.Game game) {
      pending = game;
      pendingSince = System.currentTimeMillis();
      joinedAt = 0L;
   }

   public static synchronized void joinedLongAgoForTest() {
      joinedAt = System.currentTimeMillis() - 2500L - 1L;
   }

   private static final class Data {
      List<RecentGames.Game> games = new ArrayList<>();
   }

   public record Game(String label, String command, String server, String serverName, long time) {
   }
}
