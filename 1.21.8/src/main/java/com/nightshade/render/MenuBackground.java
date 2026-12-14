package com.nightshade.render;

import com.nightshade.NightshadeClient;
import com.nightshade.manager.ClientManager;
import com.nightshade.module.interfaces.MainMenuModule;
import com.nightshade.module.performance.MenuOptimizer;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.ResourceLocation;

public final class MenuBackground {
   private static final ResourceLocation NEBULA_A = ResourceLocation.fromNamespaceAndPath("nightshade", "textures/gui/menu_nebula_a.png");
   private static final ResourceLocation NEBULA_B = ResourceLocation.fromNamespaceAndPath("nightshade", "textures/gui/menu_nebula_b.png");
   private static final ResourceLocation WISPS = ResourceLocation.fromNamespaceAndPath("nightshade", "textures/gui/menu_wisps.png");
   private static final ResourceLocation STARS = ResourceLocation.fromNamespaceAndPath("nightshade", "textures/gui/menu_stars.png");
   private static final ResourceLocation AURORA = tex("scene_aurora");
   private static final ResourceLocation AURORA2 = tex("scene_aurora2");
   private static final ResourceLocation PEAKS_FAR = tex("scene_peaks_far");
   private static final ResourceLocation PEAKS_NEAR = tex("scene_peaks_near");
   private static final ResourceLocation FOG = tex("scene_fog");
   private static final ResourceLocation FOREST_FAR = tex("scene_forest_far");
   private static final ResourceLocation FOREST_MID = tex("scene_forest_mid");
   private static final ResourceLocation FOREST_NEAR = tex("scene_forest_near");
   private static final ResourceLocation PLANET = tex("scene_planet");
   public static final String[] SCENES = new String[]{"Aurora Peaks", "Night Forest", "Deep Space", "Nightshade Sky"};
   private static final int MOTES = 24;
   private static final float[][] MOTE = new float[24][];
   private static float frozenAt;
   private static float parallaxX;
   private static float parallaxY;
   private static float targetParallaxX;
   private static float targetParallaxY;
   private static long lastParallaxNanos;

   private static ResourceLocation tex(String name) {
      return ResourceLocation.fromNamespaceAndPath("nightshade", "textures/gui/" + name + ".png");
   }

   private static float sceneTime() {
      if (MainMenuModule.animateBackground()) {
         frozenAt = Fx.time();
         return frozenAt;
      } else {
         return frozenAt;
      }
   }

   private MenuBackground() {
   }

   public static void parallax(double mouseX, double mouseY, int width, int height) {
      boolean still = Theme.reduceMotion();
      targetParallaxX = still ? 0.0F : (float)(mouseX / Math.max(1, width) - 0.5);
      targetParallaxY = still ? 0.0F : (float)(mouseY / Math.max(1, height) - 0.5);
   }

   private static void stepParallax() {
      long now = System.nanoTime();
      float dt = lastParallaxNanos == 0L ? 0.0F : Math.min(0.1F, (float)(now - lastParallaxNanos) / 1.0E9F);
      lastParallaxNanos = now;
      float k = 1.0F - (float)Math.exp(-4.0F * dt);
      parallaxX = parallaxX + (targetParallaxX - parallaxX) * k;
      parallaxY = parallaxY + (targetParallaxY - parallaxY) * k;
   }

   private static MainMenuModule module() {
      ClientManager client = NightshadeClient.client();
      return client != null && client.modules() != null ? client.modules().get(MainMenuModule.class) : null;
   }

   public static String mode() {
      MainMenuModule m = module();
      return m == null ? "Aurora Peaks" : m.background();
   }

   public static boolean skyActive() {
      MainMenuModule m = module();
      return m != null && m.isEnabled() && isScene(m.background());
   }

   public static boolean isScene(String mode) {
      for (String s : SCENES) {
         if (s.equals(mode)) {
            return true;
         }
      }

      return false;
   }

