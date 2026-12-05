package com.nightshade.render;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class MultiBlockShapes {
   private MultiBlockShapes() {
   }

   public static BlockPos otherHalf(BlockState state, BlockPos pos) {
      if (state.getBlock() instanceof ChestBlock && state.hasProperty(ChestBlock.TYPE) && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
         return pos.relative(ChestBlock.getConnectedDirection(state));
      } else if (state.getBlock() instanceof BedBlock && state.hasProperty(BedBlock.PART) && state.hasProperty(BedBlock.FACING)) {
         Direction facing = (Direction)state.getValue(BedBlock.FACING);
         return pos.relative(state.getValue(BedBlock.PART) == BedPart.FOOT ? facing : facing.getOpposite());
      } else if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
         return state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
      } else {
         return null;
      }
   }

   public static VoxelShape whole(BlockGetter level, BlockPos pos, VoxelShape shape, boolean fullBlock) {
      if (level != null && pos != null && shape != null) {
         BlockState state = level.getBlockState(pos);
         BlockPos other = otherHalf(state, pos);
         if (other == null) {
            return shape;
         } else {
            BlockState otherState = level.getBlockState(other);
            if (otherState.getBlock() != state.getBlock()) {
               return shape;
            } else {
               Entity camera = Minecraft.getInstance().getCameraEntity();
               CollisionContext context = camera == null ? CollisionContext.empty() : CollisionContext.of(camera);
               VoxelShape otherShape = fullBlock ? Shapes.block() : otherState.getShape(level, other, context);
               return otherShape.isEmpty()
                  ? shape
                  : Shapes.or(shape, otherShape.move(other.getX() - pos.getX(), other.getY() - pos.getY(), other.getZ() - pos.getZ()));
            }
         }
      } else {
         return shape;
      }
   }
}
