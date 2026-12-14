package com.nightshade.module.pvp;

import com.nightshade.cosmetic.PetMood;
import com.nightshade.event.events.HitLandedEvent;
import com.nightshade.event.events.TickEvent;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.util.EffectProbe;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class KillEffects extends Module {
   private final ModeSetting effect = this.add(
      new ModeSetting("Effect", "What plays where your target dies", "Lightning", "Lightning", "Flames", "Hearts", "Souls", "Explosion")
   );
   private final BooleanSetting sound = this.add(new BooleanSetting("Sound", "Play a sound with the effect", true));
   private final BooleanSetting playersOnly = this.add(new BooleanSetting("Players Only", "Only for player kills", false));
   private final Map<LivingEntity, Integer> recentHits = new IdentityHashMap<>();
   private int played;
   private static int fakeId = -1000000;

   public KillEffects() {
      super("Kill Effects", "Lightning, flames or particles where your target dies (only you see it)", ModuleCategory.PVP);
      this.listen(HitLandedEvent.class, event -> {
         if (!this.playersOnly.get() || event.target() instanceof Player) {
            this.recentHits.put(event.target(), 60);
         }
      });
      this.listen(TickEvent.Post.class, event -> this.tick());
   }

   private void tick() {
      if (mc.level == null) {
         this.recentHits.clear();
      } else {
         this.recentHits.entrySet().removeIf(e -> {
            LivingEntity target = e.getKey();
            if (target.isDeadOrDying()) {
               this.play(target);
               return true;
            } else {
               int left = e.getValue() - 1;
               e.setValue(left);
               return left <= 0 || target.isRemoved();
            }
         });
      }
   }

   private void play(LivingEntity target) {
      double x = target.getX();
      double y = target.getY();
      double z = target.getZ();
      String var8 = this.effect.get();
      switch (var8) {
         case "Lightning":
            LightningBolt bolt = new LightningBolt(EntityTypes.LIGHTNING_BOLT, mc.level);
            bolt.setVisualOnly(true);
            bolt.setId(fakeId--);
            if (fakeId < -2000000000) {
               fakeId = -1000000;
            }

            bolt.setPos(x, y, z);
            mc.level.addEntity(bolt);
            if (this.sound.get()) {
               mc.level.playLocalSound(x, y, z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 0.6F, 1.2F, false);
            }
            break;
         case "Flames":
            this.burst(ParticleTypes.FLAME, target, 40, 0.08);
            break;
         case "Hearts":
            this.burst(ParticleTypes.HEART, target, 14, 0.3);
            break;
         case "Souls":
            this.burst(ParticleTypes.SOUL_FIRE_FLAME, target, 40, 0.06);
            break;
         default:
            this.burst(ParticleTypes.EXPLOSION, target, 6, 0.4);
      }

      if (this.sound.get() && !this.effect.get().equals("Lightning")) {
         mc.level.playLocalSound(x, y, z, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.6F, 1.4F, false);
      }

      this.played++;
      EffectProbe.hit("Kill Effects");
      PetMood.cheer();
      PetMood.cheer();
   }

   private void burst(ParticleOptions particle, LivingEntity target, int count, double speed) {
      for (int i = 0; i < count; i++) {
         double ox = (Math.random() - 0.5) * target.getBbWidth();
         double oy = Math.random() * target.getBbHeight();
         double oz = (Math.random() - 0.5) * target.getBbWidth();
         mc.level
            .addParticle(
               particle,
               target.getX() + ox,
               target.getY() + oy,
               target.getZ() + oz,
               (Math.random() - 0.5) * speed,
               Math.random() * speed,
               (Math.random() - 0.5) * speed
            );
      }
   }

   public int playedForTest() {
      return this.played;
   }
}
