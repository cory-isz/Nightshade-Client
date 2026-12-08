package com.nightshade.mods;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.nightshade.util.Log;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;
import org.jetbrains.annotations.Nullable;

public final class SmartPreset {
   public static final int[] TARGETS = new int[]{60, 120, 144};
   static final double HEADROOM = 1.6;
   static final double SHORTFALL = 0.85;

   private SmartPreset() {
   }

   private static Path undoFile() {
      return FabricLoader.getInstance().getConfigDir().resolve("nightshade").resolve("smart_preset_undo.json");
   }

   public static SmartPreset.Tier current(Options o) {
      int rd = (Integer)o.renderDistance().get();
      SmartPreset.Tier best = SmartPreset.Tier.BALANCED;
      int bestDiff = Integer.MAX_VALUE;

      for (SmartPreset.Tier t : SmartPreset.Tier.values()) {
         int d = Math.abs(t.renderDistance - rd);
         if (d < bestDiff) {
            bestDiff = d;
            best = t;
         }
      }

      return best;
   }

   public static SmartPreset.Tier recommend(SmartPreset.Tier now, double avgFps, double lowFps, int target) {
      if (avgFps < target * 0.5) {
         // far below target: one step at a time would take several tests to get there
         return SmartPreset.Tier.LOW_END;
      } else if (!(lowFps < target * 0.85) && !(avgFps < target)) {
         return lowFps >= target * 1.6 ? now.nicer() : now;
      } else {
         return now.lighter();
      }
   }

   public static String reason(SmartPreset.Tier now, SmartPreset.Tier suggested, double lowFps, int target) {
      String lows = "1% lows " + Math.round(lowFps) + " fps, target " + target;
      return suggested == now
         ? "Your settings fit (" + lows + ")"
         : (suggested.ordinal() > now.ordinal() ? "Lighter settings for smoother play (" : "You have room for nicer visuals (") + lows + ")";
   }

   public static boolean canUndo() {
      return Files.exists(undoFile());
   }

   /** Average FPS of the last test before a preset was applied, shown after the next test. 0 when there is nothing to compare. */
   public static double beforeFps;

   public static boolean apply(SmartPreset.Tier t) {
      Options o = Minecraft.getInstance().options;
      PerformancePack.Bench last = PerformancePack.latest();
      beforeFps = last == null ? 0.0 : last.fps();
      if (!canUndo()) {
         JsonObject saved = new JsonObject();
         saved.addProperty("renderDistance", (Number)o.renderDistance().get());
         saved.addProperty("simulationDistance", (Number)o.simulationDistance().get());
         saved.addProperty("entityDistanceScaling", (Number)o.entityDistanceScaling().get());
         saved.addProperty("cloudStatus", ((CloudStatus)o.cloudStatus().get()).name());
         saved.addProperty("entityShadows", (Boolean)o.entityShadows().get());
         saved.addProperty("biomeBlendRadius", (Number)o.biomeBlendRadius().get());
         saved.addProperty("particles", ((ParticleStatus)o.particles().get()).name());
         saved.addProperty("ambientOcclusion", (Boolean)o.ambientOcclusion().get());
         saved.addProperty("mipmapLevels", (Number)o.mipmapLevels().get());
         saved.addProperty("enableVsync", (Boolean)o.enableVsync().get());

         try {
            Files.createDirectories(undoFile().getParent());
            Files.writeString(undoFile(), saved.toString(), StandardCharsets.UTF_8);
         } catch (Exception var4) {
            Log.warn("Smart preset: could not save your settings: {}", var4.getMessage());
            return false;
         }
      }

      o.renderDistance().set(t.renderDistance);
      o.simulationDistance().set(t.simulationDistance);
      o.entityDistanceScaling().set(t.entityDistance);
      o.cloudStatus().set(t.clouds);
      o.entityShadows().set(t.shadows);
      o.biomeBlendRadius().set(t.biomeBlend);
      o.particles().set(t.particles);
      if (t == SmartPreset.Tier.LOW_END) {
         o.ambientOcclusion().set(false);
         o.mipmapLevels().set(0);
         o.enableVsync().set(false);
      }

      o.save();
      return true;
   }

   public static boolean undo() {
      if (!canUndo()) {
         return false;
      } else {
         Options o = Minecraft.getInstance().options;

         try {
            JsonObject s = JsonParser.parseString(Files.readString(undoFile(), StandardCharsets.UTF_8)).getAsJsonObject();
            o.renderDistance().set(s.get("renderDistance").getAsInt());
            o.simulationDistance().set(s.get("simulationDistance").getAsInt());
            o.entityDistanceScaling().set(s.get("entityDistanceScaling").getAsDouble());
            o.cloudStatus().set(CloudStatus.valueOf(s.get("cloudStatus").getAsString()));
            o.entityShadows().set(s.get("entityShadows").getAsBoolean());
            o.biomeBlendRadius().set(s.get("biomeBlendRadius").getAsInt());
            o.particles().set(ParticleStatus.valueOf(s.get("particles").getAsString()));
            if (s.has("mipmapLevels")) {
               o.ambientOcclusion().set(s.get("ambientOcclusion").getAsBoolean());
               o.mipmapLevels().set(s.get("mipmapLevels").getAsInt());
               o.enableVsync().set(s.get("enableVsync").getAsBoolean());
            }

            o.save();
            Files.deleteIfExists(undoFile());
            return true;
         } catch (Exception var2) {
            Log.warn("Smart preset: could not restore settings: {}", var2.getMessage());
            return false;
         }
      }
   }

   @Nullable
   public static SmartPreset.Tier suggestion(int target) {
      PerformancePack.Bench b = PerformancePack.latest();
      return b == null ? null : recommend(current(Minecraft.getInstance().options), b.fps(), b.low(), target);
   }

   public static enum Tier {
      QUALITY("Quality", 16, 12, 1.0, CloudStatus.FANCY, true, 2, ParticleStatus.ALL),
      BALANCED("Balanced", 12, 10, 1.0, CloudStatus.FAST, true, 1, ParticleStatus.ALL),
      PERFORMANCE("Performance", 8, 8, 0.75, CloudStatus.OFF, false, 1, ParticleStatus.DECREASED),
      LOW("Low", 6, 5, 0.5, CloudStatus.OFF, false, 0, ParticleStatus.MINIMAL),
      LOW_END("Low-end", 5, 5, 0.5, CloudStatus.OFF, false, 0, ParticleStatus.MINIMAL);

      public final String label;
      final int renderDistance;
      final int simulationDistance;
      final double entityDistance;
      final CloudStatus clouds;
      final boolean shadows;
      final int biomeBlend;
      final ParticleStatus particles;

      private Tier(
         String label,
         int renderDistance,
         int simulationDistance,
         double entityDistance,
         CloudStatus clouds,
         boolean shadows,
         int biomeBlend,
         ParticleStatus particles
      ) {
         this.label = label;
         this.renderDistance = renderDistance;
         this.simulationDistance = simulationDistance;
         this.entityDistance = entityDistance;
         this.clouds = clouds;
         this.shadows = shadows;
         this.biomeBlend = biomeBlend;
         this.particles = particles;
      }

      SmartPreset.Tier lighter() {
         return this == LOW_END ? LOW_END : values()[this.ordinal() + 1];
      }

      SmartPreset.Tier nicer() {
         return this == QUALITY ? QUALITY : values()[this.ordinal() - 1];
      }
   }
}
