package com.nightshade.module.hud;

import net.minecraft.server.packs.repository.Pack;

public final class PackDisplayHud extends SimpleTextHud {
   public PackDisplayHud() {
      super("Pack Display", "Shows your active resource pack", "Pack ", 0.0, 0.66);
   }

   @Override
   public boolean shouldRender() {
      return true;
   }

   @Override
   protected void refresh() {
      Pack top = null;
      int extra = 0;

      for (Pack pack : mc.getResourcePackRepository().getSelectedPacks()) {
         String id = pack.getId();
         if (id.startsWith("file/") || id.equals("server") || id.equals("world")) {
            if (top != null) {
               extra++;
            }

            top = pack;
         }
      }

      this.value = top == null ? "Default" : top.getTitle().getString().replaceAll("§.", "") + (extra > 0 ? "  +" + extra : "");
   }
}
