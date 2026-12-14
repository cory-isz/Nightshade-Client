package com.nightshade.gui.menu;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.Screens;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Nightshade 2: a short tour of the five things new players look for first. Shown once after setup; Options can show it again. */
public final class TourScreen extends NsMenuScreen {
   static final String[][] STEPS = {
      {"Modules", "Press Right Shift in game to open the Modules menu. Every feature is a card: click to turn it on, and the gear opens its settings.", "Right Shift"},
      {"Your HUD", "Open the Modules menu and press Edit HUD. Drag things where you want them, or pick a ready-made layout.", "Right Shift, then Edit HUD"},
      {"Wardrobe and Shop", "Try on wings, hats, capes and pets in the Wardrobe. You earn points just by playing, and other Nightshade players see what you wear.", "Main menu, Wardrobe"},
      {"Play with friends", "Press O in game to open Friends. Add people, see which server your friends are on, and join or invite them in one click.", "O"},
      {"Make it yours", "Options has themes, fonts and Accessibility: bigger text, colour-blind friendly colours and Reduce Motion.", "Main menu, Options"}
   };
   private final Screen next;
   private int step;
   private final NsButton back = new NsButton("Back", NsButton.Style.SECONDARY, () -> this.step = Math.max(0, this.step - 1));
   private final NsButton forward = new NsButton("Next", NsButton.Style.PRIMARY, this::advance);
   private final NsButton skip = new NsButton("Skip tour", NsButton.Style.GHOST, this::onClose);

   public TourScreen(Screen next) {
      super(Component.literal("Welcome tour"));
      this.next = next;
   }

   /** The tour once for new players (set up after 2.0), otherwise the menu. */
   public static Screen orMenu(Screen menu) {
      var config = NightshadeClient.client().config();
      return config.hasFlag("tourDue") && !config.hasFlag("tourDone") ? new TourScreen(menu) : menu;
   }

   private void advance() {
      if (this.step < STEPS.length - 1) {
         this.step++;
      } else {
         this.onClose();
      }
   }

   public void onClose() {
      NightshadeClient.client().config().setFlag("tourDone");
      Screens.open(this.next);
   }

   static List<String> wrap(String text, int width) {
      List<String> out = new ArrayList<>();
      StringBuilder line = new StringBuilder();
      for (String word : text.split(" ")) {
         String tryLine = line.isEmpty() ? word : line + " " + word;
         if (Fonts.width(tryLine) > width && !line.isEmpty()) {
            out.add(line.toString());
            line = new StringBuilder(word);
         } else {
            line = new StringBuilder(tryLine);
         }
      }

      if (!line.isEmpty()) {
         out.add(line.toString());
      }

      return out;
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      int w = Math.min(320, this.width - 40);
      int x1 = (this.width - w) / 2;
      int x2 = x1 + w;
      this.renderPage(ctx, x1 - 12, x2 + 12);
      String[] s = STEPS[this.step];
      List<String> body = wrap(s[1], w - 24);
      int h = 62 + body.size() * 12 + 34;
      int y1 = Math.max(20, (this.height - h) / 2);
      RenderUtil.roundedRect(ctx, x1, y1, x2, y1 + h, 8, Theme.PANEL);
      RenderUtil.roundedOutline(ctx, x1, y1, x2, y1 + h, 8, Theme.accent());
      Fonts.draw(ctx, "Step " + (this.step + 1) + " of " + STEPS.length, x1 + 12, y1 + 10, Theme.accentLight(), false);
      Fonts.draw(ctx, s[0], x1 + 12, y1 + 24, -1, true);
      int y = y1 + 42;
      for (String line : body) {
         Fonts.draw(ctx, line, x1 + 12, y, Theme.TEXT_MUTED, false);
         y += 12;
      }

      int kw = Fonts.width(s[2]) + 12;
      RenderUtil.roundedRect(ctx, x1 + 12, y + 4, x1 + 12 + kw, y + 18, 4, Theme.SELECTED);
      Fonts.draw(ctx, s[2], x1 + 18, y + 7, -1, false);
      for (int i = 0; i < STEPS.length; i++) {
         int dx = x1 + w / 2 - STEPS.length * 5 + i * 10;
         RenderUtil.roundedRect(ctx, dx, y1 + h - 10, dx + 6, y1 + h - 6, 2, i == this.step ? Theme.accentLight() : Theme.SWITCH_OFF);
      }

      int by = y1 + h + 8;
      this.forward.label(this.step == STEPS.length - 1 ? "Let's play" : "Next");
      this.forward.render(ctx, x2 - 80, by, 80, 18, mouseX, mouseY);
      if (this.step > 0) {
         this.back.render(ctx, x2 - 166, by, 80, 18, mouseX, mouseY);
      }

      this.skip.render(ctx, x1, by, 80, 18, mouseX, mouseY);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      return this.forward.click(mouseX, mouseY, button) || this.step > 0 && this.back.click(mouseX, mouseY, button) || this.skip.click(mouseX, mouseY, button);
   }

   public int stepForTest() {
      return this.step;
   }

   public void nextForTest() {
      this.advance();
   }
}
