package com.nightshade.hud;

import com.nightshade.NightshadeClient;
import com.nightshade.mods.PerformancePack;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;

public final class HudPlaceholders {
   public static final Map<String, String> HELP = new LinkedHashMap<>();
   private static final Map<String, Function<Minecraft, String>> VALUES = new LinkedHashMap<>();
   private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

   private HudPlaceholders() {
   }

   private static void put(String name, String help, Function<Minecraft, String> value) {
      HELP.put(name, help);
      VALUES.put(name, value);
   }

   static long dayTime(Minecraft mc) {
      return mc.level.getOverworldClockTime();
   }

   private static String ping(Minecraft mc) {
      if (mc.isLocalServer()) {
         return "SP"; // same as the FPS/Ping HUD; "0 ms" looked broken in singleplayer
      } else if (mc.getConnection() != null && mc.player != null) {
         PlayerInfo info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
         return info == null ? "0" : Integer.toString(Math.max(0, info.getLatency()));
      } else {
         return "0";
      }
   }

   private static String server(Minecraft mc) {
      ServerData data = mc.getCurrentServer();
      return !mc.isLocalServer() && data != null ? data.ip : "Singleplayer";
   }

   public static String apply(String text) {
      if (text != null && text.indexOf(123) >= 0) {
         Minecraft mc = Minecraft.getInstance();
         StringBuilder out = new StringBuilder(text.length() + 16);
         int i = 0;

         while (i < text.length()) {
            char c = text.charAt(i);
            int end = c == '{' ? text.indexOf(125, i + 1) : -1;
            if (end > i && end - i <= 12) {
               Function<Minecraft, String> f = VALUES.get(text.substring(i + 1, end).toLowerCase(Locale.ROOT));
               if (f != null) {
                  String v;
                  try {
                     v = f.apply(mc);
                  } catch (Exception var9) {
                     v = "-";
                  }

                  out.append(v);
                  i = end + 1;
                  if ("SP".equals(v) && text.startsWith(" ms", i)) {
                     i += 3;
                  }

                  continue;
               }
            }

            out.append(c);
            i++;
         }

         return out.toString();
      } else {
         return text == null ? "" : text;
      }
   }

   static {
      put("fps", "frames per second", mc -> Integer.toString(mc.getFps()));
      put("ping", "your ping in ms", HudPlaceholders::ping);
      put("x", "block X", mc -> mc.player == null ? "-" : Integer.toString(mc.player.blockPosition().getX()));
      put("y", "block Y", mc -> mc.player == null ? "-" : Integer.toString(mc.player.blockPosition().getY()));
      put("z", "block Z", mc -> mc.player == null ? "-" : Integer.toString(mc.player.blockPosition().getZ()));
      put("facing", "north, east, south or west", mc -> mc.player == null ? "-" : mc.player.getDirection().getSerializedName());
      put("time", "real time (HH:mm)", mc -> LocalTime.now().format(CLOCK));
      put("day", "in-game day", mc -> mc.level == null ? "-" : Long.toString(dayTime(mc) / 24000L + 1L));
      put("server", "server address", HudPlaceholders::server);
      put("players", "players online", mc -> mc.getConnection() == null ? "0" : Integer.toString(mc.getConnection().getOnlinePlayers().size()));
      put("name", "your name", mc -> mc.player == null ? mc.getUser().getName() : mc.player.getName().getString());
      put("version", "Nightshade version", mc -> NightshadeClient.VERSION);
      put("mc", "Minecraft version", mc -> PerformancePack.gameVersion());
   }
}
