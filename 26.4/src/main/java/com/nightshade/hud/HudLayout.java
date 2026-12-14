package com.nightshade.hud;

import com.nightshade.module.HudModule;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class HudLayout {
   private static final int GAP = 3;
   private static final int MARGIN = 2;

   private HudLayout() {
   }

   public static void apply(List<HudModule> modules, int screenW, int screenH) {
      List<List<HudModule>> columns = List.of(new ArrayList<>(), new ArrayList<>(), new ArrayList<>());

      for (HudModule module : modules) {
         module.clearLayout();
         if (!module.hasCustomPosition()) {
            double x = module.defaultX();
            columns.get(x < 0.34 ? 0 : (x > 0.66 ? 2 : 1)).add(module);
         }
      }

      for (int i = 0; i < columns.size(); i++) {
         layoutColumn(columns.get(i), screenW, screenH, i);
      }
   }

   private static void layoutColumn(List<HudModule> column, int screenW, int screenH, int side) {
      if (!column.isEmpty()) {
         column.sort(Comparator.comparingDouble(HudModule::defaultY));
         int hotbarX1 = screenW / 2 - 122;
         int hotbarX2 = screenW / 2 + 122;
         int offset = 0;
         int subWidth = 0;
         int cursorY = 2;
         boolean subEmpty = true;

         for (HudModule m : column) {
            int w = m.getScaledWidth();
            int h = m.getScaledHeight();
            int naturalX = (int)Math.round(m.defaultX() * Math.max(0, screenW - w));
            int naturalY = (int)Math.round(m.defaultY() * Math.max(0, screenH - h));

            for (int attempt = 0; attempt < 4; attempt++) {
               int x = side == 2 ? naturalX - offset : naturalX + offset;
               x = Math.max(0, Math.min(x, screenW - w));
               boolean overHotbar = x < hotbarX2 && x + w > hotbarX1;
               int limit = screenH - (overHotbar ? 44 : 2);
               int y = subEmpty ? naturalY : Math.max(naturalY, cursorY);
               if (y + h <= limit || subEmpty && attempt == 3) {
                  y = Math.max(0, Math.min(y, limit - h));
                  m.setLayoutPosition(x, y);
                  cursorY = y + h + 3;
                  subWidth = Math.max(subWidth, w);
                  subEmpty = false;
                  break;
               }

               offset += subWidth + 3;
               subWidth = 0;
               cursorY = 2;
               subEmpty = false;
               naturalY = 2;
               if (attempt == 3) {
                  m.setLayoutPosition(x, Math.max(0, limit - h));
               }
            }
         }
      }
   }
}
