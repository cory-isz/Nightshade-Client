package com.nightshade.module.hud;

import com.nightshade.hud.HudPlaceholders;
import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.TextSetting;
import com.nightshade.render.Fonts;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class CustomTextHud extends HudModule {
   private final TextSetting line1 = this.add(
      new TextSetting("Line 1", "Text to show. Placeholders: " + String.join(", ", braces()), "{fps} fps  {ping} ms", 64)
   );
   private final TextSetting line2 = this.add(new TextSetting("Line 2", "Optional second line (leave empty to hide)", "", 64));
   private final TextSetting line3 = this.add(new TextSetting("Line 3", "Optional third line (leave empty to hide)", "", 64));
   private final String[] lines = new String[3];
   private int count;
   private int width;

   public CustomTextHud() {
      super("Custom Text", "Your own HUD text with placeholders like {fps}, {ping}, {x} {y} {z}, {time} and {server}", ModuleCategory.HUD, 0.0, 0.32);
   }

   private static List<String> braces() {
      List<String> out = new ArrayList<>();

      for (String k : HudPlaceholders.HELP.keySet()) {
         out.add("{" + k + "}");
      }

      return out;
   }

   @Override
   public boolean shouldRender() {
      return mc.player != null && mc.level != null;
   }

   @Override
   protected void refresh() {
      this.count = 0;
      this.width = 0;

      for (TextSetting s : new TextSetting[]{this.line1, this.line2, this.line3}) {
         String raw = s.get();
         if (raw != null && !raw.isBlank()) {
            String v = HudPlaceholders.apply(raw);
            this.lines[this.count++] = v;
            this.width = Math.max(this.width, Fonts.width(v));
         }
      }
   }

   public List<String> linesForTest() {
      this.refresh();
      return Arrays.asList(this.lines).subList(0, this.count);
   }

   public void setLinesForTest(String a, String b, String c) {
      this.line1.set(a);
      this.line2.set(b);
      this.line3.set(c);
   }

   @Override
   public int getWidth() {
      return Math.max(20, this.width + 8);
   }

   @Override
   public int getHeight() {
      return Math.max(1, this.count) * (Fonts.height() + 2) + 4;
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      if (this.count == 0) {
         this.refresh();
      }

      this.drawBackground(context, this.getWidth(), this.getHeight());

      for (int i = 0; i < this.count; i++) {
         Fonts.draw(context, this.lines[i], 4, 4 + i * (Fonts.height() + 2), this.textColor.argb(), this.shadow());
      }
   }
}
