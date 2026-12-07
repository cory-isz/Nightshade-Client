package com.nightshade.module.hud;

import com.mojang.blaze3d.platform.NativeImage;
import com.nightshade.NightshadeClient;
import com.nightshade.event.events.TickEvent;
import com.nightshade.map.MapSampler;
import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.EffectProbe;
import com.nightshade.waypoint.Waypoint;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public final class MinimapHud extends HudModule {
   private static final int OUT = 128;
   private static final int GRID = 184;
   private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("nightshade", "minimap");
   private final NumberSetting size = this.add(new NumberSetting("Size", "Size of the minimap", 96.0, 60.0, 180.0, 4.0, "px"));
   private final NumberSetting zoom = this.add(new NumberSetting("Zoom", "Blocks per pixel (higher shows more of the world)", 1.0, 1.0, 4.0, 1.0, "x"));
   private final ModeSetting shape = this.add(new ModeSetting("Shape", "Square or round minimap", "Square", "Square", "Circle"));
   private final BooleanSetting rotate = this.add(new BooleanSetting("Rotate", "Turn the map with you, so up is where you look (off: north is up)", true));
   private final BooleanSetting players = this.add(new BooleanSetting("Show Players", "Other players as white dots", true));
   private final BooleanSetting mobs = this.add(new BooleanSetting("Show Mobs", "Hostile mobs in red, other animals in green", true));
   private final BooleanSetting waypoints = this.add(new BooleanSetting("Show Waypoints", "Your waypoints, pinned to the edge when far away", true));
   private final BooleanSetting coords = this.add(new BooleanSetting("Show Coordinates", "Your coordinates under the map", true));
   private final MapSampler sampler = new MapSampler();
   private int[] front = new int[33856];
   private int[] back = new int[33856];
   private int[] backHeights = new int[33856];
   private int[] frontHeights = new int[33856];
   private int passesSinceFull;
   private boolean fullPass;
   private static final int FULL_EVERY = 10;
   private int frontCX;
   private int frontCZ;
   private int frontStep = 1;
   private int backCX;
   private int backCZ;
   private int backStep = 1;
   private int backRow = -1;
   private boolean haveFront;
   private DynamicTexture texture;
   private Level sampledLevel;
   private long lastCompose;

   public MinimapHud() {
      super("Minimap", "A map of the world around you, with players, mobs and waypoints", ModuleCategory.HUD, 1.0, 0.0);
      this.listen(TickEvent.Post.class, event -> this.sampleSome());
   }

   @Override
   public int getWidth() {
      return this.size.intValue();
   }

   @Override
   public int getHeight() {
      return this.size.intValue() + (this.coords.get() ? 11 : 0);
   }

   public boolean readyForTest() {
      return this.haveFront;
   }

   @Override
   protected void onDisable() {
      this.haveFront = false;
      this.backRow = -1;
   }

   private void sampleSome() {
      Level level = mc.level;
      if (level != null && mc.player != null) {
         if (level != this.sampledLevel) {
            this.sampledLevel = level;
            this.haveFront = false;
            this.backRow = -1;
         }

         int step = this.zoom.intValue();
         if (this.backRow < 0) {
            this.backCX = Math.floorDiv(mc.player.getBlockX(), step) * step;
            this.backCZ = Math.floorDiv(mc.player.getBlockZ(), step) * step;
            this.backStep = step;
            this.backRow = 0;
            this.fullPass = !this.haveFront || this.frontStep != step || ++this.passesSinceFull >= 10;
            if (this.fullPass) {
               this.passesSinceFull = 0;
            }
         }

         int caveTop = level.dimensionType().hasCeiling() ? mc.player.getBlockY() + 1 : Integer.MIN_VALUE;
         int originX = this.backCX - 92 * this.backStep;
         int originZ = this.backCZ - 92 * this.backStep;
         int frontOriginX = this.frontCX - 92 * this.frontStep;
         int frontOriginZ = this.frontCZ - 92 * this.frontStep;
         boolean reuse = !this.fullPass;
         int rows = 47;

         for (int r = 0; r < rows && this.backRow < 184; this.backRow++) {
            int z = originZ + this.backRow * this.backStep;
            int fz = (z - frontOriginZ) / this.backStep;
            boolean rowInFront = reuse && fz >= 0 && fz < 184;

            for (int gx = 0; gx < 184; gx++) {
               int x = originX + gx * this.backStep;
               int i = this.backRow * 184 + gx;
               if (rowInFront) {
                  int fx = (x - frontOriginX) / this.backStep;
                  if (fx >= 0 && fx < 184) {
                     this.back[i] = this.front[fz * 184 + fx];
                     this.backHeights[i] = this.frontHeights[fz * 184 + fx];
                     continue;
                  }
               }

               int h = this.sampler.height(level, x, z, caveTop);
               int north = this.backRow > 0 ? this.backHeights[(this.backRow - 1) * 184 + gx] : this.sampler.height(level, x, z - this.backStep, caveTop);
               this.backHeights[i] = h;
               this.back[i] = this.sampler.color(level, x, z, h, north);
            }

            r++;
         }

         if (this.backRow >= 184) {
            int[] t = this.front;
            this.front = this.back;
            this.back = t;
            int[] th = this.frontHeights;
            this.frontHeights = this.backHeights;
            this.backHeights = th;
            this.frontCX = this.backCX;
            this.frontCZ = this.backCZ;
            this.frontStep = this.backStep;
            this.haveFront = true;
            this.backRow = -1;
         }
      } else {
         this.haveFront = false;
         this.backRow = -1;
      }
   }

   private float[] toMap(double wx, double wz, double px, double pz, float yaw, int step) {
      double dx = (wx - px) / step;
      double dz = (wz - pz) / step;
      if (!this.rotate.get()) {
         return new float[]{(float)dx, (float)dz};
      } else {
         double rad = Math.toRadians(yaw);
         double fx = -Math.sin(rad);
         double fz = Math.cos(rad);
         double rx = -Math.cos(rad);
         double rz = -Math.sin(rad);
         return new float[]{(float)(dx * rx + dz * rz), (float)(-(dx * fx + dz * fz))};
      }
   }

   private void compose(double px, double pz, float yaw) {
      if (this.texture == null) {
         this.texture = new DynamicTexture(() -> "nightshade minimap", new NativeImage(128, 128, true));
         mc.getTextureManager().register(TEXTURE, this.texture);
      }

      NativeImage image = this.texture.getPixels();
      if (image != null) {
         boolean circle = this.shape.is("Circle");
         int step = this.frontStep;
         double rad = Math.toRadians(yaw);
         double fx = -Math.sin(rad);
         double fz = Math.cos(rad);
         double rx = -Math.cos(rad);
         double rz = -Math.sin(rad);
         boolean turn = this.rotate.get();
         double originX = this.frontCX - 92.0 * step;
         double originZ = this.frontCZ - 92.0 * step;
         double half = 64.0;

         for (int oy = 0; oy < 128; oy++) {
            double dy = oy + 0.5 - half;

            for (int ox = 0; ox < 128; ox++) {
               double dx = ox + 0.5 - half;
               if (circle && dx * dx + dy * dy > half * half) {
                  image.setPixel(ox, oy, 0);
               } else {
                  double wx;
                  double wz;
                  if (turn) {
                     wx = rx * dx - fx * dy;
                     wz = rz * dx - fz * dy;
                  } else {
                     wx = dx;
                     wz = dy;
                  }

                  int gx = (int)Math.floor((px + wx * step - originX) / step);
                  int gz = (int)Math.floor((pz + wz * step - originZ) / step);
                  int argb = gx >= 0 && gz >= 0 && gx < 184 && gz < 184 ? this.front[gz * 184 + gx] : 0;
                  image.setPixel(ox, oy, argb == 0 ? -15396322 : argb);
               }
            }
         }

         this.texture.upload();
      }
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor ctx, float tickDelta, boolean preview) {
      int s = this.size.intValue();
      boolean circle = this.shape.is("Circle");
      if (mc.player != null && this.haveFront) {
         double px = Mth.lerp(tickDelta, mc.player.xo, mc.player.getX());
         double pz = Mth.lerp(tickDelta, mc.player.zo, mc.player.getZ());
         float yaw = mc.player.getViewYRot(tickDelta);
         long now = System.currentTimeMillis();
         if (now - this.lastCompose >= 33L) {
            this.compose(px, pz, yaw);
            this.lastCompose = now;
         }

         if (circle) {
            ring(ctx, s / 2.0F, s / 2.0F, s / 2.0F + 1.5F, -1073741824);
         } else {
            RenderUtil.rect(ctx, -1, -1, s + 1, s + 1, -1073741824);
         }

         ctx.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, 0, 0, 0.0F, 0.0F, s, s, 128, 128, 128, 128);
         float scale = s / 128.0F;
         float c = s / 2.0F;
         int step = this.frontStep;
         double radius = 62.0;
         if (this.waypoints.get()) {
            for (Waypoint w : NightshadeClient.client().waypoints().inDimension()) {
               if (w.visible()) {
                  float[] m = this.toMap(w.x() + 0.5, w.z() + 0.5, px, pz, yaw, step);
                  double reach = circle ? Math.sqrt(m[0] * m[0] + m[1] * m[1]) : Math.max(Math.abs(m[0]), Math.abs(m[1]));
                  if (reach > radius) {
                     m[0] *= (float)(radius / reach);
                     m[1] *= (float)(radius / reach);
                  }

                  int x = Math.round(c + m[0] * scale);
                  int y = Math.round(c + m[1] * scale);
                  RenderUtil.rect(ctx, x - 2, y - 2, x + 3, y + 3, -16777216);
                  RenderUtil.rect(ctx, x - 1, y - 1, x + 2, y + 2, 0xFF000000 | w.color());
               }
            }
         }

         if (this.players.get() || this.mobs.get()) {
            double range = 64.0 * step;

            for (Entity e : mc.level.entitiesForRendering()) {
               if (e != mc.player && e instanceof LivingEntity && !(Math.abs(e.getX() - px) > range) && !(Math.abs(e.getZ() - pz) > range)) {
                  int color;
                  if (e instanceof Player) {
                     if (!this.players.get()) {
                        continue;
                     }

                     color = -1;
                  } else {
                     if (!this.mobs.get()) {
                        continue;
                     }

                     color = e instanceof Enemy ? -45730 : -9510790;
                  }

                  float[] m = this.toMap(Mth.lerp(tickDelta, e.xo, e.getX()), Mth.lerp(tickDelta, e.zo, e.getZ()), px, pz, yaw, step);
                  if (circle ? !(m[0] * m[0] + m[1] * m[1] > radius * radius) : !(Math.abs(m[0]) > radius) && !(Math.abs(m[1]) > radius)) {
                     int x = Math.round(c + m[0] * scale);
                     int y = Math.round(c + m[1] * scale);
                     int r = e instanceof Player ? 2 : 1;
                     RenderUtil.rect(ctx, x - r - 1, y - r - 1, x + r + 1, y + r + 1, -1610612736);
                     RenderUtil.rect(ctx, x - r, y - r, x + r, y + r, color);
                  }
               }
            }
         }

         float[] north = this.toMap(px, pz - 1000.0, px, pz, yaw, step);
         double nl = Math.sqrt(north[0] * north[0] + north[1] * north[1]);
         double edge = circle ? radius : radius / Math.max(Math.abs(north[0]), Math.abs(north[1])) * nl;
         int nx = Math.round(c + (float)(north[0] / nl * edge) * scale);
         int ny = Math.round(c + (float)(north[1] / nl * edge) * scale);
         RenderUtil.roundedRect(ctx, nx - 4, ny - 5, nx + 5, ny + 5, 3, -1073741824);
         Fonts.drawCentered(ctx, "N", nx + 1, ny - 4, -41862, false);
         ctx.pose().pushMatrix();
         ctx.pose().translate(c, c);
         if (!this.rotate.get()) {
            ctx.pose().rotate((float)Math.toRadians(yaw + 180.0F));
         }

         for (int row = 0; row < 5; row++) {
            int half = row / 2 + 1;
            RenderUtil.rect(ctx, -half - 1, row - 3 - 1, half + 1, row - 3 + 1, -16777216);
         }

         for (int row = 0; row < 5; row++) {
            int half = row / 2;
            RenderUtil.rect(ctx, -half, row - 3, half + 1, row - 2, Theme.accentLight());
         }

         ctx.pose().popMatrix();
         if (this.coords.get()) {
            String text = mc.player.getBlockX() + ", " + mc.player.getBlockY() + ", " + mc.player.getBlockZ();
            Fonts.drawCentered(ctx, text, s / 2, s + 2, this.textColor.argb(), true);
         }

         EffectProbe.hit("Minimap");
      } else {
         if (circle) {
            RenderUtil.roundedRect(ctx, 0, 0, s, s, s / 2, ColorUtil.withAlpha(Theme.BACKGROUND, 192));
         } else {
            panel(ctx, 0, 0, s, s, this.backgroundColor.argb());
         }
         Fonts.drawCentered(ctx, preview ? "Minimap" : "Loading map...", s / 2, s / 2 - 4, Theme.TEXT_MUTED, false);
      }
   }

   private static void ring(GuiGraphicsExtractor ctx, float cx, float cy, float r, int color) {
      int n = Math.max(32, (int)(r * 4.0F));

      for (int i = 0; i < n; i++) {
         double a = (Math.PI * 2) * i / n;
         int x = Math.round(cx + (float)Math.cos(a) * r);
         int y = Math.round(cy + (float)Math.sin(a) * r);
         RenderUtil.rect(ctx, x - 1, y - 1, x + 1, y + 1, color);
      }
   }
}
