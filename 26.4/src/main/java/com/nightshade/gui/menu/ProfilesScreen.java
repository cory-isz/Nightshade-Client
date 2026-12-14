package com.nightshade.gui.menu;

import com.nightshade.NightshadeClient;
import com.nightshade.cosmetic.CloudSync;
import com.nightshade.gui.GuiDraw;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.manager.ProfileManager;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

public final class ProfilesScreen extends NsMenuScreen {
   private static final int ROW_H = 24;
   @Nullable
   private final Screen parent;
   private EditBox nameField;
   private String error;
   private double scroll;
   private List<String> profiles = List.of();
   private final NsButton save = new NsButton("Save current", NsButton.Style.PRIMARY, this::saveCurrent);
   private final NsButton done = new NsButton("Done", NsButton.Style.SECONDARY, this::onClose);
   private final NsButton importCode = new NsButton("Import code", NsButton.Style.SECONDARY, this::importFromClipboard);
   private final NsButton backup = new NsButton("Back up", NsButton.Style.SECONDARY, this::backup);
   private final NsButton restore = new NsButton("Restore", NsButton.Style.SECONDARY, this::restore);
   /** A short profile code: NSP- and 8 letters or digits (no 0/O or 1/I). */
   static final Pattern SHORT_CODE = Pattern.compile("(?i)\\bNSP-([A-HJ-NP-Z2-9]{8})\\b");
   private boolean busy;
   private int panelX;
   private int panelY;
   private int panelW;
   private int panelH;
   private int listTop;
   private int listBottom;

   public ProfilesScreen(@Nullable Screen parent) {
      super(Component.literal("Profiles"));
      this.parent = parent;
   }

   private ProfileManager manager() {
      return NightshadeClient.client().profiles();
   }

   protected void init() {
      this.layout();
      this.nameField = new EditBox(this.font, this.panelX + 20, this.panelY + this.panelH - 51, this.panelW - 140, 14, Component.literal("Profile name"));
      this.nameField.setMaxLength(32);
      this.nameField.setBordered(false);
      this.nameField.setTextColor(-1906960);
      this.nameField.setHint(Component.literal("New profile name"));
      this.addWidget(this.nameField);
      this.refresh();
   }

   /** Back up and Restore sit left of Import code, so only when the panel is wide enough. */
   private boolean cloudRoom() {
      return this.panelW >= 352;
   }

   private void refresh() {
      this.profiles = this.manager().list();
   }

   private void layout() {
      this.panelW = Math.min(this.width - 32, 560);
      this.panelH = this.height - 4;
      this.panelX = (this.width - this.panelW) / 2;
      this.panelY = 2;
      this.listTop = this.panelY + 52;
      this.listBottom = this.panelY + this.panelH - 64;
      if (this.nameField != null) {
         this.nameField.setX(this.panelX + 20);
         this.nameField.setY(this.panelY + this.panelH - 51);
         this.nameField.setWidth(this.panelW - 140);
      }
   }

   private void saveCurrent() {
      String name = this.nameField.getValue().trim();
      String result = this.manager().save(name);
      if (result != null) {
         this.error = result;
      } else {
         this.error = null;
         this.nameField.setValue("");
         NightshadeClient.client().notifications().success("Profiles", "Saved '" + name + "'");
         this.refresh();
      }
   }

   private void share(String name) {
      String code = this.manager().shareCode(name);
      if (code == null) {
         this.error = "Couldn't read '" + name + "'";
      } else if (CloudSync.online() && !this.busy) {
         // signed in: a short code, falling back to the long one if the service can't be reached
         this.busy = true;
         CloudSync.shareProfile(code, shortCode -> {
            this.busy = false;
            if (shortCode != null) {
               this.minecraft.keyboardHandler.setClipboard("NSP-" + shortCode);
               this.error = null;
               NightshadeClient.client().notifications().success("Profiles", "Share code for '" + name + "' copied: NSP-" + shortCode);
            } else {
               this.copyLong(name, code);
            }
         });
      } else {
         this.copyLong(name, code);
      }
   }

   private void copyLong(String name, String code) {
      this.minecraft.keyboardHandler.setClipboard(code);
      this.error = null;
      NightshadeClient.client().notifications().success("Profiles", "Share code for '" + name + "' copied (" + code.length() + " characters)");
   }

