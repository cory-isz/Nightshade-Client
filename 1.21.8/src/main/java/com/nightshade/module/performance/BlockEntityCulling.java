package com.nightshade.module.performance;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;
import com.nightshade.util.Occlusion;
import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class BlockEntityCulling extends Module {
   private static BlockEntityCulling instance;
   private static final AtomicLong SKIPPED = new AtomicLong();
   private final NumberSetting distance = this.add(
      new NumberSetting("Max Distance", "Render distance for block entities (64 = like vanilla)", 64.0, 8.0, 128.0, 4.0, " blocks")
   );
   private final BooleanSetting signsSeparately = this.add(new BooleanSetting("Limit Signs More", "Use a shorter distance for signs", false));
   private final NumberSetting signDistance = this.add(new NumberSetting("Sign Distance", "Render distance for signs", 24.0, 4.0, 64.0, 2.0, " blocks"))
      .visibleWhen(this.signsSeparately::get);
   private final BooleanSetting behindWalls = this.add(
      new BooleanSetting("Hide Behind Walls", "Skip block entities completely hidden behind solid blocks (you cannot see them anyway)", true)
   );
   private final Long2LongOpenHashMap visibility = new Long2LongOpenHashMap();
   private long visibilityTime = -1L;
   private int testsThisTick;
   private final BooleanSetting containers = this.add(new BooleanSetting("Containers", "Cull chests, ender chests and shulker boxes", true));
   private final BooleanSetting decorations = this.add(new BooleanSetting("Decorations", "Cull banners and heads", true));
   private final BooleanSetting others = this.add(new BooleanSetting("Other Block Entities", "Cull everything else (beds, bells, lecterns...)", true));

   public BlockEntityCulling() {
      super("Block Entity Culling", "Skips chests, signs and banners that are hidden behind walls or far away", ModuleCategory.PERFORMANCE);
      this.enabledByDefault();
      instance = this;
   }

   public static boolean shouldSkip(BlockEntity blockEntity, Vec3 camera) {
      BlockEntityCulling culling = instance;
      if (culling != null && culling.isEnabled()) {
         double max;
         if (blockEntity instanceof SignBlockEntity) {
            max = culling.signsSeparately.get() ? culling.signDistance.get() : culling.distance.get();
         } else if (!(blockEntity instanceof ChestBlockEntity)
            && !(blockEntity instanceof EnderChestBlockEntity)
            && !(blockEntity instanceof ShulkerBoxBlockEntity)) {
            if (!(blockEntity instanceof BannerBlockEntity) && !(blockEntity instanceof SkullBlockEntity)) {
               if (!culling.others.get()) {
                  return false;
               }

               max = culling.distance.get();
            } else {
               if (!culling.decorations.get()) {
                  return false;
               }

               max = culling.distance.get();
            }
         } else {
            if (!culling.containers.get()) {
               return false;
            }

            max = culling.distance.get();
         }

         boolean skip = blockEntity.getBlockPos().distToCenterSqr(camera) > max * max || culling.behindWalls.get() && culling.hidden(blockEntity, camera);
         if (skip) {
            EffectProbe.hit("Block Entity Culling");
            SKIPPED.incrementAndGet();
         }

         return skip;
      } else {
         return false;
      }
   }

   private boolean hidden(BlockEntity blockEntity, Vec3 camera) {
      Level level = blockEntity.getLevel();
      if (level == null) {
         return false;
      } else {
         long now = level.getGameTime();
         if (now != this.visibilityTime) {
            this.visibilityTime = now;
            this.testsThisTick = 0;
            if (this.visibility.size() > 8192) {
               this.visibility.clear();
            }
         }

         long key = blockEntity.getBlockPos().asLong();
         long cached = this.visibility.getOrDefault(key, Long.MIN_VALUE);
         if (cached != Long.MIN_VALUE && now - (cached >> 1) < 4L) {
            return (cached & 1L) == 0L;
         } else if (this.testsThisTick++ > 400) {
            return false;
         } else {
            BlockPos pos = blockEntity.getBlockPos();
            boolean visible = Occlusion.isVisible(level, new AABB(pos).inflate(0.05), camera.x, camera.y, camera.z);
            this.visibility.put(key, now << 1 | (visible ? 1L : 0L));
            return !visible;
         }
      }
   }

   public static long skippedTotal() {
      return SKIPPED.get();
   }
}
