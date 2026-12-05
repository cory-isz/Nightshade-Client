package com.nightshade.mixin;

import com.nightshade.render.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin({Font.class})
public abstract class FontUniversalMixin {
   private static final ResourceLocation NIGHTSHADE$INTER = ResourceLocation.fromNamespaceAndPath("nightshade", "inter");
   private static final ResourceLocation NIGHTSHADE$POPPINS = ResourceLocation.fromNamespaceAndPath("nightshade", "poppins");
   private static final ResourceLocation NIGHTSHADE$RUBIK = ResourceLocation.fromNamespaceAndPath("nightshade", "rubik");

   @ModifyVariable(
      method = {"method_27526"},
      at = @At("HEAD"),
      argsOnly = true
   )
   private ResourceLocation nightshade$universal(ResourceLocation description) {
      if (Theme.universalFont() && Style.DEFAULT_FONT.equals(description)) {
         String var2 = Theme.font();

         return switch (var2) {
            case "Inter" -> NIGHTSHADE$INTER;
            case "Poppins" -> NIGHTSHADE$POPPINS;
            case "Rounded" -> NIGHTSHADE$RUBIK;
            default -> description;
         };
      } else {
         return description;
      }
   }
}
