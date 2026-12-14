package com.nightshade.manager;

import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import org.jetbrains.annotations.Nullable;

public final class GameDetector {
   private static final String[][] KNOWN = new String[][]{
      {"BED WARS", "Bed Wars"},
      {"BEDWARS", "Bed Wars"},
      {"SKYWARS", "SkyWars"},
      {"SKY WARS", "SkyWars"},
      {"DUELS", "Duels"},
      {"THE BRIDGE", "The Bridge"},
      {"BRIDGE", "The Bridge"},
      {"MURDER MYSTERY", "Murder Mystery"},
      {"BUILD BATTLE", "Build Battle"},
      {"UHC", "UHC"},
      {"MEGA WALLS", "Mega Walls"},
      {"BLITZ", "Blitz SG"},
      {"PIT", "The Pit"},
      {"SKYBLOCK", "SkyBlock"},
      {"ARCADE", "Arcade"},
      {"TNT", "TNT Games"},
      {"PARKOUR", "Parkour"},
      {"PRACTICE", "Practice"},
      {"KITPVP", "KitPvP"},
      {"KIT PVP", "KitPvP"},
      {"BOXING", "Boxing"},
      {"SUMO", "Sumo"},
      {"CAPTURE THE WOOL", "Capture the Wool"},
      {"BATTLE BOX", "Battle Box"},
      {"HIDE AND SEEK", "Hide and Seek"},
      {"PROP HUNT", "Prop Hunt"},
      {"SURVIVAL", "Survival"},
      {"FACTIONS", "Factions"},
      {"PRISON", "Prison"},
      {"LIFESTEAL", "Lifesteal"},
      {"BOX PVP", "Box PvP"},
      {"NODEBUFF", "NoDebuff"},
      {"BUILDUHC", "Build UHC"}
   };

   private GameDetector() {
   }

   @Nullable
   public static String current(Minecraft mc) {
      if (mc.level != null && mc.player != null) {
         Objective objective = mc.level.getScoreboard().getDisplayObjective(DisplaySlot.SIDEBAR);
         return objective == null ? null : fromTitle(objective.getDisplayName().getString());
      } else {
         return null;
      }
   }

   @Nullable
   public static String fromTitle(String title) {
      if (title == null) {
         return null;
      } else {
         String clean = title.replaceAll("§.", "").replaceAll("[^\\p{L}\\p{N} ]", " ").replaceAll("\\s+", " ").trim();
         if (clean.length() < 2) {
            return null;
         } else {
            String up = clean.toUpperCase(Locale.ROOT);

            for (String[] k : KNOWN) {
               if ((" " + up + " ").contains(" " + k[0] + " ")) {
                  return k[1];
               }
            }

            if (clean.length() > 24) {
               clean = clean.substring(0, 24).trim();
            }

            StringBuilder b = new StringBuilder();

            for (String w : clean.split(" ")) {
               if (!w.isEmpty()) {
                  b.append(b.length() == 0 ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1).toLowerCase(Locale.ROOT));
               }
            }

            return b.toString();
         }
      }
   }
}
