package com.nightshade.mods;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

/** Finds lag spikes while you play and guesses what caused each one (1.56). */
public final class SpikeWatch {
   public static final int GRAPH = 120;
   public static final float SPIKE_MS = 120.0F;
   private static final float[] recent = new float[GRAPH];
   private static int head;
   private static long lastFrame;
   private static double typicalMs = 16.0;
   private static long gcAtLastFrame = -1L;
   private static final int[] chunksPerTick = new int[20];
   private static int tickIndex;
   private static int entities;
   private static long inWorldSince;
   private static final List<SpikeWatch.Spike> spikes = new ArrayList<>();
   private static final List<GarbageCollectorMXBean> GC = ManagementFactory.getGarbageCollectorMXBeans();

   public record Spike(long at, float ms, String cause) {
   }

   private SpikeWatch() {
   }

   static long gcMillis() {
      long t = 0L;
      for (GarbageCollectorMXBean b : GC) {
         t += Math.max(0L, b.getCollectionTime());
      }

      return t;
   }

   /** Called every in-game frame. */
   public static void onFrame() {
      long now = System.nanoTime();
      long gc = gcMillis();
      if (lastFrame != 0L) {
         float ms = (float)(now - lastFrame) / 1000000.0F;
         recent[head] = ms;
         head = (head + 1) % GRAPH;
         long gcDelta = gcAtLastFrame < 0L ? 0L : gc - gcAtLastFrame;
         if (ms > SPIKE_MS && ms > typicalMs * 5.0 && ms < 30000.0F && inWorldSince > 0L && System.currentTimeMillis() - inWorldSince > 10000L) {
            record(ms, cause(ms, gcDelta, chunksLastSecond(), entities));
         } else if (ms < typicalMs * 2.0) {
            typicalMs = typicalMs * 0.98 + ms * 0.02;
         }
      }

      lastFrame = now;
      gcAtLastFrame = gc;
   }

   /** Called every client tick: what the world is doing. */
   public static void onTick(Minecraft mc) {
      if (mc.level == null) {
         inWorldSince = 0L;
         lastFrame = 0L;
         return;
      }

      if (inWorldSince == 0L) {
         inWorldSince = System.currentTimeMillis();
      }

      chunksPerTick[tickIndex] = mc.level.getChunkSource().getLoadedChunksCount();
      tickIndex = (tickIndex + 1) % chunksPerTick.length;
      entities = mc.level.getEntityCount();
   }

   private static int chunksLastSecond() {
      int newest = chunksPerTick[(tickIndex + chunksPerTick.length - 1) % chunksPerTick.length];
      int oldest = chunksPerTick[tickIndex];
      return Math.max(0, newest - oldest);
   }

   static String cause(float ms, long gcMs, int newChunks, int entityCount) {
      if (gcMs >= ms * 0.4F) {
         return "memory clean-up (" + gcMs + " ms of garbage collection)";
      } else if (newChunks >= 12) {
         return "loading new chunks (" + newChunks + " in the last second)";
      } else if (entityCount >= 400) {
         return "lots of mobs and entities nearby (" + entityCount + ")";
      } else {
         return "something outside the world: another program, a mod, or a slow disk";
      }
   }

   private static synchronized void record(float ms, String cause) {
      spikes.add(new SpikeWatch.Spike(System.currentTimeMillis(), ms, cause));
      if (spikes.size() > 30) {
         spikes.remove(0);
      }
   }

   public static synchronized List<SpikeWatch.Spike> spikes() {
      return List.copyOf(spikes);
   }

   @Nullable
   public static synchronized SpikeWatch.Spike last() {
      return spikes.isEmpty() ? null : spikes.get(spikes.size() - 1);
   }

   /** The last GRAPH frame times, oldest first. */
   public static void recent(float[] out) {
      for (int i = 0; i < GRAPH; i++) {
         out[i] = recent[(head + i) % GRAPH];
      }
   }

   public static long physicalMemory() {
      try {
         return ((com.sun.management.OperatingSystemMXBean)ManagementFactory.getOperatingSystemMXBean()).getTotalMemorySize();
      } catch (Throwable var1) {
         return 0L;
      }
   }

   private static String gb(long bytes) {
      return String.format(Locale.ROOT, "%.1f GB", bytes / 1073741824.0);
   }

   /** A tip about Minecraft's memory, or null when it's fine. */
   public static String memoryTip(long max, long physical) {
      long g = 1073741824L;
      if (max < g * 3 / 2) {
         return "Minecraft only has " + gb(max) + " of memory, which causes stutters. Give it 3 to 4 GB in your launcher's Java settings (-Xmx4G).";
      } else if (physical > 0L && max > physical * 3 / 4) {
         return "Minecraft may use " + gb(max) + " of your " + gb(physical) + ", leaving too little for your PC. Lower it to about " + gb(Math.min(8 * g, physical / 2)) + " in your launcher.";
      } else if (max > 12 * g) {
         return "Minecraft has " + gb(max) + " of memory. Over 12 GB makes memory clean-ups take longer. 4 to 8 GB is plenty.";
      } else {
         return null;
      }
   }

   public static String causeForTest(float ms, long gcMs, int newChunks, int entityCount) {
      return cause(ms, gcMs, newChunks, entityCount);
   }
}
