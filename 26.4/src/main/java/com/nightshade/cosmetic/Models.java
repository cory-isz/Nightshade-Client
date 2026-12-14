package com.nightshade.cosmetic;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Models {
   private static final Map<String, Object> CACHE = new HashMap<>();

   private Models() {
   }

   public static WingModel wing(String id) {
      WingModel r = RemoteContent.wing(id);
      return r != null ? r : (WingModel)CACHE.computeIfAbsent("wing_" + id, k -> WingDesigns.build(id));
   }

   public static Designs.Cape cape(String id) {
      Designs.Cape r = RemoteContent.cape(id);
      return r != null ? r : (Designs.Cape)CACHE.computeIfAbsent(id, k -> Designs.cape(id.substring("cape_".length()).replace("moon", "moon")));
   }

   public static Hats.Hat hat(String id) {
      Hats.Hat r = RemoteContent.hat(id);
      return r != null ? r : (Hats.Hat)CACHE.computeIfAbsent("hat_" + id, k -> Hats.build(id));
   }

   public static Companions.Companion companion(String id) {
      Companions.Companion r = RemoteContent.companion(id);
      return r != null ? r : (Companions.Companion)CACHE.computeIfAbsent("pet_" + id, k -> Companions.build(id));
   }

   public static VoxelModel speck(int color) {
      return (VoxelModel)CACHE.computeIfAbsent("speck" + color, k -> Designs.speck(color));
   }

   public static List<int[]> voxels(Catalog.Item item) {
      List<int[]> out = new ArrayList<>();
      switch (item.category) {
         case WINGS:
            WingModel w = wing(item.id);
            int[] c = w.cells;

            for (int i = 0; i < c.length; i += 4) {
               out.add(new int[]{c[i], c[i + 1], c[i + 2], c[i + 3]});
               out.add(new int[]{-c[i] - 4, c[i + 1], c[i + 2], c[i + 3]});
            }
            break;
         case CAPES:
            if (item.classicCape != null) {
               return null;
            }

            add(out, cape(item.id).model);
            add(out, cape(item.id).glow);
            break;
         case HATS:
            for (Hats.Part p : hat(item.id).parts) {
               add(out, p.model);
            }
            break;
         case COMPANIONS:
            for (Companions.Part p : companion(item.id).parts) {
               add(out, p.model);
            }
            break;
         default:
            return null;
      }

      return out;
   }

   private static void add(List<int[]> out, VoxelModel m) {
      if (m != null) {
         for (int i = 0; i < m.cells.length; i += 4) {
            out.add(new int[]{m.cells[i], m.cells[i + 1], m.cells[i + 2], m.cells[i + 3]});
         }
      }
   }
}
