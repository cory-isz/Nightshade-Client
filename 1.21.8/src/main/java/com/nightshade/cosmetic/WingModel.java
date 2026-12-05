package com.nightshade.cosmetic;

import java.util.ArrayList;
import java.util.List;

public final class WingModel {
   public static final float UNIT = 0.025F;
   public static final float UNIT_Z = 0.01875F;
   public final VoxelModel[] base;
   public final VoxelModel[] glow;
   public final int[] start;
   public final int anchorY;
   public final float size;
   public final float flap;
   public final float bend;
   public final WingModel lower;
   public final int[] cells;

   public WingModel(List<WingModel.Layer> layers, int[] hinges, int anchorY, float size, float flap, float bend, WingModel lower) {
      int w = layers.get(0).grid.w;
      int n = hinges.length + 1;
      this.start = new int[n];
      this.base = new VoxelModel[n];
      this.glow = new VoxelModel[n];
      List<Integer> all = new ArrayList<>();

      for (int s = 0; s < n; s++) {
         int x0 = s == 0 ? 0 : hinges[s - 1];
         int x1 = s == n - 1 ? w : hinges[s];
         this.start[s] = x0;
         VoxelModel.Builder bb = VoxelModel.builder();
         VoxelModel.Builder gb = VoxelModel.builder();

         for (WingModel.Layer l : layers) {
            for (int y = 0; y < l.grid.h; y++) {
               for (int x = x0; x < x1; x++) {
                  int c = l.grid.get(x, y);
                  if (c != 0) {
                     int g = l.glow == null ? 0 : l.glow.get(x, y);
                     int d = l.grid.depth(x, y) > 0 ? l.grid.depth(x, y) : l.depth;

                     for (int z = 0; z < d; z++) {
                        if (g != 0) {
                           gb.set(x - x0, y, l.z + z, g);
                        } else {
                           bb.set(x - x0, y, l.z + z, c);
                        }

                        all.add(x);
                        all.add(y);
                        all.add(l.z + z);
                        all.add(g != 0 ? g : c);
                     }
                  }
               }
            }
         }

         this.base[s] = bb.build();
         this.glow[s] = gb.build();
      }

      this.cells = all.stream().mapToInt(Integer::intValue).toArray();
      this.anchorY = anchorY;
      this.size = size;
      this.flap = flap;
      this.bend = bend;
      this.lower = lower;
   }

   public static final class Layer {
      final VoxelModel.Grid grid;
      final VoxelModel.Grid glow;
      final int z;
      final int depth;

      public Layer(VoxelModel.Grid grid, VoxelModel.Grid glow, int z, int depth) {
         this.grid = grid;
         this.glow = glow;
         this.z = z;
         this.depth = depth;
      }
   }
}
