package com.nightshade.mixin;

import com.nightshade.account.LocalSkin;
import com.nightshade.cosmetic.Catalog;
import com.nightshade.cosmetic.CosmeticLayer;
import com.nightshade.cosmetic.Wardrobe;
import com.nightshade.module.visual.Cosmetics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.core.ClientAsset.Texture;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({AvatarRenderer.class})
public abstract class AvatarCosmeticsMixin {
   @Inject(
      method = {"extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V"},
      at = {@At("TAIL")}
   )
   private void nightshade$cosmetics(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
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

         Texture cape = Cosmetics.cape(state.skin.cape());
         if (cape != null) {
            PlayerSkin skin = state.skin;
            state.skin = new PlayerSkin(skin.body(), cape, Cosmetics.elytraToo() ? cape : skin.elytra(), skin.model(), skin.secure());
            state.showCape = true;
         }
      }
   }
}
