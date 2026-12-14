package com.nightshade.module.pvp;

import com.nightshade.event.events.HitLandedEvent;
import com.nightshade.event.events.TickEvent;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;
import com.nightshade.util.Sounds;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class HitSounds extends Module {
   private final ModeSetting sound = this.add(new ModeSetting("Hit Sound", "Sound for a landed hit", "Ding", Sounds.NAMES));
   private final NumberSetting volume = this.add(new NumberSetting("Volume", "Hit sound volume", 0.6, 0.05, 1.0, 0.05));
   private final NumberSetting pitch = this.add(new NumberSetting("Pitch", "Hit sound pitch", 1.2, 0.5, 2.0, 0.05));
   private final BooleanSetting playersOnly = this.add(new BooleanSetting("Players Only", "Only play for hits on players", false));
   private final BooleanSetting killSound = this.add(new BooleanSetting("Kill Sound", "Play a sound when your target dies", true));
   private final ModeSetting killType = this.add(new ModeSetting("Kill Sound Type", "Sound when the target dies", "Level Up", Sounds.NAMES))
      .visibleWhen(this.killSound::get);
   private LivingEntity lastHit;
   private int killWindow;
   private int hits;

   public HitSounds() {
      super("Hit Sounds", "Plays a sound when your hits land", ModuleCategory.PVP);
      this.listen(HitLandedEvent.class, event -> {
         LivingEntity target = event.target();
         if (!this.playersOnly.get() || target instanceof Player) {
            Sounds.play(this.sound.get(), this.volume.get().floatValue(), this.pitch.get().floatValue());
            this.hits++;
            EffectProbe.hit("Hit Sounds");
            this.lastHit = target;
            this.killWindow = 30;
         }
      });
      this.listen(TickEvent.Post.class, event -> this.tick());
   }

   private void tick() {
      if (this.lastHit != null) {
         if (!this.killSound.get() || !this.lastHit.isDeadOrDying() && !(this.lastHit.getHealth() <= 0.0F)) {
            if (--this.killWindow <= 0) {
               this.lastHit = null;
            }
         } else {
            Sounds.play(this.killType.get(), this.volume.get().floatValue(), 1.0F);
            this.lastHit = null;
         }
      }
   }

   public int hitsPlayed() {
      return this.hits;
   }

   @Override
   protected void onDisable() {
      this.lastHit = null;
   }
}
