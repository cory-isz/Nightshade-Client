package com.nightshade.module.visual;

import com.nightshade.NightshadeClient;
import com.nightshade.cosmetic.Catalog;
import com.nightshade.cosmetic.Wardrobe;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.util.EffectProbe;
import java.util.Locale;
import net.minecraft.core.ClientAsset.ResourceTexture;
import net.minecraft.core.ClientAsset.Texture;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;

public final class Cosmetics extends Module {
   public static final String[] CAPES = new String[]{"None", "Nightshade", "Aurora", "Galaxy", "Crimson", "Ocean", "Mono"};
   private static volatile Cosmetics active;
   private final ModeSetting cape = this.add(new ModeSetting("Cape", "Your cape (only you see it)", "Nightshade", CAPES)).onChange(this::capeChanged);
   private String lastCape;
   private boolean fromWardrobe;
   private final BooleanSetting elytra = this.add(new BooleanSetting("Elytra Skin", "Use the cape's design on your elytra too", true));
   private final BooleanSetting share = this.add(
      new BooleanSetting("Show Mine To Others", "Let other Nightshade players see your Wardrobe cosmetics (Microsoft accounts)", true)
   );
   private final BooleanSetting others = this.add(
      new BooleanSetting("See Others' Cosmetics", "Show the Wardrobe cosmetics other Nightshade players wear", true)
   );
   private final BooleanSetting badges = this.add(
      new BooleanSetting("Show Nightshade Badges", "A small Nightshade logo next to the names of other Nightshade players", true)
   );
   private static volatile Cosmetics any;
   private final BooleanSetting override = this.add(new BooleanSetting("Replace Real Cape", "Show the Nightshade cape even if your account has a cape", true));

   public Cosmetics() {
      super("Cosmetics", "Client-side capes and elytra skins - only you see them", ModuleCategory.VISUAL);
      any = this;
      this.enabledByDefault();
   }

   @Override
   protected void onEnable() {
      if (this.lastCape == null) {
         this.lastCape = this.cape.get();
      }

      active = this;
   }

   @Override
   protected void onDisable() {
      active = null;
   }

   public static boolean shareMine() {
      return any == null || any.share.get();
   }

   public static boolean badges() {
      return any == null || any.badges.get();
   }

   public static boolean seeOthers() {
      return any == null || any.others.get();
   }

   public static Cosmetics instance() {
      return active;
   }

   public String capeName() {
      return this.cape.get();
   }

   public void setCape(String name) {
      this.fromWardrobe = true;

      try {
         this.cape.set(name);
      } finally {
         this.fromWardrobe = false;
      }

      this.lastCape = this.cape.get();
      this.markDirty();
   }

   private void capeChanged() {
      String now = this.cape.get();
      String before = this.lastCape;
      this.lastCape = now;
      if (!this.fromWardrobe && before != null && !now.equals(before) && NightshadeClient.client().isInitialized()) {
         if (now.equals("None")) {
            String worn = Wardrobe.equipped(Catalog.Category.CAPES);
            if (worn != null && worn.startsWith("classic_")) {
               Wardrobe.unequip(Catalog.Category.CAPES);
            }
         } else {
            Catalog.Item classic = Catalog.byId("classic_" + now.toLowerCase(Locale.ROOT));
            if (classic != null) {
               Wardrobe.equip(classic);
            }
         }
      }
   }

   public static Identifier capeTexture(String name) {
      return Identifier.fromNamespaceAndPath("nightshade", "textures/cape/" + name.toLowerCase(Locale.ROOT) + ".png");
   }

   @Nullable
   public static Texture cape(@Nullable Texture real) {
      Cosmetics m = active;
      if (m != null && !m.cape.is("None") && (real == null || m.override.get())) {
         EffectProbe.hit("Cosmetics");
         String name = m.cape.get().toLowerCase(Locale.ROOT);
         return new ResourceTexture(Identifier.fromNamespaceAndPath("nightshade", "cape/" + name), capeTexture(name));
      } else {
         return null;
      }
   }

   public static boolean elytraToo() {
      Cosmetics m = active;
      return m != null && m.elytra.get();
   }
}
