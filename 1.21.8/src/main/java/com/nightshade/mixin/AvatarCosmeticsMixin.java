package com.nightshade.mixin;

import com.nightshade.account.LocalSkin;
import com.nightshade.cosmetic.Catalog;
import com.nightshade.cosmetic.CosmeticLayer;
import com.nightshade.cosmetic.Wardrobe;
import com.nightshade.module.visual.Cosmetics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({PlayerRenderer.class})
public abstract class AvatarCosmeticsMixin {
   @Inject(
      method = {"method_62604(Lnet/minecraft/class_742;Lnet/minecraft/class_10055;F)V"},
      at = {@At("TAIL")}
   )
   private void nightshade$cosmetics(AbstractClientPlayer avatar, PlayerRenderState state, float partialTick, CallbackInfo ci) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && state.id == mc.player.getId() && state.skin != null) {
         state.skin = LocalSkin.apply(state.skin);
         if (CosmeticLayer.applies(state)) {
            String worn = Wardrobe.equipped(Catalog.Category.CAPES);
            if (worn != null && worn.startsWith("cape_")) {
               state.showCape = false;
               return;
            }
         }

         ResourceLocation cape = Cosmetics.cape(state.skin.capeTexture());
         if (cape != null) {
            PlayerSkin skin = state.skin;
            state.skin = new PlayerSkin(
               skin.texture(), skin.textureUrl(), cape, Cosmetics.elytraToo() ? cape : skin.elytraTexture(), skin.model(), skin.secure()
            );
            state.showCape = true;
         }
      }
   }
}