   public static MenuBackground.Palette palette() {
      return Theme.palette();
   }

   public static boolean lightsEnabled() {
      MainMenuModule m = module();
      return m == null || m.particles();
   }

   public static void sky(GuiGraphics ctx, int width, int height) {
      String var3 = mode();
      switch (var3) {
         case "Aurora Peaks":
            auroraPeaks(ctx, width, height);
            break;
         case "Night Forest":
            nightForest(ctx, width, height);
            break;
         case "Deep Space":
            deepSpace(ctx, width, height);
            break;
         default:
            nebulaSky(ctx, width, height);
      }
   }

   private static int shade(int rgb, float k) {
      int r = Math.round((rgb >> 16 & 0xFF) * k);
      int g = Math.round((rgb >> 8 & 0xFF) * k);
      int b = Math.round((rgb & 0xFF) * k);
      return 0xFF000000 | Math.min(255, r) << 16 | Math.min(255, g) << 8 | Math.min(255, b);
   }

   private static void gradient(GuiGraphics ctx, int width, int height, int top, int mid, int bottom) {
      int split = Math.round(height * 0.55F);
      ctx.fillGradient(0, 0, width, split, 0xFF000000 | top, 0xFF000000 | mid);
      ctx.fillGradient(0, split, width, height, 0xFF000000 | mid, 0xFF000000 | bottom);
   }

   private static void stars(GuiGraphics ctx, int width, int height, float t, float alpha) {
      int a = Math.round((160.0F + 48.0F * (float)Math.sin(t * 0.6)) * alpha);
      Fx.cover(ctx, STARS, 1280, 720, width, height, 0.04F, -parallaxX * 6.0F, -parallaxY * 4.0F, ColorUtil.withAlpha(16777215, a));
   }

   private static void ground(GuiGraphics ctx, ResourceLocation texture, int width, int height, float depth, int color) {
      float scale = Math.max(width / 960.0F, height / 540.0F) * (1.0F + 0.06F * depth);
      float w = 960.0F * scale;
      float h = 540.0F * scale;
      float dx = -parallaxX * 40.0F * depth;
      float dy = -parallaxY * 12.0F * depth;
      ctx.pose().pushMatrix();
      ctx.pose().translate((width - w) / 2.0F + dx, height - h + dy + 6.0F * depth);
      ctx.pose().scale(scale, scale);
      ctx.blit(RenderPipelines.GUI_TEXTURED, texture, 0, 0, 0.0F, 0.0F, 960, 540, 960, 540, 960, 540, color);
      ctx.pose().popMatrix();
   }

   private static void fog(GuiGraphics ctx, int width, int height, float yFrac, float t, float speed, int color) {
      float scale = width / 960.0F * 1.3F;
      float w = 960.0F * scale;
      float h = 200.0F * scale * 0.7F;
      float drift = (float)Math.sin(t * speed) * width * 0.08F - parallaxX * 30.0F;
      ctx.pose().pushMatrix();
      ctx.pose().translate((width - w) / 2.0F + drift, height * yFrac - h / 2.0F);
      ctx.pose().scale(scale, scale * 0.7F);
      ctx.blit(RenderPipelines.GUI_TEXTURED, FOG, 0, 0, 0.0F, 0.0F, 960, 200, 960, 200, 960, 200, color);
      ctx.pose().popMatrix();
   }

