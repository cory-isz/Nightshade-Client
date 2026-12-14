package com.nightshade.gui;

import com.nightshade.module.Module;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

/** A Minecraft item shown as each module's icon in the module menu. */
public final class ModuleIcons {
   private static final Map<String, ItemStack> CACHE = new HashMap<>();

   @Nullable
   public static ItemStack of(Module module) {
      ItemStack cached = CACHE.get(module.getName());
      if (cached == null) {
         cached = stack(item(module));
         if (cached != null) {
            CACHE.put(module.getName(), cached);
         }
      }

      return cached;
   }

   /** Null until item components are bound (on the title screen of some versions they aren't yet). */
   @Nullable
   public static ItemStack stack(Item item) {
      try {
         return new ItemStack(item);
      } catch (RuntimeException e) {
         return null;
      }
   }

   private static Item item(Module module) {
      String n = module.getName();
      if (n.startsWith("Chat Hotkey")) {
         return Items.PAPER;
      }

      return switch (n) {
         case "Armor Status" -> Items.DIAMOND_CHESTPLATE;
         case "Biome" -> Items.GRASS_BLOCK;
         case "Clock" -> Items.CLOCK;
         case "Combo Counter", "Combo Trainer" -> Items.BLAZE_POWDER;
         case "Compass" -> Items.COMPASS;
         case "Coordinates" -> Items.MAP;
         case "CPS Counter" -> Items.STONE_PRESSURE_PLATE;
         case "Custom Text" -> Items.OAK_SIGN;
         case "Day Counter" -> Items.DAYLIGHT_DETECTOR;
         case "FPS & Ping" -> Items.REDSTONE_TORCH;
         case "Item Counter" -> Items.ARROW;
         case "Keystrokes" -> Items.LEVER;
         case "Last Death" -> Items.SKELETON_SKULL;
         case "Light Level" -> Items.TORCH;
         case "Memory Usage" -> Items.COMPARATOR;
         case "Frame Time Graph" -> Items.REPEATER;
         case "Lag Spike Finder" -> Items.SPYGLASS;
         case "Minimap" -> Items.FILLED_MAP;
         case "Module List" -> Items.BOOKSHELF;
         case "Pack Display" -> Items.PAINTING;
         case "Potion Effects" -> Items.POTION;
         case "Rotation" -> Items.SPYGLASS;
         case "Saturation" -> Items.COOKED_BEEF;
         case "Server Address" -> Items.NAME_TAG;
         case "Session Stats", "Session Recap" -> Items.WRITABLE_BOOK;
         case "Speed" -> Items.FEATHER;
         case "Spotify" -> Items.JUKEBOX;
         case "Media Play/Pause" -> Items.MUSIC_DISC_CAT;
         case "Media Next" -> Items.MUSIC_DISC_BLOCKS;
         case "Media Previous" -> Items.MUSIC_DISC_CHIRP;
         case "Sprint Trainer" -> Items.SUGAR;
         case "Stopwatch", "Stopwatch Key" -> Items.RECOVERY_COMPASS;
         case "Target HUD" -> Items.TARGET;
         case "Watermark" -> Items.AMETHYST_SHARD;
         case "Waypoints", "Waypoint Manager" -> Items.LODESTONE;
         case "ClickGUI" -> Items.CRAFTING_TABLE;
         case "HUD Editor" -> Items.ARMOR_STAND;
         case "Keybind Overlay" -> Items.TRIPWIRE_HOOK;
         case "Main Menu" -> Items.OAK_DOOR;
         case "Notifications" -> Items.BELL;
         case "Profiles" -> Items.CHEST;
         case "Server Tips" -> Items.BOOK;
         case "Vanilla HUD" -> Items.GLASS_PANE;
         case "Animation Optimizer" -> Items.WATER_BUCKET;
         case "Block Entity Culling" -> Items.CHEST_MINECART;
         case "Dynamic FPS" -> Items.REPEATER;
         case "Effect Reducer" -> Items.GLASS_BOTTLE;
         case "Entity Culling" -> Items.GLASS;
         case "Entity Render Limiter" -> Items.BARRIER;
         case "FPS Boost" -> Items.REDSTONE_BLOCK;
         case "Menu FPS Cap" -> Items.SNOWBALL;
         case "Menu Optimizer" -> Items.ITEM_FRAME;
         case "Name Tag Culling" -> Items.NAME_TAG;
         case "Particle Optimizer" -> Items.FIREWORK_STAR;
         case "Shadow Culling" -> Items.INK_SAC;
         case "Weather & Clouds" -> Items.SNOW_BLOCK;
         case "Auto GG" -> Items.EMERALD;
         case "Cooldown HUD" -> Items.SHIELD;
         case "Damage Indicators" -> Items.IRON_SWORD;
         case "Durability Warning" -> Items.ANVIL;
         case "Health Tags" -> Items.GOLDEN_APPLE;
         case "Hit Feedback" -> Items.DIAMOND_SWORD;
         case "Hit Particles" -> Items.NETHER_STAR;
         case "Hit Sounds" -> Items.NOTE_BLOCK;
         case "Hitboxes" -> Items.SCAFFOLDING;
         case "Item View" -> Items.STICK;
         case "Kill Effects" -> Items.TRIDENT;
         case "Low Health Warning" -> Items.GHAST_TEAR;
         case "Reach Display" -> Items.BOW;
         case "Shield Status" -> Items.SHIELD;
         case "Totem Pop Counter" -> Items.TOTEM_OF_UNDYING;
         case "Trajectories" -> Items.CROSSBOW;
         case "Auto Tip" -> Items.GOLD_NUGGET;
         case "Chat Search" -> Items.SPYGLASS;
         case "Chat Timestamps" -> Items.CLOCK;
         case "Chat Tools" -> Items.WRITABLE_BOOK;
         case "Discord Rich Presence" -> Items.ECHO_SHARD;
         case "Fight Replay", "Save Replay" -> Items.ENDER_EYE;
         case "Freelook" -> Items.ENDER_PEARL;
         case "Friends" -> Items.PLAYER_HEAD;
         case "Nick Hider" -> Items.LEATHER_HELMET;
         case "Quick Play" -> Items.GOLD_INGOT;
         case "Snaplook" -> Items.CARVED_PUMPKIN;
         case "Toast Control" -> Items.BREAD;
         case "Toggle Sprint" -> Items.LEATHER_BOOTS;
         case "World Map" -> Items.FILLED_MAP;
         case "Zoom" -> Items.SPYGLASS;
         case "Block Outline" -> Items.STONE;
         case "Cosmetics" -> Items.ELYTRA;
         case "Custom Crosshair" -> Items.TARGET;
         case "Emote Wheel" -> Items.CAKE;
         case "Fullbright" -> Items.GLOWSTONE;
         case "Hit Color" -> Items.FERMENTED_SPIDER_EYE;
         case "Item Physics" -> Items.DIAMOND;
         case "Low Fire" -> Items.CAMPFIRE;
         case "No Fog" -> Items.ICE;
         case "No Hurt Cam" -> Items.IRON_CHESTPLATE;
         case "Old Animations" -> Items.GOLDEN_SWORD;
         case "Own Nametag" -> Items.NAME_TAG;
         case "Particles" -> Items.GLOW_INK_SAC;
         case "Scoreboard" -> Items.OAK_HANGING_SIGN;
         case "TNT Countdown" -> Items.TNT;
         case "Time Changer" -> Items.SUNFLOWER;
         case "Weather Changer" -> Items.WATER_BUCKET;
         default -> switch (module.getCategory()) {
            case HUD -> Items.ITEM_FRAME;
            case VISUAL -> Items.AMETHYST_SHARD;
            case PVP -> Items.IRON_SWORD;
            case PERFORMANCE -> Items.REDSTONE;
            case UTILITY -> Items.IRON_PICKAXE;
            case INTERFACE -> Items.CRAFTING_TABLE;
         };
      };
   }

   private ModuleIcons() {
   }
}
