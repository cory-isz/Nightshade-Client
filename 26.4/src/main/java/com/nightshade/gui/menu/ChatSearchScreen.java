package com.nightshade.gui.menu;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.mixin.accessor.ChatHudAccess;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.render.Fonts;
import com.nightshade.render.PixelIcons;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public final class ChatSearchScreen extends NsMenuScreen {
   private static final int ROW_H = 13;
   @Nullable
   private final Screen parent;
   private EditBox query;
   private List<String> results = new ArrayList<>();
   private double scroll;
   private final NsButton done = new NsButton("Done", NsButton.Style.SECONDARY, this::onClose);
   private int panelX;
   private int panelY;
   private int panelW;
   private int panelH;
   private int listTop;
   private int listBottom;

   public ChatSearchScreen(@Nullable Screen parent) {
      super(Component.literal("Chat Search"));
      this.parent = parent;
   }

   protected void init() {
      this.layout();
      this.query = new EditBox(this.font, this.panelX + 26, this.panelY + 33, this.panelW - 52, 14, Component.literal("Search"));
      this.query.setBordered(false);
      this.query.setTextColor(-1906960);
      this.query.setHint(Component.literal("Search chat..."));
      this.query.setResponder(text -> this.search());
      this.addWidget(this.query);
      this.setInitialFocus(this.query);
      this.search();
   }

   private void layout() {
      this.panelW = Math.min(this.width - 16, 520);
      this.panelH = Math.min(this.height - 16, 340);
      this.panelX = (this.width - this.panelW) / 2;
      this.panelY = (this.height - this.panelH) / 2;
      this.listTop = this.panelY + 54;
      this.listBottom = this.panelY + this.panelH - 30;
   }

   private void search() {
      String needle = this.query == null ? "" : this.query.getValue().toLowerCase(Locale.ROOT).trim();
      this.results = new ArrayList<>();

      for (GuiMessage line : ((ChatHudAccess)this.minecraft.gui.hud.getChat()).nightshade$getMessages()) {
         String text = line.content().getString();
         if (needle.isEmpty() || text.toLowerCase(Locale.ROOT).contains(needle)) {
            this.results.add(text);
         }
      }

      this.scroll = 0.0;
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.layout();
      RenderUtil.roundedRect(ctx, this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + this.panelH, 8, Theme.BACKGROUND);
      RenderUtil.roundedOutline(ctx, this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + this.panelH, 8, 654311423);
      Fonts.draw(ctx, "Chat Search", this.panelX + 14, this.panelY + 12, -1906960, false);
      Fonts.draw(
         ctx,
         this.results.size() + " messages  -  click one to copy it",
         this.panelX + 14 + Fonts.width("Chat Search") + 10,
         this.panelY + 12,
         Theme.TEXT_DIM,
         false
      );
      RenderUtil.roundedRect(
         ctx, this.panelX + 12, this.panelY + 29, this.panelX + this.panelW - 12, this.panelY + 46, 4, this.query.isFocused() ? Theme.SELECTED : Theme.PANEL
      );
      RenderUtil.roundedOutline(
         ctx, this.panelX + 12, this.panelY + 29, this.panelX + this.panelW - 12, this.panelY + 46, 4, this.query.isFocused() ? Theme.accent() : 654311423
      );
      PixelIcons.search(ctx, this.panelX + 16, this.panelY + 34, Theme.TEXT_DIM);
      this.query.extractRenderState(ctx);
      int maxScroll = Math.max(0, this.results.size() * 13 - (this.listBottom - this.listTop));
      this.scroll = Math.max(0.0, Math.min((double)maxScroll, this.scroll));
      ctx.enableScissor(this.panelX + 8, this.listTop, this.panelX + this.panelW - 8, this.listBottom);

      for (int i = 0; i < this.results.size(); i++) {
         int y = this.listTop + i * 13 - (int)this.scroll;
         if (y + 13 >= this.listTop && y <= this.listBottom) {
            boolean hovered = mouseY >= this.listTop
               && mouseY < this.listBottom
               && RenderUtil.isHovered(mouseX, mouseY, this.panelX + 12, y, this.panelX + this.panelW - 12, y + 13);
            if (hovered) {
               RenderUtil.roundedRect(ctx, this.panelX + 12, y, this.panelX + this.panelW - 12, y + 13, 2, Theme.PANEL_HOVER);
            }

            Fonts.draw(ctx, Fonts.trim(this.results.get(i), this.panelW - 32), this.panelX + 16, y + 2, hovered ? -1906960 : Theme.TEXT_MUTED, false);
         }
      }

      if (this.results.isEmpty()) {
         Fonts.drawCentered(ctx, "No messages match", this.width / 2, this.listTop + 16, Theme.TEXT_DIM, false);
      }

      ctx.disableScissor();
      this.done.render(ctx, this.panelX + this.panelW - 82, this.panelY + this.panelH - 24, 70, 16, mouseX, mouseY);
      Notifications.renderIfEnabled(ctx);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (this.done.click(mouseX, mouseY, button)) {
         return true;
      } else {
         if (button == 0 && mouseY >= this.listTop && mouseY < this.listBottom) {
            int index = (int)((mouseY - this.listTop + this.scroll) / 13.0);
            if (index >= 0 && index < this.results.size()) {
               this.minecraft.keyboardHandler.setClipboard(this.results.get(index));
               NightshadeClient.client().notifications().success("Chat Search", "Message copied");
               return true;
            }
         }

         return false;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      this.scroll -= verticalAmount * 13.0 * 3.0;
      return true;
   }

   public void setQueryForTest(String text) {
      this.query.setValue(text);
   }

   public List<String> resultsForTest() {
      return this.results;
   }
}
