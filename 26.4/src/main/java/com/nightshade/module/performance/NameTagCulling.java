package com.nightshade.module.performance;

import com.nightshade.manager.Friends;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public final class NameTagCulling extends Module {
   private static volatile NameTagCulling active;
   private final NumberSetting distance = this.add(
      new NumberSetting("Distance", "Name tags further away than this are not drawn", 24.0, 8.0, 64.0, 2.0, " blocks")
   );
   private final BooleanSetting keepPlayers = this.add(
      new BooleanSetting("Keep Players", "Always show players' names (only mobs, holograms and items are culled)", true)
   );

   public NameTagCulling() {
      super("Name Tag Culling", "Skips name tags of distant mobs and holograms for more FPS", ModuleCategory.PERFORMANCE);
      this.enabledByDefault();
   }

   @Override
   protected void onEnable() {
      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }

   public static boolean cull(Entity entity) {
      NameTagCulling m = active;
      Minecraft mc = Minecraft.getInstance();
      if (m != null && mc.player != null && entity != mc.player && (!(entity instanceof Player) || !m.keepPlayers.get() && !Friends.isFriend(entity.getName().getString()))) {
         double d = m.distance.get();
         if (entity.distanceToSqr(mc.player) > d * d) {
            EffectProbe.hit("Name Tag Culling");
            return true;
         } else {
            return false;
         }
      } else {
         return false;
      }
   }
}
