package com.nightshade.mixin;

import com.nightshade.render.Theme;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FontDescription.Resource;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin({Font.class})
public abstract class FontUniversalMixin {
   private static final FontDescription NIGHTSHADE$INTER = new Resource(Identifier.fromNamespaceAndPath("nightshade", "inter"));
   private static final FontDescription NIGHTSHADE$POPPINS = new Resource(Identifier.fromNamespaceAndPath("nightshade", "poppins"));
   private static final FontDescription NIGHTSHADE$RUBIK = new Resource(Identifier.fromNamespaceAndPath("nightshade", "rubik"));

   @ModifyVariable(
      method = {"getGlyphSource"},
      at = {@At("HEAD")},
      argsOnly = true
   )
   private FontDescription nightshade$universal(FontDescription description) {
      if (Theme.universalFont() && FontDescription.DEFAULT.equals(description)) {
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
