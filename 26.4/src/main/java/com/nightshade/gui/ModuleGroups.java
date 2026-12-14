package com.nightshade.gui;

import com.nightshade.module.Module;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/**
 * Related modules shown as one folder tile in the module menu, so the grid isn't full of tiny
 * single-purpose tiles. Each module keeps its own settings, keybind and config file.
 */
public final class ModuleGroups {
   public record Group(String name, String description, Item icon, String... members) {
      boolean has(Module m) {
         for (String n : this.members) {
            if (n.endsWith("*") ? m.getName().startsWith(n.substring(0, n.length() - 1)) : m.getName().equals(n)) {
               return true;
            }
         }

         return false;
      }

      public List<Module> modules(List<Module> all) {
         List<Module> out = new ArrayList<>();

         for (String n : this.members) {
            for (Module m : all) {
               if (!out.contains(m) && (n.endsWith("*") ? m.getName().startsWith(n.substring(0, n.length() - 1)) : m.getName().equals(n))) {
                  out.add(m);
               }
            }
         }

         return out;
      }
   }

   private static List<Group> groups;

   private static List<Group> groups() {
      if (groups == null) {
         groups = List.of(
            new Group("World Info", "Biome, light level, day counter and clock", Items.CLOCK, "Biome", "Light Level", "Day Counter", "Clock"),
            new Group("Movement Stats", "Speed, rotation and hunger readouts", Items.FEATHER, "Speed", "Rotation", "Saturation"),
            new Group("Server Info", "Server address and resource pack", Items.NAME_TAG, "Server Address", "Pack Display"),
            new Group("Stopwatch", "The stopwatch HUD and its key", Items.RECOVERY_COMPASS, "Stopwatch", "Stopwatch Key"),
            new Group("Session", "Session stats on screen and the recap after fights", Items.WRITABLE_BOOK, "Session Stats", "Session Recap"),
            new Group("Combo", "Combo counter and combo trainer", Items.BLAZE_POWDER, "Combo Counter", "Combo Trainer"),
            new Group("Media", "Now playing and media keys", Items.JUKEBOX, "Spotify", "Media Play/Pause", "Media Next", "Media Previous"),
            new Group("Waypoints", "Waypoints on screen and the waypoint list", Items.LODESTONE, "Waypoints", "Waypoint Manager"),
            new Group("Chat", "Timestamps, stacking, mentions and chat search", Items.OAK_SIGN, "Chat Tools", "Chat Timestamps", "Chat Search"),
            new Group("Chat Macros", "Send a message or command with one key", Items.PAPER, "Chat Hotkey*"),
            new Group("Replays", "Record nearby fights and save clips", Items.ENDER_EYE, "Fight Replay", "Save Replay"),
            new Group("Hypixel", "Quick play, auto tip and auto gg", Items.GOLD_INGOT, "Quick Play", "Auto Tip", "Auto GG"),
            new Group("Camera", "Freelook and snaplook", Items.ENDER_PEARL, "Freelook", "Snaplook"),
            new Group("Culling", "Skip drawing things you can't see", Items.GLASS, "Entity Culling", "Block Entity Culling", "Shadow Culling", "Name Tag Culling", "Entity Render Limiter"),
            new Group("Menu Performance", "Lighter, cooler menus", Items.ITEM_FRAME, "Menu Optimizer", "Menu FPS Cap"),
            new Group("Effects & Particles", "Fewer particles, effects and animated textures", Items.FIREWORK_STAR, "Particle Optimizer", "Effect Reducer", "Animation Optimizer", "Weather & Clouds"),
            new Group("Hit Effects", "Particles, sounds, colours and numbers when you hit", Items.REDSTONE, "Hit Particles", "Hit Sounds", "Hit Feedback", "Hit Color", "Damage Indicators", "Kill Effects"),
            new Group("Warnings", "Low durability and low health alerts", Items.BELL, "Durability Warning", "Low Health Warning"),
            new Group("World Look", "Time, weather, brightness and fog", Items.SUNFLOWER, "Time Changer", "Weather Changer", "Fullbright", "No Fog"),
            new Group("Screen Effects", "Hurt camera shake and fire overlay", Items.CAMPFIRE, "No Hurt Cam", "Low Fire")
         );
      }

      return groups;
   }

   @Nullable
   public static Group of(Module module) {
      for (Group g : groups()) {
         if (g.has(module)) {
            return g;
         }
      }

      return null;
   }

   private ModuleGroups() {
   }
}
