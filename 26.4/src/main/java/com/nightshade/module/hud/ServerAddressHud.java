package com.nightshade.module.hud;

import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.render.Fonts;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ServerData;

public final class ServerAddressHud extends HudModule {
   private final BooleanSetting playerCount = this.add(new BooleanSetting("Player Count", "Show how many players are online", true));
   private final ColorSetting labelColor = this.add(new ColorSetting("Label Color", "Colour of the label", -4745985));
   private String label = "";
   private String value = "";

   public ServerAddressHud() {
      super("Server Address", "Shows the current server address", ModuleCategory.HUD, 1.0, 0.0);
   }

   @Override
   protected void refresh() {
      ServerData info = mc.getCurrentServer();
      if (!mc.isLocalServer() && info != null) {
         this.label = "IP ";
         this.value = info.ip;
      } else {
         this.label = "World ";
         this.value = "Singleplayer";
      }

      if (this.playerCount.get() && mc.getConnection() != null) {
         this.value = this.value + "  (" + mc.getConnection().getOnlinePlayers().size() + ")";
      }
   }

   @Override
   public int getWidth() {
      return Fonts.width(this.label) + Fonts.width(this.value) + 8;
   }

   @Override
   public int getHeight() {
      return Fonts.height() + 6;
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      this.drawBackground(context, this.getWidth(), this.getHeight());
      int x = Fonts.draw(context, this.label, 4, 4, this.labelColor.argb(), this.shadow()) - 1;
      Fonts.draw(context, this.value, x, 4, this.textColor.argb(), this.shadow());
   }
}
