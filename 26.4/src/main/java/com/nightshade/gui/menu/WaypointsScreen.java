package com.nightshade.gui.menu;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.GuiDraw;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.waypoint.Waypoint;
import com.nightshade.waypoint.WaypointManager;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public final class WaypointsScreen extends NsMenuScreen {
   private static final int ROW_H = 22;
   @Nullable
   private final Screen parent;
   private EditBox nameField;
   private double scroll;
   private final NsButton add = new NsButton("Add here", NsButton.Style.PRIMARY, this::addHere);
   private final NsButton done = new NsButton("Done", NsButton.Style.SECONDARY, this::onClose);
   private int panelX;
   private int panelY;
   private int panelW;
   private int panelH;
   private int listTop;
   private int listBottom;

   public WaypointsScreen(@Nullable Screen parent) {
      super(Component.literal("Waypoints"));
      this.parent = parent;
   }

   private WaypointManager manager() {
      return NightshadeClient.client().waypoints();
   }

   protected void init() {
      this.layout();
      this.nameField = new EditBox(this.font, this.panelX + 20, this.panelY + this.panelH - 51, this.panelW - 140, 14, Component.literal("Name"));
      this.nameField.setMaxLength(32);
      this.nameField.setBordered(false);
      this.nameField.setTextColor(-1906960);
      this.nameField.setHint(Component.literal("Waypoint name (optional)"));
      this.addWidget(this.nameField);
   }

   private void layout() {
      this.panelW = Math.min(this.width - 32, 600);
      this.panelH = this.height - 4;
      this.panelX = (this.width - this.panelW) / 2;
      this.panelY = 2;
      this.listTop = this.panelY + 42;
      this.listBottom = this.panelY + this.panelH - 64;
      if (this.nameField != null) {
         this.nameField.setX(this.panelX + 20);
         this.nameField.setY(this.panelY + this.panelH - 51);
      }
   }

   private void addHere() {
      Waypoint waypoint = this.manager().addHere(this.nameField.getValue());
      if (waypoint == null) {
         NightshadeClient.client().notifications().warn("Waypoints", "Join a world to add waypoints");
      } else {
         this.nameField.setValue("");
         NightshadeClient.client().notifications().success("Waypoints", "Added " + waypoint.name());
      }
   }

   public void onClose() {
      this.minecraft.gui.setScreen(this.parent);
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.layout();
      this.renderPage(ctx, this.panelX, this.panelX + this.panelW);
      Fonts.draw(ctx, "Waypoints", this.panelX + 16, this.panelY + 12, -1906960, false);
      String world = WaypointManager.currentWorldKey();
      Fonts.draw(
         ctx,
         Fonts.trim(
            world == null ? "Join a world to manage its waypoints" : world.substring(3) + "  -  " + WaypointManager.currentDimension(), this.panelW - 32
         ),
         this.panelX + 16,
         this.panelY + 24,
         Theme.TEXT_DIM,
         false
      );
      List<Waypoint> list = this.manager().current();
      int maxScroll = Math.max(0, list.size() * 24 - (this.listBottom - this.listTop));
      this.scroll = Math.max(0.0, Math.min((double)maxScroll, this.scroll));
      ctx.enableScissor(this.panelX + 8, this.listTop, this.panelX + this.panelW - 8, this.listBottom);
      String dimension = WaypointManager.currentDimension();

      for (int i = 0; i < list.size(); i++) {
         Waypoint w = list.get(i);
         int y = this.listTop + i * 24 - (int)this.scroll;
         int x1 = this.panelX + 12;
         int x2 = this.panelX + this.panelW - 12;
         boolean hovered = mouseY >= this.listTop && mouseY < this.listBottom && RenderUtil.isHovered(mouseX, mouseY, x1, y, x2, y + 22);
         RenderUtil.roundedRect(ctx, x1, y, x2, y + 22, 4, hovered ? Theme.PANEL_HOVER : Theme.PANEL);
         RenderUtil.roundedRect(ctx, x1 + 6, y + 7, x1 + 14, y + 15, 2, w.visible() ? w.color() : ColorUtil.fade(w.color(), 0.3F));
         String distance = this.minecraft.player != null && w.dimension().equals(dimension)
            ? String.format(Locale.ROOT, "  %.0fm", Math.sqrt(this.minecraft.player.distanceToSqr(w.x(), w.y(), w.z())))
            : "  (other dimension)";
         Fonts.draw(
            ctx,
            Fonts.trim(w.name() + "  " + w.x() + ", " + w.y() + ", " + w.z() + distance, x2 - x1 - 120),
            x1 + 20,
            y + 7,
            w.visible() ? -1906960 : Theme.TEXT_DIM,
            false
         );
         int bx = x2 - 6;

         for (String label : new String[]{"Delete", w.visible() ? "Hide" : "Show"}) {
            int bw = GuiDraw.pillWidth(label);
            bx -= bw;
            GuiDraw.pill(
               ctx,
               bx,
               y + 4,
               label,
               14,
               hovered && RenderUtil.isHovered(mouseX, mouseY, bx, y + 4, bx + bw, y + 18),
               label.equals("Delete") ? -25938 : -1906960,
               Theme.SWITCH_OFF
            );
            bx -= 4;
         }
      }

      if (list.isEmpty()) {
         Fonts.drawCentered(ctx, "No waypoints in this world yet", this.width / 2, this.listTop + 16, Theme.TEXT_DIM, false);
      }

      ctx.disableScissor();
      int fy = this.panelY + this.panelH - 56;
      RenderUtil.roundedRect(ctx, this.panelX + 16, fy, this.panelX + this.panelW - 112, fy + 18, 4, this.nameField.isFocused() ? Theme.SELECTED : Theme.PANEL);
      RenderUtil.roundedOutline(ctx, this.panelX + 16, fy, this.panelX + this.panelW - 112, fy + 18, 4, this.nameField.isFocused() ? Theme.accent() : 654311423);
      this.nameField.extractRenderState(ctx);
      this.add.enabled(world != null);
      this.add.render(ctx, this.panelX + this.panelW - 106, fy, 90, 18, mouseX, mouseY);
      this.done.render(ctx, this.panelX + this.panelW - 86, this.panelY + this.panelH - 26, 70, 16, mouseX, mouseY);
      Notifications.renderIfEnabled(ctx);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (!this.add.click(mouseX, mouseY, button) && !this.done.click(mouseX, mouseY, button)) {
         if (RenderUtil.isHovered(
            mouseX, mouseY, this.panelX + 16, this.panelY + this.panelH - 56, this.panelX + this.panelW - 112, this.panelY + this.panelH - 38
         )) {
            this.setFocused(this.nameField);
            this.nameField.setFocused(true);
            return true;
         } else if (button == 0 && !(mouseY < this.listTop) && !(mouseY >= this.listBottom)) {
            List<Waypoint> list = this.manager().current();

            for (int i = 0; i < list.size(); i++) {
               Waypoint w = list.get(i);
               int y = this.listTop + i * 24 - (int)this.scroll;
               if (!(mouseY < y) && !(mouseY >= y + 22)) {
                  int bx = this.panelX + this.panelW - 12 - 6;
                  int deleteW = GuiDraw.pillWidth("Delete");
                  if (mouseX >= bx - deleteW && mouseX < bx) {
                     this.manager().remove(w);
                     return true;
                  }

                  bx -= deleteW + 4;
                  int toggleW = GuiDraw.pillWidth(w.visible() ? "Hide" : "Show");
                  if (mouseX >= bx - toggleW && mouseX < bx) {
                     w.setVisible(!w.visible());
                     this.manager().save();
                  }

                  return true;
               }
            }

            return false;
         } else {
            return false;
         }
      } else {
         return true;
      }
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      this.scroll -= verticalAmount * 18.0;
      return true;
   }

   @Override
   protected boolean onKeyPressed(int keyCode, int scanCode, int modifiers) {
      if (!this.nameField.isFocused() || keyCode != 40 && keyCode != 88) {
         return false;
      } else {
         this.addHere();
         return true;
      }
   }
}
