package com.nightshade.cosmetic;

import com.nightshade.module.visual.Cosmetics;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.FontDescription.Resource;
import net.minecraft.resources.Identifier;

public final class Badges {
   public static final String GLYPH = "\ue10a";
   private static final FontDescription FONT = new Resource(Identifier.fromNamespaceAndPath("nightshade", "badge"));

   private Badges() {
   }

   public static Component decorate(UUID player, Component name) {
      if (name != null && player != null && Cosmetics.badges() && CloudSync.isUser(player)) {
         return (Component)(name.getString().startsWith("\ue10a") ? name : Component.empty().append(icon()).append(Component.literal(" ")).append(name));
      } else {
         return name;
      }
   }

   public static Component icon() {
      return Component.literal("\ue10a").withStyle(s -> s.withFont(FONT).withColor(16777215));
   }
}
