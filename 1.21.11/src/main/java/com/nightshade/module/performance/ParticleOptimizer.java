package com.nightshade.module.performance;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.TerrainParticle;
import net.minecraft.world.phys.Vec3;

public final class ParticleOptimizer extends Module {
   private static volatile ParticleOptimizer active;
   private static final AtomicLong SKIPPED = new AtomicLong();
   private final ModeSetting mode = this.add(new ModeSetting("Mode", "Disable all particles or keep a fraction", "Reduce", "Reduce", "Disable"));
   private final NumberSetting keepPercent = this.add(new NumberSetting("Keep", "Percentage of particles kept in Reduce mode", 40.0, 5.0, 95.0, 5.0, "%"))
      .visibleWhen(() -> this.mode.is("Reduce"));
   private final BooleanSetting keepBlockBreak = this.add(new BooleanSetting("Keep Block Breaking", "Always keep block-breaking particles for feedback", true));
   private final NumberSetting maxDistance = this.add(
      new NumberSetting("Max Distance", "Particles further away than this are not spawned", 24.0, 8.0, 32.0, 2.0, " blocks")
   );
   private final BooleanSetting farPhysics = this.add(
      new BooleanSetting("Skip Far Collisions", "Particles further than 12 blocks stop checking for blocks to bounce off (you can't see the difference)", true)
   );
   private final BooleanSetting behind = this.add(
      new BooleanSetting("Skip Behind You", "Don't spawn particles behind you (more than 4 blocks back, in first person)", true)
   );
   private int counter;
   private static final AtomicLong PHYSICS_SKIPPED = new AtomicLong();

   public ParticleOptimizer() {
      super("Particle Optimizer", "Disables or reduces particle rendering", ModuleCategory.PERFORMANCE);
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }

   public static boolean shouldSkip(Particle particle) {
      ParticleOptimizer module = active;
      if (module == null) {
         return false;
      } else if (module.keepBlockBreak.get() && particle instanceof TerrainParticle) {
         return false;
      } else {
         boolean skip;
         if (module.outOfSight(particle)) {
            skip = true;
         } else if (module.mode.is("Disable")) {
            skip = true;
         } else {
            int keepOf20 = Math.max(1, (int)Math.round(module.keepPercent.get() / 5.0));
            module.counter = (module.counter + 1) % 20;
            skip = module.counter * keepOf20 % 20 >= keepOf20;
         }

         if (skip) {
            EffectProbe.hit("Particle Optimizer");
            SKIPPED.incrementAndGet();
         }

         return skip;
      }
   }

   private boolean outOfSight(Particle particle) {
      if (mc.gameRenderer != null && mc.player != null) {
         Vec3 at = particle.getBoundingBox().getCenter();
         Vec3 eye = mc.player.getEyePosition();
         double dx = at.x - eye.x;
         double dy = at.y - eye.y;
         double dz = at.z - eye.z;
         double distSq = dx * dx + dy * dy + dz * dz;
         double max = this.maxDistance.get();
         if (distSq > max * max) {
            return true;
         } else if (this.behind.get() && distSq > 16.0 && mc.options.getCameraType().isFirstPerson()) {
            Vec3 look = mc.player.getViewVector(1.0F);
            return dx * look.x + dy * look.y + dz * look.z < -4.0;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static long skippedTotal() {
      return SKIPPED.get();
   }

   public static long physicsSkippedTotal() {
      return PHYSICS_SKIPPED.get();
   }

   public static boolean skipPhysics(double x, double y, double z) {
      ParticleOptimizer module = active;
      if (module != null && module.farPhysics.get()) {
         Vec3 camera = mc.gameRenderer.getMainCamera().position();
         double dx = x - camera.x;
         double dy = y - camera.y;
         double dz = z - camera.z;
         if (dx * dx + dy * dy + dz * dz > 144.0) {
            PHYSICS_SKIPPED.incrementAndGet();
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }
}
