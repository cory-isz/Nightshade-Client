package com.nightshade.module.visual;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nightshade.event.events.BlockOutlineEvent;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.render.MultiBlockShapes;
import com.nightshade.render.WorldRenderUtil;
import com.nightshade.util.EffectProbe;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ShapeRenderer;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BlockOutline extends Module {
   private final ColorSetting color = this.add(new ColorSetting("Color", "Outline colour", -4745985));
   private final NumberSetting width = this.add(new NumberSetting("Width", "Outline thickness", 2.5, 1.0, 8.0, 0.5));
   private final ModeSetting shape = this.add(new ModeSetting("Shape", "Which block shape to outline", "Outline", "Outline", "Full Block"));
   private final BooleanSetting wholeObject = this.add(
      new BooleanSetting("Whole Object", "Outline double chests, beds, doors and tall plants as one object", true)
   );
   private final BooleanSetting throughWalls = this.add(new BooleanSetting("Through Walls", "Keep the outline visible behind other blocks", false));

   public BlockOutline() {
      super("Block Outline", "Custom colour and thickness for the block you look at", ModuleCategory.VISUAL);
      this.listen(BlockOutlineEvent.class, this::render);
   }

   private void render(BlockOutlineEvent event) {
      BlockOutlineRenderState outline = event.outline();
      if (outline != null && mc.gameRenderer != null) {
         PoseStack matrices = event.context().poseStack();
         MultiBufferSource consumers = event.context().bufferSource();
         if (matrices != null && consumers != null) {
            VoxelShape voxel = this.shape.is("Full Block") ? Shapes.block() : outline.shape();
            if (this.wholeObject.get()) {
               voxel = MultiBlockShapes.whole(mc.level, outline.pos(), voxel, this.shape.is("Full Block"));
            }

            if (voxel != null && !voxel.isEmpty()) {
               Vec3 camera = mc.gameRenderer.getMainCamera().position();
               BlockPos pos = outline.pos();
               RenderType layer = this.throughWalls.get() ? WorldRenderUtil.throughWallsLines() : RenderTypes.lines();
               ShapeRenderer.renderShape(
                  matrices,
                  consumers.getBuffer(layer),
                  voxel,
                  pos.getX() - camera.x,
                  pos.getY() - camera.y,
                  pos.getZ() - camera.z,
                  this.color.argb(),
                  this.width.floatValue()
               );
               if (consumers instanceof BufferSource immediate) {
                  immediate.endBatch(layer);
               }

               EffectProbe.hit("Block Outline");
               event.cancel();
            }
         }
      }
   }
}
