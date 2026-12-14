package com.nightshade.module.performance;

import com.nightshade.manager.Friends;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;
import com.nightshade.util.Occlusion;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.Level;

public final class EntityCulling extends Module {
   private static volatile EntityCulling active;
   private final NumberSetting range = this.add(
      new NumberSetting("Max Distance", "Entities further away than this are left to Minecraft", 64.0, 16.0, 128.0, 8.0, " blocks")
   );
   private final NumberSetting recheck = this.add(
      new NumberSetting("Recheck Every", "How often each entity's visibility is tested again", 3.0, 1.0, 10.0, 1.0, " ticks")
   );
   private final BooleanSetting tickCulling = this.add(
      new BooleanSetting("Tick Culling", "Also skip updating hidden mobs and far dropped items on your side (big FPS win in busy areas)", true)
   );
   private final NumberSetting itemTickRange = this.add(
         new NumberSetting("Item Update Range", "Dropped items and XP orbs further than this stop updating on your side", 24.0, 8.0, 64.0, 4.0, " blocks")
      )
      .visibleWhen(this.tickCulling::get);
   private final BooleanSetting players = this.add(new BooleanSetting("Cull Players", "Also hide players behind walls (their name tags disappear too)", false));
   private final Int2LongOpenHashMap cache = new Int2LongOpenHashMap();
   private long frameTime = -1L;
   private int raysThisTick;
   private static final int RAY_BUDGET = 3000;
   private static long culled;
   private static long ticksSkipped;

   public EntityCulling() {
      super("Entity Culling", "Skips drawing entities hidden behind walls", ModuleCategory.PERFORMANCE);
      this.enabledByDefault();
   }

   @Override
   protected void onEnable() {
      this.cache.clear();
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
      this.cache.clear();
   }

   public static long ticksSkippedTotal() {
      return ticksSkipped;
   }

   public static boolean skipTick(Entity entity) {
      EntityCulling module = active;
      if (module != null
         && module.tickCulling.get()
         && mc.player != null
         && mc.level != null
         && entity != mc.player
         && entity != mc.getCameraEntity()
         && !(entity instanceof Player)
         && !entity.isVehicle()
         && !entity.isPassenger()
         && !(entity instanceof Projectile)
         && !entity.isCurrentlyGlowing()
         && !(entity instanceof VehicleEntity)) {
         boolean far = (entity instanceof ItemEntity || entity instanceof ExperienceOrb)
            && entity.distanceToSqr(mc.player) > module.itemTickRange.get() * module.itemTickRange.get();
         boolean hidden = false;
         if (!far) {
            long cached = module.cache.getOrDefault(entity.getId(), Long.MIN_VALUE);
            hidden = cached != Long.MIN_VALUE && (cached & 1L) == 0L && mc.level.getGameTime() - (cached >> 1) < 20L;
         }

         if (!far && !hidden) {
            return false;
         } else {
            ticksSkipped++;
            EffectProbe.hit("Entity Culling");
            return true;
         }
      } else {
         return false;
      }
   }

   public static long culledTotal() {
      return culled;
   }

   public static boolean shouldCull(Entity entity, double camX, double camY, double camZ) {
      EntityCulling module = active;
      if (module == null || mc.level == null || entity == mc.getCameraEntity() || entity == mc.player) {
         return false;
      } else if (entity.hasCustomName() && entity.isCustomNameVisible()) {
         return false;
      } else if (entity instanceof Player && Friends.isFriend(entity.getName().getString())) {
         return false;
      } else if ((!(entity instanceof Player) || module.players.get())
         && !entity.isCurrentlyGlowing()
         && !entity.hasPassenger(mc.player)
         && (mc.player == null || !mc.player.isSpectator() && entity.getVehicle() != mc.player)) {
         double max = module.range.get();
         if (entity.distanceToSqr(camX, camY, camZ) > max * max) {
            return false;
         } else {
            long now = mc.level.getGameTime();
            if (now != module.frameTime) {
               module.frameTime = now;
               module.raysThisTick = 0;
               if (module.cache.size() > 4096) {
                  module.cache.clear();
               }
            }

            long cached = module.cache.getOrDefault(entity.getId(), Long.MIN_VALUE);
            boolean visible;
            if (cached != Long.MIN_VALUE && now - (cached >> 1) < module.recheck.intValue()) {
               visible = (cached & 1L) != 0L;
            } else {
               if (module.raysThisTick > 3000) {
                  return false;
               }

               visible = module.isVisible(mc.level, entity, camX, camY, camZ);
               module.cache.put(entity.getId(), now << 1 | (visible ? 1L : 0L));
            }

            if (!visible) {
               culled++;
               EffectProbe.hit("Entity Culling");
            }

            return !visible;
         }
      } else {
         return false;
      }
   }

   private boolean isVisible(Level level, Entity entity, double camX, double camY, double camZ) {
      this.raysThisTick += 10;
      return Occlusion.isVisible(level, entity.getBoundingBox().inflate(0.1), camX, camY, camZ);
   }
}
