package com.nightshade.map;

import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.MapColor.Brightness;

public final class MapSampler {
   private final MutableBlockPos pos = new MutableBlockPos();

   public int height(Level level, int x, int z, int caveTop) {
      if (!level.hasChunk(x >> 4, z >> 4)) {
         return Integer.MIN_VALUE;
      } else if (caveTop != Integer.MIN_VALUE) {
         int bottom = Math.max(level.getMinY(), caveTop - 48);
         boolean air = false;

         for (int y = caveTop; y >= bottom; y--) {
            this.pos.set(x, y, z);
            boolean empty = level.getBlockState(this.pos).isAir();
            if (!empty && air) {
               return y;
            }

            air |= empty;
         }

         return Integer.MIN_VALUE;
      } else {
         return level.getHeight(Types.WORLD_SURFACE, x, z) - 1;
      }
   }

   public int color(Level level, int x, int z, int y, int northHeight) {
      if (y == Integer.MIN_VALUE) {
         return 0;
      } else {
         this.pos.set(x, y, z);
         BlockState state = level.getBlockState(this.pos);
         FluidState fluid = state.getFluidState();
         MapColor color = state.getMapColor(level, this.pos);
         if (!fluid.isEmpty() && color == MapColor.WATER) {
            int depth = 0;

            for (int d = 1; d <= 12; d++) {
               this.pos.set(x, y - d, z);
               if (level.getBlockState(this.pos).getFluidState().isEmpty()) {
                  break;
               }

               depth++;
            }

            Brightness b = depth > 8 ? Brightness.LOW : (depth > 3 ? Brightness.NORMAL : Brightness.HIGH);
            return MapColor.WATER.calculateARGBColor(b);
         } else {
            if (color == MapColor.NONE) {
               this.pos.set(x, y - 1, z);
               BlockState below = level.getBlockState(this.pos);
               color = below.getMapColor(level, this.pos);
               if (color == MapColor.NONE) {
                  return -15724524;
               }
            }

            Brightness brightness = Brightness.NORMAL;
            if (northHeight != Integer.MIN_VALUE) {
               brightness = y > northHeight ? Brightness.HIGH : (y < northHeight ? Brightness.LOW : Brightness.NORMAL);
            }

            return color.calculateARGBColor(brightness);
         }
      }
   }
}
