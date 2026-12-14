package com.nightshade.module.interfaces;

import com.nightshade.NightshadeClient;
import com.nightshade.event.events.HudRenderEvent;
import com.nightshade.event.events.ModuleToggleEvent;
import com.nightshade.gui.menu.NightshadeMenuScreen;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.hud.ModuleListHud;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.EffectProbe;
import com.nightshade.util.Notification;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class Notifications extends Module {
   private static Notifications instance;
   private final BooleanSetting toggleMessages = this.add(new BooleanSetting("Module Toggles", "Show a toast when a module is toggled", true));
   private final ModeSetting position = this.add(new ModeSetting("Position", "Screen corner", "Bottom Right", "Bottom Right", "Top Right"));

   public Notifications() {
      super("Notifications", "Shows toasts for module toggles and client messages", ModuleCategory.INTERFACE);
      this.enabledByDefault();
      instance = this;
      this.listen(
         ModuleToggleEvent.class,
         event -> {
            if (this.toggleMessages.get() && event.module().getCategory() != ModuleCategory.INTERFACE) {
               NightshadeClient.client()
                  .notifications()
                  .push(
                     event.module().getName(), event.enabled() ? "Enabled" : "Disabled", event.enabled() ? Notification.Type.SUCCESS : Notification.Type.INFO
                  );
            }
         }
      );
      this.listen(HudRenderEvent.class, event -> {
         if (mc.gui.screen() == null) {
            this.renderAll(event.context());
         }
      });
   }

   public static void renderIfEnabled(GuiGraphicsExtractor context) {
      Notifications module = instance;
      if (module != null && module.isEnabled()) {
         module.renderAll(context);
      }
   }

   private void renderAll(GuiGraphicsExtractor context) {
      List<Notification> list = NightshadeClient.client().notifications().snapshot();
      if (!list.isEmpty()) {
         EffectProbe.hit("Notifications");
         boolean inMenu = mc.gui.screen() != null;
         boolean bottom = !inMenu && this.position.is("Bottom Right");
         int screenW = context.guiWidth();
         int screenH = context.guiHeight();
         int height = Fonts.height() * 2 + 10;
         boolean mainMenu = mc.gui.screen() instanceof NightshadeMenuScreen;
         int y = bottom ? screenH - height - 6 : (mainMenu ? 52 : 4);
         long now = System.currentTimeMillis();
         int[] avoid = inMenu ? null : moduleListBounds(screenW, screenH);
         context.pose().pushMatrix();
         int shown = inMenu ? 1 : 4;
         int oldest = Math.max(0, list.size() - shown);
         int baseY = y;
         int slot = 0;

         for (int i = list.size() - 1; i >= oldest; slot++) {
            Notification notification = list.get(i);
            float target = baseY + (bottom ? -1 : 1) * slot * (height + 4);
            if (notification.offset().get() < 0.0F) {
               notification.offset().snap(target);
            }

            y = Math.round(notification.offset().setTarget(target).update());
            float slide = notification.slide().update();
            int width = Math.max(110, Math.max(Fonts.width(notification.title()), Fonts.width(notification.message())) + 18);
            int rightEdge = screenW;
            if (avoid != null && y < avoid[3] && y + height > avoid[1] && screenW - width - 6 < avoid[2] && avoid[0] < screenW - 6) {
               rightEdge = avoid[0] - 2;
            }

            int x = rightEdge - Math.round((width + 6) * slide);

            int accent = switch (notification.type()) {
               case SUCCESS -> -10754917;
               case WARNING -> -14249;
               case ERROR -> -41862;
               default -> Theme.accent();
            };
            RenderUtil.roundedRect(context, x, y, x + width, y + height, 4, ColorUtil.fade(Theme.BACKGROUND, slide));
            RenderUtil.roundedOutline(context, x, y, x + width, y + height, 4, ColorUtil.fade(654311423, slide));
            RenderUtil.rect(context, x + 1, y + 4, x + 3, y + height - 4, ColorUtil.fade(accent, slide));
            Fonts.draw(context, notification.title(), x + 9, y + 4, ColorUtil.fade(-1906960, slide), false);
            if (notification.count() > 1) {
               String times = "x" + notification.count();
               Fonts.draw(context, times, x + width - 6 - Fonts.width(times), y + 4, ColorUtil.fade(accent, slide), false);
            }

            Fonts.draw(context, notification.message(), x + 9, y + 5 + Fonts.height(), ColorUtil.fade(Theme.TEXT_MUTED, slide), false);
            float life = notification.lifeFraction(now);
            RenderUtil.rect(context, x + 4, y + height - 2, x + 4 + Math.round((width - 8) * life), y + height - 1, ColorUtil.fade(accent, slide * 0.7F));
            i--;
         }

         if (oldest > 0 && !inMenu) {
            String more = "+" + oldest + " more";
            int my = baseY + (bottom ? -1 : 1) * shown * (height + 4) + (bottom ? height - Fonts.height() : 0);
            Fonts.draw(context, more, screenW - 6 - Fonts.width(more), my, Theme.TEXT_DIM, true);
         }

         context.pose().popMatrix();
      }
   }

   private static int[] moduleListBounds(int screenW, int screenH) {
      ModuleListHud list = NightshadeClient.client().modules().get(ModuleListHud.class);
      if (list != null && list.isEnabled() && !mc.gui.hud.isHidden()) {
         int x = list.getScreenX(screenW);
         int y = list.getScreenY(screenH);
         return new int[]{x, y, x + list.getScaledWidth(), y + list.getScaledHeight()};
      } else {
         return null;
      }
   }

   @Override
   protected void onEnable() {
      instance = this;
   }
}
