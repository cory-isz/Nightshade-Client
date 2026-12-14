package com.nightshade.gui.menu;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.module.visual.Cosmetics;
import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public final class CosmeticsScreen extends NsMenuScreen {
   @Nullable
   private final Screen parent;
   private final Map<String, Animation> hover = new HashMap<>();
   private final NsButton done = new NsButton("Done", NsButton.Style.PRIMARY, this::onClose);
   private int px1;
   private int py1;
   private int px2;
   private int py2;
   private final int[][] cards = new int[Cosmetics.CAPES.length][4];

   public CosmeticsScreen(@Nullable Screen parent) {
      super(Component.literal("Cosmetics"));
      this.parent = parent;
   }

   private Cosmetics module() {
      return NightshadeClient.client().modules().get(Cosmetics.class);
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      int w = Math.min(this.width - 32, 620);
      int h = this.height - 4;
      this.px1 = (this.width - w) / 2;
      this.px2 = this.px1 + w;
      this.py1 = 2;
      this.py2 = this.py1 + h;
      this.renderPage(ctx, this.px1, this.px2);
      Fonts.draw(ctx, "Cosmetics", this.px1 + 14, this.py1 + 11, -1906960, false);
      Fonts.draw(ctx, "Capes and elytra skins - client-side, only you see them", this.px1 + 14, this.py1 + 22, Theme.TEXT_DIM, false);
      Cosmetics module = this.module();
      String chosen = module != null && module.isEnabled() ? module.capeName() : "None";
      int gridX1 = this.px1 + 14;
      int gridX2 = this.px2 - 14;
      boolean preview = this.minecraft.player != null && w >= 380;
      if (preview) {
         int pw = 120;
         int cx1 = this.px1 + 14;
         RenderUtil.roundedRect(ctx, cx1, this.py1 + 40, cx1 + pw, this.py2 - 34, 6, 1073741824);
         Fx.glow(ctx, cx1 + pw / 2.0F, this.py1 + 40 + (this.py2 - this.py1 - 74) * 0.6F, 60.0F, ColorUtil.withAlpha(Theme.accent(), 80));
         int cx = cx1 + pw / 2;
         EntityPortraitWidget.extractEntityInInventoryFollowsMouse(ctx, cx1, this.py1 + 44, cx1 + pw, this.py2 - 38, 52, 0.0625F, this.minecraft.player);
         Fonts.drawCentered(ctx, "Turn around in F5 to see it", cx, this.py2 - 30 - 10, Theme.TEXT_DIM, false);
         gridX1 = cx1 + pw + 12;
      }

      int cols = Math.max(3, Math.min(4, (gridX2 - gridX1) / 70));
      int gap = 8;
      int cw = (gridX2 - gridX1 - gap * (cols - 1)) / cols;
      int ch = Math.min(cw * 8 / 5 + 14, (this.py2 - this.py1 - 80 - gap) / 2);

      for (int i = 0; i < Cosmetics.CAPES.length; i++) {
         String name = Cosmetics.CAPES[i];
         int x = gridX1 + i % cols * (cw + gap);
         int y = this.py1 + 40 + i / cols * (ch + gap);
         this.cards[i] = new int[]{x, y, x + cw, y + ch};
         boolean hovered = RenderUtil.isHovered(mouseX, mouseY, x, y, x + cw, y + ch);
         float hp = this.hover.computeIfAbsent(name, k -> new Animation(16.0F, 0.0F)).setTarget(hovered ? 1.0F : 0.0F).update();
         boolean sel = name.equals(chosen);
         if (hp > 0.01F || sel) {
            Fx.glowRect(
               ctx, x - 10, y - 8, x + cw + 10, y + ch + 8, ColorUtil.withAlpha(Theme.accent(), Math.round((sel ? 64 : 40) * Math.max(hp, sel ? 1.0F : 0.0F)))
            );
         }

         RenderUtil.roundedRect(ctx, x, y, x + cw, y + ch, 6, sel ? ColorUtil.withAlpha(Theme.accent(), 85) : ColorUtil.lerp(1073741824, 822083583, hp));
         RenderUtil.roundedOutline(
            ctx,
            x,
            y,
            x + cw,
            y + ch,
            6,
            sel ? ColorUtil.withAlpha(Theme.accent(), 224) : ColorUtil.lerp(486539263, ColorUtil.withAlpha(Theme.accent(), 144), hp)
         );
         int artH = ch - 18;
         int artW = Math.min(cw - 16, artH * 10 / 16);
         artH = artW * 16 / 10;
         int ax = x + (cw - artW) / 2;
         int ay = y + 5;
         if ("None".equals(name)) {
            RenderUtil.roundedOutline(ctx, ax, ay, ax + artW, ay + artH, 3, 1090519039);
            Fonts.drawCentered(ctx, "∅", x + cw / 2, ay + artH / 2 - 4, Theme.TEXT_DIM, false);
         } else {
            ctx.blit(GuiPipeline.TEXTURED, Cosmetics.capeTexture(name), ax, ay, 12.0F, 1.0F, artW, artH, 10, 16, 64, 32);
            RenderUtil.roundedOutline(ctx, ax - 1, ay - 1, ax + artW + 1, ay + artH + 1, 2, 822083583);
         }

         Fonts.drawCentered(ctx, name, x + cw / 2, y + ch - 11, sel ? -1 : Theme.TEXT_MUTED, false);
      }

      this.done.render(ctx, this.px2 - 14 - 80, this.py2 - 25, 80, 17, mouseX, mouseY);
      Notifications.renderIfEnabled(ctx);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (this.done.click(mouseX, mouseY, button)) {
         return true;
      } else if (button != 0) {
         return false;
      } else {
         for (int i = 0; i < Cosmetics.CAPES.length; i++) {
            int[] r = this.cards[i];
            if (RenderUtil.isHovered(mouseX, mouseY, r[0], r[1], r[2], r[3])) {
               Cosmetics module = this.module();
               if (module != null) {
                  if (!module.isEnabled()) {
                     NightshadeClient.client().modules().setEnabled(module, true);
                  }

                  module.setCape(Cosmetics.CAPES[i]);
                  NightshadeClient.client().config().saveDirty();
               }

               return true;
            }
         }

         return false;
      }
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }
}
