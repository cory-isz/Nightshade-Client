package com.nightshade.gui.menu;

import com.mojang.blaze3d.platform.NativeImage;
import com.nightshade.NightshadeClient;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.map.MapSampler;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.waypoint.Waypoint;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import com.nightshade.render.DynamicTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;

public final class WorldMapScreen extends NsMenuScreen {
   private static final int TEX = 256;
   private static final int[] ZOOMS = new int[]{1, 2, 4, 8};
   private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("nightshade", "world_map");
   private final MapSampler sampler = new MapSampler();
   private DynamicTexture texture;
   private int zoomIndex = 1;
   private double centerX;
   private double centerZ;
   private int sampledCX = Integer.MIN_VALUE;
   private int sampledCZ;
   private int sampledStep;
   private int row = 256;
   private final int[] heights = new int[256];
   private boolean dragging;
   private int mapX1;
   private int mapY1;
   private int mapSize;
   private final NsButton done = new NsButton("Done", NsButton.Style.PRIMARY, this::onClose);
   private final NsButton recenter = new NsButton("Center on me", NsButton.Style.SECONDARY, this::recenter);

   public WorldMapScreen() {
      super(Component.literal("World Map"));
      this.recenter();
   }

   private void recenter() {
      if (this.minecraft != null && this.minecraft.player != null) {
         this.centerX = this.minecraft.player.getX();
         this.centerZ = this.minecraft.player.getZ();
      } else if (Minecraft.getInstance().player != null) {
         this.centerX = Minecraft.getInstance().player.getX();
         this.centerZ = Minecraft.getInstance().player.getZ();
      }
   }

   private int step() {
      return ZOOMS[this.zoomIndex];
   }

   private void restartIfMoved() {
      int cx = (int)Math.floor(this.centerX);
      int cz = (int)Math.floor(this.centerZ);
      if (cx != this.sampledCX || cz != this.sampledCZ || this.step() != this.sampledStep) {
         this.sampledCX = cx;
         this.sampledCZ = cz;
         this.sampledStep = this.step();
         this.row = 0;
         if (this.texture != null && this.texture.getPixels() != null) {
            this.texture.getPixels().fillRect(0, 0, 256, 256, -15396322);
         }
      }
   }

