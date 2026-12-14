package com.nightshade.gui.menu;

import com.nightshade.cosmetic.Emotes;
import com.nightshade.gui.NsScreen;
import com.nightshade.module.visual.EmoteWheel;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class EmoteWheelScreen extends NsScreen {
   private static final Emotes.Emote[] EMOTES = Emotes.Emote.values();
   private static final Identifier RING = tex("ring");
   private static final Identifier SLICE = tex("slice");
   private static final Identifier CENTER = tex("center");
   private static final Identifier ICONS = tex("icons");
   private static final float INNER = 0.36F;
   private static final float OUTER = 0.96F;
   private final long openedAt = System.currentTimeMillis();
   private final float[] glow = new float[EMOTES.length];
   private long lastFrame = System.nanoTime();
   private int hovered = -1;
   private boolean forcedHover;

   public EmoteWheelScreen() {
      super(Component.literal("Emotes"));
   }

   private static Identifier tex(String name) {
      return Identifier.fromNamespaceAndPath("nightshade", "textures/gui/emotes/" + name + ".png");
   }

   public boolean isPauseScreen() {
      return false;
   }

   public void extractBackground(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
   }

   private int half() {
      return Math.max(80, Math.min(135, (int)(Math.min(this.width, this.height) * 0.42F)));
   }

   private int sliceAt(double mx, double my) {
      double dx = mx - this.width / 2.0;
      double dy = my - this.height / 2.0;
      double r = Math.sqrt(dx * dx + dy * dy);
      if (!(r < this.half() * 0.36F * 0.9) && !(r > this.half() * 1.15)) {
         double a = Math.toDegrees(Math.atan2(dx, -dy));
         a = (a + 360.0 + 180.0 / EMOTES.length) % 360.0;
         return (int)(a / (360.0 / EMOTES.length));
      } else {
         return -1;
      }
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      long now = System.nanoTime();
      float dt = Math.min(0.1F, (float)(now - this.lastFrame) / 1.0E9F);
      this.lastFrame = now;
      float t = Math.min(1.0F, (float)(System.currentTimeMillis() - this.openedAt) / 160.0F);
      float appear = 1.0F - (1.0F - t) * (1.0F - t) * (1.0F - t);
      int mh = this.sliceAt(mouseX, mouseY);
      if (mh >= 0 || !this.forcedHover) {
         this.hovered = mh;
      }

      for (int i = 0; i < this.glow.length; i++) {
         this.glow[i] = this.glow[i] + ((i == this.hovered ? 1.0F : 0.0F) - this.glow[i]) * Math.min(1.0F, dt * 14.0F);
      }

      int cx = this.width / 2;
      int cy = this.height / 2;
      int h = this.half();
      int alpha = Math.round(255.0F * appear);
      ctx.pose().pushMatrix();
      ctx.pose().translate(cx, cy);
      float scale = 0.82F + 0.18F * appear;
      ctx.pose().scale(scale, scale);
      ctx.blit(GuiPipeline.TEXTURED, RING, -h, -h, 0.0F, 0.0F, h * 2, h * 2, 512, 512, 512, 512, ColorUtil.withAlpha(-1, alpha));

      for (int i = 0; i < EMOTES.length; i++) {
         if (!(this.glow[i] < 0.02F)) {
            ctx.pose().pushMatrix();
            ctx.pose().rotate((float)Math.toRadians(i * 360.0 / EMOTES.length));
            ctx.pose().translate(0.0F, -5.0F * this.glow[i]);
            ctx.blit(
               GuiPipeline.TEXTURED,
               SLICE,
               -h,
               -h,
               0.0F,
               0.0F,
               h * 2,
               h * 2,
               512,
               512,
               512,
               512,
               ColorUtil.withAlpha(-1, Math.round(alpha * this.glow[i]))
            );
            ctx.pose().popMatrix();
         }
      }

      float mid = h * 1.3199999F / 2.0F;

      for (int ix = 0; ix < EMOTES.length; ix++) {
         double a = Math.toRadians(ix * 360.0 / EMOTES.length);
         float ixx = (float)Math.sin(a) * (mid + 5.0F * this.glow[ix]);
         float iy = (float)(-Math.cos(a)) * (mid + 5.0F * this.glow[ix]);
         int size = Math.round(h * 0.26F * (1.0F + 0.18F * this.glow[ix]));
         ctx.pose().pushMatrix();
         ctx.pose().translate(ixx, iy);
         int tint = ColorUtil.lerp(-3555866, -1, this.glow[ix]);
         ctx.blit(GuiPipeline.TEXTURED, ICONS, -size / 2, -size / 2, ix * 64.0F, 0.0F, size, size, 64, 64, EMOTES.length * 64, 64, ColorUtil.withAlpha(tint, alpha));
         ctx.pose().popMatrix();
      }

      int cr = Math.round(h * 0.36F * 0.94F);
      ctx.blit(GuiPipeline.TEXTURED, CENTER, -cr, -cr, 0.0F, 0.0F, cr * 2, cr * 2, 256, 256, 256, 256, ColorUtil.withAlpha(-1, alpha));
      String title = this.hovered >= 0 ? EMOTES[this.hovered].label : (Emotes.playing() ? Emotes.current().label : "Emotes");
      String sub = this.hovered >= 0 ? (this.hovered + 1) % 10 + "  ·  click" : (Emotes.playing() ? "playing" : "pick one");
      ctx.pose().pushMatrix();
      float ts = Math.min(1.5F, cr * 1.6F / Math.max(1, Fonts.width(title)));
      ctx.pose().scale(ts, ts);
      Fonts.drawCentered(ctx, title, 0, -Math.round(Fonts.height() * 0.85F), ColorUtil.withAlpha(-1, alpha), true);
      ctx.pose().popMatrix();
      Fonts.drawCentered(ctx, Fonts.trim(sub, cr * 2 - 8), 0, Math.round(cr * 0.28F), ColorUtil.withAlpha(Theme.TEXT_DIM, alpha), false);
      ctx.pose().popMatrix();
      String hint = "Click, press 1-9 or 0, or hold the key and let go  ·  only you see emotes  ·  Esc to close";
      Fonts.drawCentered(
         ctx,
         Fonts.trim(hint, this.width - 16),
         cx,
         Math.min(this.height - 12, cy + Math.round(h * scale) + 8),
         ColorUtil.withAlpha(Theme.TEXT_DIM, alpha),
         true
      );
   }

   private void pick(int i) {
      if (i >= 0 && i < EMOTES.length) {
         Emotes.play(EMOTES[i]);
      }

      this.minecraft.gui.setScreen(null);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      int i = this.sliceAt(mouseX, mouseY);
      if (button == 0 && i >= 0) {
         this.pick(i);
         return true;
      } else if (button == 1) {
         Emotes.stop();
         this.minecraft.gui.setScreen(null);
         return true;
      } else {
         return false;
      }
   }

   @Override
   protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
      // 1-9, then 0 for the tenth
      int slot = keyCode == 39 ? 9 : keyCode - 30;
      if (slot >= 0 && slot < EMOTES.length && slot <= 9) {
         this.pick(slot);
         return true;
      } else {
         return false;
      }
   }

   @Override
   protected boolean onKeyReleased(int keyCode, int scanCode, int modifiers) {
      EmoteWheel m = EmoteWheel.instance();
      if (m != null && m.getKeybind().matchesKey(keyCode) && this.hovered >= 0 && System.currentTimeMillis() - this.openedAt > 250L) {
         this.pick(this.hovered);
         return true;
      } else {
         return false;
      }
   }

   public void pickForTest(int i) {
      this.pick(i);
   }

   public void hoverForTest(int i) {
      this.forcedHover = true;
      this.hovered = i;
   }
}
