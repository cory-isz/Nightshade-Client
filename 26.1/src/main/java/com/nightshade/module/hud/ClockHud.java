package com.nightshade.module.hud;

import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.render.Fonts;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class ClockHud extends HudModule {
   private final ModeSetting format = this.add(new ModeSetting("Format", "Clock format", "24h", "24h", "12h"));
   private final BooleanSetting seconds = this.add(new BooleanSetting("Seconds", "Show seconds", false));
   private final BooleanSetting date = this.add(new BooleanSetting("Date", "Show the date", false));
   private final BooleanSetting gameTime = this.add(new BooleanSetting("Game Time", "Also show the in-game time of day", false));
   private String text = "";

   public ClockHud() {
      super("Clock", "Shows the real time (and optionally the in-game time)", ModuleCategory.HUD, 0.5, 0.075);
   }

   @Override
   protected void refresh() {
      String pattern = (this.date.get() ? "EEE d MMM  " : "")
         + (this.format.is("24h") ? "HH:mm" : "h:mm")
         + (this.seconds.get() ? ":ss" : "")
         + (this.format.is("12h") ? " a" : "");
      String value = LocalDateTime.now().format(DateTimeFormatter.ofPattern(pattern, Locale.ROOT));
      if (this.gameTime.get() && mc.level != null) {
         long ticks = (mc.level.getOverworldClockTime() + 6000L) % 24000L;
         value = value + String.format(Locale.ROOT, "  |  Day %02d:%02d", ticks / 1000L, ticks % 1000L * 60L / 1000L);
      }

      this.text = value;
   }

   @Override
   public int getWidth() {
      return Fonts.width(this.text) + 8;
   }

   @Override
   public int getHeight() {
      return Fonts.height() + 6;
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      this.drawBackground(context, this.getWidth(), this.getHeight());
      Fonts.draw(context, this.text, 4, 4, this.textColor.argb(), this.shadow());
   }
}