   private void importFromClipboard() {
      String clip = this.minecraft.keyboardHandler.getClipboard();
      Matcher m = SHORT_CODE.matcher(clip == null ? "" : clip);
      if (m.find() && ProfileManager.codeBodyOf(clip) == null) {
         if (!this.busy) {
            this.busy = true;
            CloudSync.fetchShared(m.group(1).toUpperCase(java.util.Locale.ROOT), longCode -> {
               this.busy = false;
               if (longCode == null) {
                  this.error = "No profile with that code - check it, or ask for the long code";
               } else {
                  this.finishImport(this.manager().importCode(longCode));
               }
            });
         }
      } else {
         this.finishImport(this.manager().importCode(clip));
      }
   }

   private void backup() {
      if (this.busy) {
         return;
      }

      String blob = this.manager().backupBlob();
      if (blob == null) {
         this.error = "Couldn't build the backup";
         return;
      }

      this.busy = true;
      CloudSync.uploadBackup(blob, error -> {
         this.busy = false;
         this.error = error;
         if (error == null) {
            this.manager().linkCloud();
            NightshadeClient.client().notifications().success("Cloud backup", "Settings and profiles saved to your Nightshade account");
         }
      });
   }

   private void restore() {
      if (this.busy) {
         return;
      }

      if (!CloudSync.online()) {
         this.error = "Sign in to Nightshade first (Wardrobe)";
         return;
      }

      this.busy = true;
      CloudSync.fetchBackup(r -> {
         this.busy = false;
         if (r == null) {
            this.error = "Couldn't reach Nightshade - try again in a moment";
         } else if (!r.has("data") || !r.get("data").isJsonPrimitive()) {
            this.error = "No backup yet - press Back up first";
         } else {
            String data = r.get("data").getAsString();
            long when = r.has("updated") ? r.get("updated").getAsLong() : 0L;
            String date = when > 0L ? new java.text.SimpleDateFormat("d MMM yyyy, HH:mm").format(new java.util.Date(when)) : "earlier";
            this.minecraft.gui.setScreen(new ConfirmScreen(confirmed -> {
               if (confirmed) {
                  String error = this.manager().restoreBlob(data);
                  this.error = error;
                  if (error == null) {
                     NightshadeClient.client().notifications().success("Cloud backup", "Settings and profiles restored");
                  }
               }

               this.minecraft.gui.setScreen(this);
               this.refresh();
            }, Component.literal("Restore your backup from " + date + "?"), Component.literal("This replaces your current settings, and saved profiles with the same names. Your keybinds stay as they are.")));
         }
      });
   }

   private void finishImport(ProfileManager.Imported r) {
      if (r.error() != null) {
         this.error = r.error();
      } else {
         this.error = null;
         NightshadeClient.client().notifications().success("Profiles", "Imported '" + r.name() + "' - press Load to use it");
         this.refresh();
      }
   }

   private void load(String name) {
      if (this.manager().load(name)) {
         NightshadeClient.client().notifications().success("Profiles", "Loaded '" + name + "'");
      }
   }

   private void delete(String name) {
      this.minecraft.gui.setScreen(new ConfirmScreen(confirmed -> {
         if (confirmed) {
            this.manager().delete(name);
         }

         this.minecraft.gui.setScreen(this);
         this.refresh();
      }, Component.literal("Delete profile '" + name + "'?"), Component.literal("Server links to this profile are removed too.")));
   }