   private static void auroraPeaks(GuiGraphics ctx, int width, int height) {
      MenuBackground.Palette p = palette();
      float t = sceneTime();
      stepParallax();
      gradient(ctx, width, height, p.top, p.mid, p.bottom);
      stars(ctx, width, height, t, 1.0F);
      float ax = (float)Math.sin(t * 0.05) * 30.0F - parallaxX * 12.0F;
      float ay = -parallaxY * 6.0F;
      int a1 = 208 + Math.round(47.0F * (float)Math.sin(t * 0.33));
      int a2 = 176 + Math.round(64.0F * (float)Math.sin(t * 0.27 + 1.7));
      int c1 = ColorUtil.lerp(0xFF000000 | p.nebula, -1, 0.18F);
      int c2 = ColorUtil.lerp(0xFF000000 | p.nebula2, -1, 0.1F);
      Fx.cover(ctx, AURORA2, 960, 540, width, height, 0.12F, -ax * 0.8F, ay, ColorUtil.withAlpha(c2, a2));
      Fx.cover(ctx, AURORA2, 960, 540, width, height, 0.12F, -ax * 0.8F, ay, ColorUtil.withAlpha(c2, a2 / 2));
      Fx.cover(ctx, AURORA, 960, 540, width, height, 0.1F, ax, ay, ColorUtil.withAlpha(c1, a1));
      Fx.cover(ctx, AURORA, 960, 540, width, height, 0.1F, ax, ay, ColorUtil.withAlpha(c1, a1 / 2));
      Fx.glowRect(ctx, -width / 4, Math.round(height * 0.4F), width + width / 4, Math.round(height * 1.05F), ColorUtil.withAlpha(p.nebula, 85));
      ground(ctx, PEAKS_FAR, width, height, 0.5F, shade(p.mid, 0.48F));
      fog(ctx, width, height, 0.7F, t, 0.04F, ColorUtil.withAlpha(p.wisps, 72));
      ground(ctx, PEAKS_NEAR, width, height, 1.0F, shade(p.bottom, 0.35F));
   }

   private static void nightForest(GuiGraphics ctx, int width, int height) {
      MenuBackground.Palette p = palette();
      float t = sceneTime();
      stepParallax();
      gradient(ctx, width, height, p.top, p.mid, p.bottom);
      stars(ctx, width, height, t, 0.9F);
      float mx = width * 0.74F - parallaxX * 10.0F;
      float my = height * 0.22F - parallaxY * 6.0F;
      Fx.glowSmooth(ctx, mx, my, Math.min(width, height) * 0.55F, ColorUtil.withAlpha(p.wisps, 72));
      Fx.glowSmooth(ctx, mx, my, Math.min(width, height) * 0.1F, ColorUtil.withAlpha(16777215, 224));
      Fx.glowSmooth(ctx, mx, my, Math.min(width, height) * 0.045F, -1);
      ground(ctx, FOREST_FAR, width, height, 0.35F, shade(p.mid, 0.78F));
      fog(ctx, width, height, 0.62F, t, 0.035F, ColorUtil.withAlpha(p.wisps, 64));
      ground(ctx, FOREST_MID, width, height, 0.65F, shade(p.mid, 0.42F));
      fog(ctx, width, height, 0.76F, t + 40.0F, 0.05F, ColorUtil.withAlpha(p.wisps, 38));
      ground(ctx, FOREST_NEAR, width, height, 1.0F, shade(p.bottom, 0.38F));
   }

   private static void deepSpace(GuiGraphics ctx, int width, int height) {
      MenuBackground.Palette p = palette();
      float t = sceneTime();
      stepParallax();
      gradient(ctx, width, height, shade(p.top, 0.7F) & 16777215, p.top, p.bottom);
      float sx = (float)Math.sin(t * 0.018) * 12.0F - parallaxX * 10.0F;
      float sy = (float)Math.cos(t * 0.015) * 7.0F - parallaxY * 6.0F;
      Fx.cover(ctx, NEBULA_A, 640, 360, width, height, 0.08F, sx, sy, ColorUtil.withAlpha(p.nebula, 144));
      Fx.cover(ctx, NEBULA_B, 640, 360, width, height, 0.1F, sx * 1.3F, sy * 0.8F, ColorUtil.withAlpha(p.nebula2, 112));
      stars(ctx, width, height, t, 1.2F);
      shootingStar(ctx, width, height, t, p);
      float size = Math.min(width, height) * 0.58F;
      float px = width * 0.86F - parallaxX * 34.0F;
      float py = height * 0.2F - parallaxY * 20.0F;
      Fx.glowSmooth(ctx, px, py, size * 0.95F, ColorUtil.withAlpha(p.nebula, 80));
      ctx.pose().pushMatrix();
      ctx.pose().translate(px - size / 2.0F, py - size / 2.0F);
      ctx.pose().scale(size / 512.0F, size / 512.0F);
      ctx.blit(RenderPipelines.GUI_TEXTURED, PLANET, 0, 0, 0.0F, 0.0F, 512, 512, 512, 512, 512, 512, ColorUtil.lerp(-1, 0xFF000000 | p.wisps, 0.55F));
      ctx.pose().popMatrix();
   }

