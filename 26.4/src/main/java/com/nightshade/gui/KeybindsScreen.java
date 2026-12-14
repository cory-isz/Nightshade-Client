package com.nightshade.gui;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.menu.NsMenuScreen;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.input.Keybind;
import com.nightshade.module.BindMode;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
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
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public final class KeybindsScreen extends NsMenuScreen {
   private static final int ROW_H = 18;
   @Nullable
   private final Screen parent;
   private EditBox filter;
   private boolean showUnbound;
   @Nullable
   private Module binding;
   private double scroll;
   private List<Module> rows = new ArrayList<>();
   private final NsButton unboundToggle = new NsButton("Show unbound: Off", NsButton.Style.GHOST, this::toggleUnbound);
   private final NsButton done = new NsButton("Done", NsButton.Style.PRIMARY, this::onClose);
   private int panelX;
   private int panelY;
   private int panelW;
   private int panelH;
   private int listTop;
   private int listBottom;

   public KeybindsScreen(@Nullable Screen parent) {
      super(Component.literal("Keybinds"));
      this.parent = parent;
   }

   protected void init() {
      this.layout();
      this.filter = new EditBox(this.font, this.panelX + 26, this.panelY + 33, 150, 14, Component.literal("Filter"));
      this.filter.setBordered(false);
      this.filter.setTextColor(-1906960);
      this.filter.setHint(Component.literal("Filter modules..."));
      this.filter.setResponder(text -> this.rebuild());
      this.addWidget(this.filter);
      this.rebuild();
   }

   private void layout() {
      this.panelW = Math.min(this.width - 16, 460);
      this.panelH = Math.min(this.height - 16, 340);
      this.panelX = (this.width - this.panelW) / 2;
      this.panelY = (this.height - this.panelH) / 2;
      this.listTop = this.panelY + 54;
      this.listBottom = this.panelY + this.panelH - 30;
      if (this.filter != null) {
         this.filter.setX(this.panelX + 26);
         this.filter.setY(this.panelY + 34);
      }
   }

   private void toggleUnbound() {
      this.showUnbound = !this.showUnbound;
      this.unboundToggle.label(this.showUnbound ? "Show unbound: On" : "Show unbound: Off");
      this.rebuild();
   }

   private void rebuild() {
      String query = this.filter == null ? "" : this.filter.getValue().trim().toLowerCase(Locale.ROOT);
      this.rows = new ArrayList<>();

      for (Module module : NightshadeClient.client().modules().getModules()) {
         if ((this.showUnbound || module.getKeybind().isBound()) && (query.isEmpty() || module.getName().toLowerCase(Locale.ROOT).contains(query))) {
            this.rows.add(module);
         }
      }

      this.rows
         .sort(
            (a, b) -> a.getCategory() != b.getCategory()
               ? a.getCategory().compareTo(b.getCategory())
               : String.CASE_INSENSITIVE_ORDER.compare(a.getName(), b.getName())
         );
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
      Fonts.draw(ctx, "Keybinds", this.panelX + 14, this.panelY + 12, -1906960, false);
      int conflicts = 0;

      for (Module module : NightshadeClient.client().modules().getModules()) {
         if (!NightshadeClient.client().keybinds().getConflicts(module).isEmpty()) {
            conflicts++;
         }
      }

      String summary = this.binding != null
         ? "Press a key or mouse button for " + this.binding.getName() + " (Esc cancel, Del clear)"
         : (conflicts == 0 ? "No conflicts" : conflicts + " modules share a key with another module");
      Fonts.draw(
         ctx,
         Fonts.trim(summary, this.panelW - 28 - 84),
         this.panelX + 14 + 84,
         this.panelY + 12,
         this.binding != null ? Theme.accentLight() : (conflicts == 0 ? -10754917 : -14249),
         false
      );
      RenderUtil.roundedRect(
         ctx, this.panelX + 12, this.panelY + 29, this.panelX + 182, this.panelY + 46, 4, this.filter.isFocused() ? Theme.SELECTED : Theme.PANEL
      );
      RenderUtil.roundedOutline(
         ctx, this.panelX + 12, this.panelY + 29, this.panelX + 182, this.panelY + 46, 4, this.filter.isFocused() ? Theme.accent() : 654311423
      );
      PixelIcons.search(ctx, this.panelX + 16, this.panelY + 34, Theme.TEXT_DIM);
      this.filter.extractRenderState(ctx);
      int tw = this.unboundToggle.preferredWidth();
      this.unboundToggle.render(ctx, this.panelX + this.panelW - 12 - tw, this.panelY + 29, tw, 17, mouseX, mouseY);
      int maxScroll = Math.max(0, this.rows.size() * 18 - (this.listBottom - this.listTop));
      this.scroll = Math.max(0.0, Math.min((double)maxScroll, this.scroll));
      ctx.enableScissor(this.panelX + 8, this.listTop, this.panelX + this.panelW - 8, this.listBottom);
      ModuleCategory lastCategory = null;

      for (int i = 0; i < this.rows.size(); i++) {
         Module modulex = this.rows.get(i);
         int y = this.listTop + i * 18 - (int)this.scroll;
         if (y + 18 >= this.listTop && y <= this.listBottom) {
            int x1 = this.panelX + 12;
            int x2 = this.panelX + this.panelW - 12;
            boolean hovered = mouseY >= this.listTop && mouseY < this.listBottom && RenderUtil.isHovered(mouseX, mouseY, x1, y, x2, y + 18 - 2);
            RenderUtil.roundedRect(ctx, x1, y, x2, y + 18 - 2, 3, hovered ? Theme.PANEL_HOVER : Theme.PANEL);
            if (modulex.getCategory() != lastCategory) {
               lastCategory = modulex.getCategory();
            }

            String category = modulex.getCategory().displayName();
            Fonts.draw(ctx, category, x1 + 6, y + 4, Theme.TEXT_DIM, false);
            Fonts.draw(ctx, Fonts.trim(modulex.getName(), 150), x1 + 74, y + 4, -1906960, false);
            String mode = !modulex.isToggleable() ? "Action" : (modulex.getBindMode() == BindMode.HOLD ? "Hold" : "Toggle");
            Fonts.draw(ctx, mode, x2 - 170, y + 4, Theme.TEXT_DIM, false);
            boolean conflict = !NightshadeClient.client().keybinds().getConflicts(modulex).isEmpty();
            String bind = this.binding == modulex ? "..." : modulex.getKeybind().displayName();
            int bw = Math.max(60, GuiDraw.pillWidth(bind));
            int bx = x2 - 6 - bw;
            boolean bh = hovered && RenderUtil.isHovered(mouseX, mouseY, bx, y + 1, bx + bw, y + 14);
            RenderUtil.roundedRect(ctx, bx, y + 1, bx + bw, y + 14, 3, this.binding == modulex ? Theme.SELECTED : (bh ? Theme.PANEL_HOVER : Theme.SWITCH_OFF));
            Fonts.drawCentered(ctx, bind, bx + bw / 2, y + 4, conflict ? -14249 : (modulex.getKeybind().isBound() ? -1906960 : Theme.TEXT_DIM), false);
         }
      }

      if (this.rows.isEmpty()) {
         Fonts.drawCentered(
            ctx,
            this.showUnbound ? "No modules match" : "No keybinds set - turn on 'Show unbound' to assign some",
            this.width / 2,
            this.listTop + 16,
            Theme.TEXT_DIM,
            false
         );
      }

      ctx.disableScissor();
      this.done.render(ctx, this.panelX + this.panelW - 82, this.panelY + this.panelH - 24, 70, 16, mouseX, mouseY);
      Notifications.renderIfEnabled(ctx);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (this.binding != null) {
         if (button >= 2) {
            this.assign(Keybind.mouse(button));
         } else {
            this.binding = null;
         }

         return true;
      } else if (!this.done.click(mouseX, mouseY, button) && !this.unboundToggle.click(mouseX, mouseY, button)) {
         if (RenderUtil.isHovered(mouseX, mouseY, this.panelX + 12, this.panelY + 29, this.panelX + 182, this.panelY + 46)) {
            this.setFocused(this.filter);
            this.filter.setFocused(true);
            return true;
         } else {
            this.filter.setFocused(false);
            if (button == 0 && mouseY >= this.listTop && mouseY < this.listBottom) {
               int index = (int)((mouseY - this.listTop + this.scroll) / 18.0);
               if (index >= 0 && index < this.rows.size()) {
                  this.binding = this.rows.get(index);
                  return true;
               }
            }

            return false;
         }
      } else {
         return true;
      }
   }

   private void assign(Keybind bind) {
      Module module = this.binding;
      this.binding = null;
      if (module != null) {
         NightshadeClient.client().keybinds().assign(module, bind);
         this.rebuild();
      }
   }

   @Override
   protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
      if (this.binding != null) {
         switch (keyCode) {
            case 41:
               this.binding = null;
               break;
            case 42:
            case 76:
               this.assign(Keybind.NONE);
               break;
            default:
               this.assign(Keybind.key(keyCode));
         }

         return true;
      } else {
         return false;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      this.scroll -= verticalAmount * 18.0;
      return true;
   }
}