   private void toggleLink(String name) {
      String server = ProfileManager.currentServerAddress();
      if (server != null) {
         boolean linked = name.equalsIgnoreCase(this.manager().profileForServer(server));
         this.manager().linkServer(server, linked ? null : name);
         NightshadeClient.client().notifications().info("Profiles", linked ? "Unlinked from " + server : "'" + name + "' now loads on " + server);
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
      RenderUtil.horizontalGradient(ctx, this.panelX + 10, this.panelY, this.panelX + this.panelW / 2, this.panelY + 1, 0, Theme.accent());
      RenderUtil.horizontalGradient(ctx, this.panelX + this.panelW / 2, this.panelY, this.panelX + this.panelW - 10, this.panelY + 1, Theme.accent(), 0);
      Fonts.draw(ctx, "Profiles", this.panelX + 16, this.panelY + 12, -1906960, false);
      String server = ProfileManager.currentServerAddress();
      String game = this.manager().currentGame();
      String sub = server == null
         ? "Saved setups: modules, settings and HUD layout (your keybinds stay the same)"
         : "On "
            + server
            + (this.manager().profileForServer(server) != null ? "  -  linked: " + this.manager().profileForServer(server) : "")
            + (
               game != null
                  ? "  -  playing " + game + (this.manager().profileForGame(game) != null ? " (" + this.manager().profileForGame(game) + ")" : "")
                  : ""
            );
      Fonts.draw(ctx, Fonts.trim(sub, this.panelW - 32), this.panelX + 16, this.panelY + 24, Theme.TEXT_DIM, false);
      Map<String, String> links = this.manager().serverProfiles();
      Map<String, String> games = this.manager().gameProfiles();
      if (!links.isEmpty() || !games.isEmpty()) {
         StringBuilder line = new StringBuilder();
         if (!links.isEmpty()) {
            line.append(links.size()).append(" server link").append(links.size() == 1 ? "" : "s").append(": ").append(String.join(", ", links.keySet()));
         }

         if (!games.isEmpty()) {
            List<String> g = new ArrayList<>();
            games.forEach((k, v) -> g.add(k + " > " + v));
            line.append(line.length() > 0 ? "   " : "").append("Games: ").append(String.join(", ", g));
         }

         Fonts.draw(ctx, Fonts.trim(line.toString(), this.panelW - 32), this.panelX + 16, this.panelY + 36, Theme.TEXT_DIM, false);
      }

      String tooltip = this.renderList(ctx, mouseX, mouseY, server);
      int fy = this.panelY + this.panelH - 56;
      RenderUtil.roundedRect(ctx, this.panelX + 16, fy, this.panelX + this.panelW - 112, fy + 18, 4, this.nameField.isFocused() ? Theme.SELECTED : Theme.PANEL);
      RenderUtil.roundedOutline(ctx, this.panelX + 16, fy, this.panelX + this.panelW - 112, fy + 18, 4, this.nameField.isFocused() ? Theme.accent() : 654311423);
      this.nameField.extractRenderState(ctx);
      this.save.render(ctx, this.panelX + this.panelW - 106, fy, 90, 18, mouseX, mouseY);
      if (this.error != null) {
         Fonts.draw(ctx, this.error, this.panelX + 16, fy + 21, -41862, false);
      }

      this.done.render(ctx, this.panelX + this.panelW - 86, this.panelY + this.panelH - 26, 70, 16, mouseX, mouseY);
      this.importCode.render(ctx, this.panelX + this.panelW - 182, this.panelY + this.panelH - 26, 90, 16, mouseX, mouseY);
      if (this.cloudRoom()) {
         this.backup.render(ctx, this.panelX + 16, this.panelY + this.panelH - 26, 72, 16, mouseX, mouseY);
         this.restore.render(ctx, this.panelX + 92, this.panelY + this.panelH - 26, 72, 16, mouseX, mouseY);
      }
      Notifications.renderIfEnabled(ctx);
      if (tooltip != null) {
         GuiDraw.tooltip(ctx, tooltip, mouseX, mouseY, this.width, this.height);
      }
   }

   private String renderList(GuiGraphicsExtractor ctx, int mouseX, int mouseY, @Nullable String server) {
      int maxScroll = Math.max(0, this.profiles.size() * 27 - (this.listBottom - this.listTop));
      this.scroll = Math.max(0.0, Math.min((double)maxScroll, this.scroll));
      if (this.profiles.isEmpty()) {
         Fonts.drawCentered(ctx, "No profiles yet - name your current setup below and save it", this.width / 2, this.listTop + 20, Theme.TEXT_DIM, false);
         return null;
      } else {
         String tooltip = null;
         ctx.enableScissor(this.panelX + 8, this.listTop, this.panelX + this.panelW - 8, this.listBottom);

         for (int i = 0; i < this.profiles.size(); i++) {
            String name = this.profiles.get(i);
            int y = this.listTop + i * 27 - (int)this.scroll;
            int x1 = this.panelX + 12;
            int x2 = this.panelX + this.panelW - 12;
            boolean hovered = mouseY >= this.listTop && mouseY < this.listBottom && RenderUtil.isHovered(mouseX, mouseY, x1, y, x2, y + 24);
            RenderUtil.roundedRect(ctx, x1, y, x2, y + 24, 5, hovered ? Theme.PANEL_HOVER : Theme.PANEL);
            boolean linked = server != null && name.equalsIgnoreCase(this.manager().profileForServer(server));
            RenderUtil.roundedOutline(ctx, x1, y, x2, y + 24, 5, linked ? ColorUtil.withAlpha(Theme.accent(), 192) : 654311423);
            boolean gameLinked = this.manager().currentGame() != null && name.equalsIgnoreCase(this.manager().profileForGame(this.manager().currentGame()));
            if (gameLinked) {
               RenderUtil.roundedOutline(ctx, x1, y, x2, y + 24, 5, ColorUtil.withAlpha(Theme.accentLight(), 192));
            }

            Fonts.draw(ctx, Fonts.trim(name, x2 - x1 - (this.manager().currentGame() != null ? 280 : 190)), x1 + 8, y + 8, -1906960, false);
            int bx = x2 - 6;

            for (String label : this.actions(server, linked, name)) {
               int w = GuiDraw.pillWidth(label);
               bx -= w;
               boolean h = hovered && RenderUtil.isHovered(mouseX, mouseY, bx, y + 5, bx + w, y + 19);
               GuiDraw.pill(ctx, bx, y + 5, label, 14, h, label.equals("Delete") ? -25938 : -1906960, label.equals("Load") ? Theme.SELECTED : Theme.SWITCH_OFF);
               if (h && label.startsWith("Link")) {
                  tooltip = "Load this profile automatically whenever you join " + server;
               } else if (h && label.equals("Share")) {
                  tooltip = "Copy a share code for this profile - friends paste it with Import code";
               } else if (h && label.startsWith("For ")) {
                  tooltip = "Load this profile automatically whenever you play " + this.manager().currentGame() + " (on any server)";
               }

               bx -= 4;
            }
         }

         ctx.disableScissor();
         return tooltip;
      }
   }

   private List<String> actions(@Nullable String server, boolean linked, String name) {
      List<String> out = new ArrayList<>(List.of("Delete", "Share"));
      if (server != null) {
         out.add(linked ? "Unlink" : "Link");
      }

      String game = this.manager().currentGame();
      if (game != null) {
         out.add(name.equalsIgnoreCase(this.manager().profileForGame(game)) ? "Unlink game" : "For " + game);
      }

      out.add("Load");
      return out;
   }

   private void toggleGame(String name) {
      String game = this.manager().currentGame();
      if (game != null) {
         boolean linked = name.equalsIgnoreCase(this.manager().profileForGame(game));
         this.manager().linkGame(game, linked ? null : name);
         NightshadeClient.client()
            .notifications()
            .info("Profiles", linked ? "'" + name + "' no longer loads for " + game : "'" + name + "' now loads whenever you play " + game);
      }
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (!this.save.click(mouseX, mouseY, button)
         && !this.done.click(mouseX, mouseY, button)
         && !this.importCode.click(mouseX, mouseY, button)
         && !(this.cloudRoom() && (this.backup.click(mouseX, mouseY, button) || this.restore.click(mouseX, mouseY, button)))) {
         if (button == 0 && !(mouseY < this.listTop) && !(mouseY >= this.listBottom)) {
            String server = ProfileManager.currentServerAddress();

            for (int i = 0; i < this.profiles.size(); i++) {
               String name = this.profiles.get(i);
               int y = this.listTop + i * 27 - (int)this.scroll;
               int x2 = this.panelX + this.panelW - 12;
               if (!(mouseY < y) && !(mouseY >= y + 24)) {
                  boolean linked = server != null && name.equalsIgnoreCase(this.manager().profileForServer(server));
                  int bx = x2 - 6;

                  for (String label : this.actions(server, linked, name)) {
                     int w = GuiDraw.pillWidth(label);
                     bx -= w;
                     if (RenderUtil.isHovered(mouseX, mouseY, bx, y + 5, bx + w, y + 19)) {
                        switch (label) {
                           case "Load":
                              this.load(name);
                              break;
                           case "Delete":
                              this.delete(name);
                              break;
                           case "Share":
                              this.share(name);
                              break;
                           case "Link":
                           case "Unlink":
                              this.toggleLink(name);
                              break;
                           default:
                              this.toggleGame(name);
                        }

                        return true;
                     }

                     bx -= 4;
                  }

                  return true;
               }
            }

            return false;
         } else {
            boolean inField = RenderUtil.isHovered(
               mouseX, mouseY, this.panelX + 16, this.panelY + this.panelH - 56, this.panelX + this.panelW - 112, this.panelY + this.panelH - 38
            );
            if (inField) {
               this.setFocused(this.nameField);
               this.nameField.setFocused(true);
               return true;
            } else {
               return false;
            }
         }
      } else {
         return true;
      }
   }

   public void shareForTest(String name) {
      this.share(name);
   }

   public void importForTest() {
      this.importFromClipboard();
   }

   @Nullable
   public String errorForTest() {
      return this.error;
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
         this.saveCurrent();
         return true;
      }
   }
}