   private void sampleRows(int count) {
      Level level = this.minecraft.level;
      if (level != null && this.texture != null && this.row < 256) {
         NativeImage image = this.texture.getPixels();
         int s = this.sampledStep;
         int originX = this.sampledCX - 128 * s;
         int originZ = this.sampledCZ - 128 * s;
         int caveTop = level.dimensionType().hasCeiling() && this.minecraft.player != null ? this.minecraft.player.getBlockY() + 1 : Integer.MIN_VALUE;
         if (this.row == 0) {
            for (int gx = 0; gx < 256; gx++) {
               this.heights[gx] = this.sampler.height(level, originX + gx * s, originZ - s, caveTop);
            }
         }

         for (int n = 0; n < count && this.row < 256; this.row++) {
            int z = originZ + this.row * s;

            for (int gx = 0; gx < 256; gx++) {
               int x = originX + gx * s;
               int h = this.sampler.height(level, x, z, caveTop);
               int color = this.sampler.color(level, x, z, h, this.heights[gx]);
               this.heights[gx] = h;
               image.setPixel(gx, this.row, color == 0 ? -15396322 : color);
            }

            n++;
         }

         this.texture.upload();
      }
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      if (this.texture == null) {
         this.texture = new DynamicTexture(() -> "nightshade world map", new NativeImage(256, 256, true));
         this.texture.getPixels().fillRect(0, 0, 256, 256, -15396322);
         com.nightshade.render.DynamicTexture.register(TEXTURE, this.texture);
      }

      if (!this.dragging) {
         this.restartIfMoved();
      }

      this.sampleRows(16);
      this.mapSize = Math.min(this.width - 40, this.height - 70);
      this.mapX1 = (this.width - this.mapSize) / 2;
      this.mapY1 = 30;
      RenderUtil.rect(ctx, this.mapX1 - 2, this.mapY1 - 2, this.mapX1 + this.mapSize + 2, this.mapY1 + this.mapSize + 2, -16777216);
      RenderUtil.roundedOutline(
         ctx, this.mapX1 - 3, this.mapY1 - 3, this.mapX1 + this.mapSize + 3, this.mapY1 + this.mapSize + 3, 3, ColorUtil.withAlpha(Theme.accent(), 160)
      );
      double shiftX = (this.sampledCX - this.centerX) / this.sampledStep * this.mapSize / 256.0;
      double shiftZ = (this.sampledCZ - this.centerZ) / this.sampledStep * this.mapSize / 256.0;
      ctx.enableScissor(this.mapX1, this.mapY1, this.mapX1 + this.mapSize, this.mapY1 + this.mapSize);
      ctx.blit(
         GuiPipeline.TEXTURED, TEXTURE, this.mapX1 + (int)shiftX, this.mapY1 + (int)shiftZ, 0.0F, 0.0F, this.mapSize, this.mapSize, 256, 256, 256, 256
      );
      float perBlock = (float)this.mapSize / (256 * this.step());
      float cx = this.mapX1 + this.mapSize / 2.0F;
      float cy = this.mapY1 + this.mapSize / 2.0F;
      List<int[]> labels = new ArrayList<>();

      for (Waypoint w : NightshadeClient.client().waypoints().inDimension()) {
         int x = Math.round(cx + (float)(w.x() + 0.5 - this.centerX) * perBlock);
         int y = Math.round(cy + (float)(w.z() + 0.5 - this.centerZ) * perBlock);
         RenderUtil.rect(ctx, x - 3, y - 3, x + 4, y + 4, -16777216);
         RenderUtil.rect(ctx, x - 2, y - 2, x + 3, y + 3, 0xFF000000 | w.color());
         int[] box = new int[]{x + 6, y - 4, x + 6 + Fonts.width(w.name()), y - 4 + Fonts.height()};
         boolean clash = false;

         for (int[] o : labels) {
            clash |= box[0] < o[2] && o[0] < box[2] && box[1] < o[3] && o[1] < box[3];
         }

         if (!clash) {
            labels.add(box);
            Fonts.draw(ctx, w.name(), x + 6, y - 4, -1, true);
         }
      }

      if (this.minecraft.player != null) {
         int x = Math.round(cx + (float)(this.minecraft.player.getX() - this.centerX) * perBlock);
         int y = Math.round(cy + (float)(this.minecraft.player.getZ() - this.centerZ) * perBlock);
         ctx.pose().pushMatrix();
         ctx.pose().translate(x, y);
         ctx.pose().rotate((float)Math.toRadians(this.minecraft.player.getYRot() + 180.0F));

         for (int r = 0; r < 7; r++) {
            int half = r / 2 + 1;
            RenderUtil.rect(ctx, -half - 1, r - 4 - 1, half + 1, r - 4 + 1, -16777216);
         }

         for (int r = 0; r < 7; r++) {
            int half = r / 2;
            RenderUtil.rect(ctx, -half, r - 4, half + 1, r - 3, Theme.accentLight());
         }

         ctx.pose().popMatrix();
      }

      ctx.disableScissor();
      Fonts.draw(ctx, "World Map", this.mapX1, 12, -1906960, false);
      String help = "Drag to move  |  Scroll to zoom (" + this.step() + " block" + (this.step() == 1 ? "" : "s") + "/px)  |  Right click: waypoint";
      Fonts.draw(ctx, Fonts.trim(help, this.mapSize - Fonts.width("World Map") - 12), this.mapX1 + Fonts.width("World Map") + 12, 12, Theme.TEXT_DIM, false);
      if (RenderUtil.isHovered(mouseX, mouseY, this.mapX1, this.mapY1, this.mapX1 + this.mapSize, this.mapY1 + this.mapSize)) {
         int bx = (int)Math.floor(this.centerX + (mouseX - cx) / perBlock);
         int bz = (int)Math.floor(this.centerZ + (mouseY - cy) / perBlock);
         String where = "X " + bx + "  Z " + bz;
         if (Fonts.width(where) + 8 <= this.mapSize - 172) {
            Fonts.draw(ctx, where, this.mapX1, this.mapY1 + this.mapSize + 8, Theme.TEXT_MUTED, false);
         } else {
            RenderUtil.rect(
               ctx,
               this.mapX1 + 2,
               this.mapY1 + this.mapSize - Fonts.height() - 6,
               this.mapX1 + Fonts.width(where) + 8,
               this.mapY1 + this.mapSize - 2,
               -1342177280
            );
            Fonts.draw(ctx, where, this.mapX1 + 5, this.mapY1 + this.mapSize - Fonts.height() - 3, -1906960, false);
         }
      }

      int by = this.mapY1 + this.mapSize + 5;
      this.done.render(ctx, this.mapX1 + this.mapSize - 70, by, 70, 16, mouseX, mouseY);
      this.recenter.render(ctx, this.mapX1 + this.mapSize - 70 - 6 - 96, by, 96, 16, mouseX, mouseY);
      Notifications.renderIfEnabled(ctx);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (!this.done.click(mouseX, mouseY, button) && !this.recenter.click(mouseX, mouseY, button)) {
         if (!RenderUtil.isHovered(mouseX, mouseY, this.mapX1, this.mapY1, this.mapX1 + this.mapSize, this.mapY1 + this.mapSize)) {
            return false;
         } else if (button == 0) {
            this.dragging = true;
            return true;
         } else if (button == 1 && this.minecraft.level != null) {
            float perBlock = (float)this.mapSize / (256 * this.step());
            int bx = (int)Math.floor(this.centerX + (mouseX - (this.mapX1 + this.mapSize / 2.0F)) / perBlock);
            int bz = (int)Math.floor(this.centerZ + (mouseY - (this.mapY1 + this.mapSize / 2.0F)) / perBlock);
            int caveTop = this.minecraft.level.dimensionType().hasCeiling() && this.minecraft.player != null
               ? this.minecraft.player.getBlockY() + 1
               : Integer.MIN_VALUE;
            int y = this.sampler.height(this.minecraft.level, bx, bz, caveTop);
            Waypoint w = NightshadeClient.client().waypoints().addAt(null, bx, y == Integer.MIN_VALUE ? 64 : y + 1, bz);
            if (w != null) {
               NightshadeClient.client().notifications().success("Waypoints", w.name() + " added at " + bx + ", " + bz);
            }

            return true;
         } else {
            return false;
         }
      } else {
         return true;
      }
   }

   @Override
   protected boolean onMouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
      if (this.dragging) {
         float perBlock = (float)this.mapSize / (256 * this.step());
         this.centerX -= deltaX / perBlock;
         this.centerZ -= deltaY / perBlock;
         return true;
      } else {
         return false;
      }
   }

   @Override
   protected boolean onMouseReleased(double mouseX, double mouseY, int button) {
      if (this.dragging) {
         this.dragging = false;
         return true;
      } else {
         return false;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      int next = Math.max(0, Math.min(ZOOMS.length - 1, this.zoomIndex + (verticalAmount < 0.0 ? 1 : (verticalAmount > 0.0 ? -1 : 0))));
      this.zoomIndex = next;
      return true;
   }

   public boolean isPauseScreen() {
      return false;
   }

   public int sampledRowsForTest() {
      return this.row;
   }

   @Override
   public void removed() {
      if (this.texture != null) {
         com.nightshade.render.DynamicTexture.release(TEXTURE);
         this.texture = null;
      }

      super.removed();
   }

   public void onClose() {
      this.minecraft.gui.setScreen(null);
   }
}
