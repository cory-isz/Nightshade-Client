package com.nightshade.mixin;

import com.nightshade.cosmetic.Emotes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({PlayerModel.class})
public abstract class PlayerModelEmoteMixin {
   @Inject(
      method = {"method_62110(Lnet/minecraft/class_10055;)V"},
      at = {@At("TAIL")}
   )
   private void nightshade$emote(PlayerRenderState state, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (Emotes.playing() && mc.player != null && state.id == mc.player.getId() && state.id != -735412) {
         HumanoidModel<?> m = (HumanoidModel<?>)(Object)(Object)(Object)(Object)(Object)(Object)(Object)this;
         Emotes.apply(m.head, m.body, m.rightArm, m.leftArm, m.rightLeg, m.leftLeg);
      }
   }
}
