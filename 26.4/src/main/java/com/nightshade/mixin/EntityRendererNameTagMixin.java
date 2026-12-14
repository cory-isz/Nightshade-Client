package com.nightshade.mixin;

import com.nightshade.cosmetic.Badges;
import com.nightshade.module.performance.NameTagCulling;
import com.nightshade.module.pvp.HealthTags;
import com.nightshade.module.utility.NickHider;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({EntityRenderer.class})
public abstract class EntityRendererNameTagMixin {
   @Inject(
      method = {"extractRenderState(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/client/renderer/entity/state/EntityRenderState;F)V"},
      at = {@At("TAIL")}
   )
   private void nightshade$healthTag(Entity entity, EntityRenderState state, float partialTick, CallbackInfo ci) {
      if (state.nameTag != null && NameTagCulling.cull(entity)) {
         state.nameTag = null;
      } else {
         if (state.nameTag != null && entity == Minecraft.getInstance().player) {
            state.nameTag = NickHider.nametag(state.nameTag);
         }

         if (state.nameTag != null && entity instanceof LivingEntity living) {
            state.nameTag = HealthTags.decorate(living, state.nameTag);
         }

         if (state.nameTag != null && entity instanceof Player) {
            state.nameTag = Badges.decorate(entity.getUUID(), state.nameTag);
         }
      }
   }
}
