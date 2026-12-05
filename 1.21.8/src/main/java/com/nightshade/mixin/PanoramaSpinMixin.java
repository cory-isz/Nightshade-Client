package com.nightshade.mixin;

import com.nightshade.module.interfaces.MainMenuModule;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin({Screen.class})
public abstract class PanoramaSpinMixin {
   @ModifyArg(
      method = {"method_57728"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_766;method_3317(Lnet/minecraft/class_332;IIZ)V"
      ),
      index = 3
   )
   private boolean nightshade$still(boolean spin) {
      return spin && MainMenuModule.animateBackground();
   }
}