   private static void shootingStar(GuiGraphics ctx, int width, int height, float t, MenuBackground.Palette p) {
      float period = 5.5F;
      int index = (int)Math.floor(t / period);
      float phase = (t - index * period) / 0.9F;
      if (!(phase > 1.0F)) {
         Random r = new Random(index * -7046029254386353131L);
         float x0 = width * (0.1F + r.nextFloat() * 0.6F);
         float y0 = height * (0.05F + r.nextFloat() * 0.3F);
         float len = Math.min(width, height) * (0.18F + r.nextFloat() * 0.1F);
         float travel = Math.min(width, height) * 0.35F * phase;
         float angle = 0.45F + r.nextFloat() * 0.3F;
         int alpha = Math.round(255.0F * (float)Math.sin(Math.PI * phase));
         ctx.pose().pushMatrix();
         ctx.pose().translate(x0 + (float)Math.cos(angle) * travel, y0 + (float)Math.sin(angle) * travel);
         ctx.pose().rotate(angle);
         RenderUtil.horizontalGradient(ctx, Math.round(-len), 0, 0, 1, 16777215 & p.wisps, ColorUtil.withAlpha(16777215, alpha));
         ctx.pose().popMatrix();
      }
   }

   private static void nebulaSky(GuiGraphics ctx, int width, int height) {
      MenuBackground.Palette p = palette();
      float t = sceneTime();
      int split = Math.round(height * 0.55F);
      ctx.fillGradient(0, 0, width, split, 0xFF000000 | p.top, 0xFF000000 | p.mid);
      ctx.fillGradient(0, split, width, height, 0xFF000000 | p.mid, 0xFF000000 | p.bottom);
      stepParallax();
      float sx = (float)Math.sin(t * 0.021) * 14.0F - parallaxX * 16.0F;
      float sy = (float)Math.cos(t * 0.017) * 8.0F - parallaxY * 10.0F;
      Fx.cover(ctx, NEBULA_A, 640, 360, width, height, 0.08F, sx, sy, ColorUtil.withAlpha(p.nebula, 192));
      Fx.cover(ctx, NEBULA_B, 640, 360, width, height, 0.1F, sx * 1.3F, sy * 0.8F, ColorUtil.withAlpha(p.nebula2, 168));
      float wx = (float)Math.sin(t * 0.035 + 1.3) * -22.0F - parallaxX * 26.0F;
      float wy = (float)Math.cos(t * 0.028 + 0.4) * 10.0F - parallaxY * 14.0F;
      int wispAlpha = 96 + Math.round(32.0F * (float)Math.sin(t * 0.25));
      Fx.cover(ctx, WISPS, 640, 360, width, height, 0.14F, wx, wy, ColorUtil.withAlpha(p.wisps, wispAlpha));
      int starAlpha = 176 + Math.round(48.0F * (float)Math.sin(t * 0.6));
      Fx.cover(ctx, STARS, 1280, 720, width, height, 0.04F, sx * 0.4F, sy * 0.4F, ColorUtil.withAlpha(16777215, starAlpha));
      Fx.glowRect(
         ctx, Math.round(width * 0.15F), Math.round(height * -0.25F), Math.round(width * 0.85F), Math.round(height * 0.75F), ColorUtil.withAlpha(p.nebula, 34)
      );
   }

