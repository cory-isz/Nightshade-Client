package com.nightshade.module.interfaces;

import com.nightshade.NightshadeClient;
import com.nightshade.event.events.HudRenderEvent;
import com.nightshade.manager.ConfigManager;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.EffectProbe;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ServerData;

public final class ServerTips extends Module {
   private static ServerTips instance;
   private static final long SHOW_MS = 9000L;
   private String server = "";
   private long shownAt;

   public ServerTips() {
      super("Server Tips", "A short tips card the first time you join each server", ModuleCategory.INTERFACE);
      this.enabledByDefault();
      instance = this;
      this.listen(HudRenderEvent.class, event -> this.render(event.context()));
   }

   public static void onJoin() {
      ServerTips module = instance;
      Minecraft mc = Minecraft.getInstance();
      ServerData data = mc.getCurrentServer();
      if (module != null && module.isEnabled() && mc.getSingleplayerServer() == null && data != null && data.ip != null) {
         String flag = "tips:" + data.ip.trim().toLowerCase(Locale.ROOT);
         ConfigManager config = NightshadeClient.client().config();
         if (!config.hasFlag(flag)) {
            config.setFlag(flag);
            module.server = data.name != null && !data.name.isBlank() ? data.name : data.ip;
            module.shownAt = System.currentTimeMillis();
         }
      }
   }

   public boolean showingForTest() {
      return System.currentTimeMillis() - this.shownAt < 9000L;
   }

   private void render(GuiGraphicsExtractor ctx) {
      long age = System.currentTimeMillis() - this.shownAt;
      if (age <= 9000L && mc.gui.screen() == null) {
         float in = Fx.easeOutCubic(Math.min(1.0F, (float)age / 300.0F));
         float out = age > 8600L ? (float)(9000L - age) / 400.0F : 1.0F;
         float a = Math.max(0.0F, Math.min(in, out));
         String[] tips = new String[]{
            "Right Shift opens the modules menu", "Hold K to see all your keybinds", "Link a profile to this server: Multiplayer > right-click it > Profile"
         };
         int w = 20 + Math.max(Fonts.width("Welcome to " + this.server), maxWidth(tips));
         int h = 22 + tips.length * (Fonts.height() + 3) + 4;
         int x = (ctx.guiWidth() - w) / 2;
         int y = 8 - Math.round((1.0F - in) * 12.0F);
         RenderUtil.roundedRect(ctx, x, y, x + w, y + h, 7, ColorUtil.fade(Theme.tint(-435156450), a));
         RenderUtil.roundedOutline(ctx, x, y, x + w, y + h, 7, ColorUtil.fade(ColorUtil.withAlpha(Theme.accent(), 160), a));
         Fonts.draw(ctx, "Welcome to " + this.server, x + 10, y + 7, ColorUtil.fade(-1, a), false);
         int ty = y + 21;

         for (String tip : tips) {
            RenderUtil.roundedRect(ctx, x + 10, ty + 3, x + 13, ty + 6, 1, ColorUtil.fade(Theme.accentLight(), a));
            Fonts.draw(ctx, tip, x + 18, ty, ColorUtil.fade(Theme.TEXT_MUTED, a), false);
            ty += Fonts.height() + 3;
         }

         float life = 1.0F - (float)age / 9000.0F;
         RenderUtil.rect(ctx, x + 8, y + h - 2, x + 8 + Math.round((w - 16) * life), y + h - 1, ColorUtil.fade(Theme.accent(), a * 0.8F));
         EffectProbe.hit("Server Tips");
      }
   }

   private static int maxWidth(String[] lines) {
      int w = 0;

      for (String l : lines) {
         w = Math.max(w, Fonts.width(l) + 8);
      }

      return w;
   }
}
