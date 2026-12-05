package com.nightshade.mixin;

import com.nightshade.cosmetic.Badges;
import com.nightshade.module.utility.NickHider;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({PlayerTabOverlay.class})
public abstract class TabListNickMixin {
   @Inject(
      method = {"getNameForDisplay"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void nightshade$nick(PlayerInfo info, CallbackInfoReturnable<Component> cir) {
      cir.setReturnValue(Badges.decorate(info.getProfile().id(), NickHider.tab((Component)cir.getReturnValue())));
   }
}
