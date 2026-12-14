package com.nightshade.module.performance;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.item.ItemEntity;

public final class EntityRenderLimiter extends Module {
   private static volatile EntityRenderLimiter active;
   private static final AtomicLong CULLED = new AtomicLong();
   private final BooleanSetting items = this.add(new BooleanSetting("Limit Items", "Limit dropped item render distance", true));
   private final NumberSetting itemDistance = this.add(
         new NumberSetting("Item Distance", "Max render distance for dropped items", 32.0, 8.0, 128.0, 4.0, " blocks")
      )
      .visibleWhen(this.items::get);
   private final BooleanSetting orbs = this.add(new BooleanSetting("Limit XP Orbs", "Limit experience orb render distance", true));
   private final NumberSetting orbDistance = this.add(new NumberSetting("XP Orb Distance", "Max render distance for XP orbs", 24.0, 8.0, 128.0, 4.0, " blocks"))
      .visibleWhen(this.orbs::get);
   private final BooleanSetting armorStands = this.add(new BooleanSetting("Limit Armor Stands", "Limit render distance of unnamed armour stands", true));
   private final NumberSetting armorStandDistance = this.add(
         new NumberSetting("Armor Stand Distance", "Max render distance for unnamed armour stands", 48.0, 8.0, 128.0, 4.0, " blocks")
      )
      .visibleWhen(this.armorStands::get);

   public EntityRenderLimiter() {
      super("Entity Render Limiter", "Skips rendering distant non-essential entities", ModuleCategory.PERFORMANCE);
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }

   public static boolean shouldCull(Entity entity, double cameraX, double cameraY, double cameraZ) {
      EntityRenderLimiter module = active;
      if (module == null) {
         return false;
      } else {
         double limit;
         if (entity instanceof ItemEntity) {
            if (!module.items.get()) {
               return false;
            }

            limit = module.itemDistance.get();
         } else if (entity instanceof ExperienceOrb) {
            if (!module.orbs.get()) {
               return false;
            }

            limit = module.orbDistance.get();
         } else {
            if (!(entity instanceof ArmorStand stand)) {
               return false;
            }

            if (!module.armorStands.get() || stand.hasCustomName() || stand.isMarker()) {
               return false;
            }

            limit = module.armorStandDistance.get();
         }

         boolean cull = entity.distanceToSqr(cameraX, cameraY, cameraZ) > limit * limit;
         if (cull) {
            EffectProbe.hit("Entity Render Limiter");
            CULLED.incrementAndGet();
         }

         return cull;
      }
   }

   public static long culledTotal() {
      return CULLED.get();
   }
}