   public static void lights(GuiGraphics ctx, int width, int height) {
      if (MenuOptimizer.allowLights()) {
         if (lightsEnabled()) {
            MenuBackground.Palette p = palette();
            float t = sceneTime();
            int span = height + 24;

            for (float[] m : MOTE) {
               float progress = (t * m[1] + m[5]) % 1.0F;
               float y = height + 12 - progress * span;
               float x = m[0] * width + (float)Math.sin(t * 0.3F + m[2]) * 12.0F;
               float edge = Math.min(1.0F, Math.min(progress / 0.2F, (1.0F - progress) / 0.25F));
               float breathe = 0.7F + 0.3F * (float)Math.sin(t * 0.9F + m[2] * 3.0F);
               int alpha = Math.round(88.0F * edge * breathe);
               if (alpha > 2) {
                  int color = m[4] > 0.5F ? ColorUtil.lerp(0xFF000000 | p.lights, -1, 0.35F) & 16777215 : p.lights;
                  Fx.glowSmooth(ctx, x, y, m[3] * 2.6F, ColorUtil.withAlpha(color, alpha));
               }
            }
         }
      }
   }

   public static int accent() {
      return Theme.accent();
   }

   public static int accentLight() {
      return Theme.accentLight();
   }

   public static int accentOf(MenuBackground.Palette p) {
      return 0xFF000000 | p.nebula;
   }

   static {
      Random random = new Random(5133128L);

      for (int i = 0; i < 24; i++) {
         MOTE[i] = new float[]{
            random.nextFloat(),
            0.009F + random.nextFloat() * 0.02F,
            random.nextFloat() * 6.283F,
            1.6F + random.nextFloat() * 2.6F,
            random.nextFloat() < 0.3F ? 1.0F : 0.0F,
            random.nextFloat()
         };
      }

      frozenAt = 40.0F;
   }

   public static enum Palette {
      NIGHTSHADE("Nightshade", 788252, 1838650, 656662, 8154367, 13134847, 13808895, 12168959),
      AURORA("Aurora", 398360, 664624, 331284, 3073704, 8154367, 10289120, 11075556),
      CRIMSON("Crimson", 1443338, 3017236, 1049610, 16731501, 16747069, 16757954, 16756926),
      OCEAN("Ocean", 330780, 662074, 264468, 4040191, 3596543, 11066623, 11065599),
      EMERALD("Emerald", 332810, 666134, 265736, 3069050, 13038171, 11861968, 11599820),
      SUNSET("Sunset", 1575436, 3806240, 1181194, 16747069, 16731558, 16765608, 16763040),
      ROSE("Rose", 1443860, 3412016, 1050126, 16739272, 12160255, 16762090, 16761062),
      MIDNIGHT("Midnight", 329487, 922664, 263434, 7109887, 10135240, 13160703, 13687039),
      AMBER("Amber", 1313796, 3021832, 919556, 16756768, 16742973, 16769192, 16768160),
      MONO("Mono", 657932, 1579036, 394760, 12106952, 8027786, 14738152, 15264496);

      public final String label;
      final int top;
      final int mid;
      final int bottom;
      final int nebula;
      final int nebula2;
      final int wisps;
      final int lights;

      private Palette(String label, int top, int mid, int bottom, int nebula, int nebula2, int wisps, int lights) {
         this.label = label;
         this.top = top;
         this.mid = mid;
         this.bottom = bottom;
         this.nebula = nebula;
         this.nebula2 = nebula2;
         this.wisps = wisps;
         this.lights = lights;
      }

      public static String[] labels() {
         String[] out = new String[values().length];

         for (int i = 0; i < out.length; i++) {
            out[i] = values()[i].label;
         }

         return out;
      }

      public static MenuBackground.Palette byLabel(String label) {
         for (MenuBackground.Palette p : values()) {
            if (p.label.equals(label)) {
               return p;
            }
         }

         return NIGHTSHADE;
      }
   }
}
