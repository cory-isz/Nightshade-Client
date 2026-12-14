package com.nightshade.gui.menu;

import com.mojang.blaze3d.Blaze3D;

import com.nightshade.NightshadeClient;
import com.nightshade.gui.GuiDraw;
import com.nightshade.gui.widget.NsButton;
import com.nightshade.module.interfaces.Notifications;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.PixelIcons;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import com.nightshade.util.PackMeta;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackRepository;
import org.jetbrains.annotations.Nullable;

/** Nightshade pack manager: search, favourites, folders and one-click pack sets. Changes apply when the screen closes. */
public final class PacksScreen extends NsMenuScreen {
   private static final int ROW_H = 24;
   private static final String[] SUGGESTED_FOLDERS = new String[]{"PvP", "Survival", "Textures", "Sounds"};
   @Nullable
   private final Screen parent;
   private final List<String> selected = new ArrayList<>();
   private final List<String> startSelected = new ArrayList<>();
   private final List<Object[]> chipRects = new ArrayList<>();
   private final List<Object[]> setRects = new ArrayList<>();
   private String filter = "All";
   private EditBox search;
   private EditBox setName;
   private double scroll;
   private int panelX;
   private int panelY;
   private int panelW;
   private int panelH;
   private int listTop;
   private int listBottom;
   private final NsButton saveSet = new NsButton("Save set", NsButton.Style.SECONDARY, this::saveSet);
   private final NsButton vanilla = new NsButton("Order packs", NsButton.Style.GHOST, this::openVanilla);
   private final NsButton folder = new NsButton("Open folder", NsButton.Style.GHOST, () -> Blaze3D.openPath(this.minecraft.getResourcePackDirectory()));
   private final NsButton done = new NsButton("Done", NsButton.Style.PRIMARY, this::onClose);

   public PacksScreen(@Nullable Screen parent) {
      super(Component.literal("Resource Packs"));
      this.parent = parent;
   }

   private PackRepository repo() {
      return this.minecraft.getResourcePackRepository();
   }

   protected void init() {
      if (this.search == null) {
         this.repo().reload();
         this.selected.clear();
         this.selected.addAll(this.repo().getSelectedIds());
         this.startSelected.clear();
         this.startSelected.addAll(this.selected);
      }

      this.layout();
      String oldSearch = this.search == null ? "" : this.search.getValue();
      this.search = this.field(this.panelX + this.panelW - 196, this.panelY + 14, 176, "Search packs");
      this.search.setValue(oldSearch);
      this.setName = this.field(this.panelX + 22, this.panelY + this.panelH - 47, 120, "New set name");
   }

   private EditBox field(int x, int y, int w, String hint) {
      EditBox box = new EditBox(this.font, x, y, w, 12, Component.literal(hint));
      box.setMaxLength(32);
      box.setBordered(false);
      box.setTextColor(-1906960);
      box.setHint(Component.literal(hint));
      this.addWidget(box);
      return box;
   }

   private void layout() {
      this.panelW = Math.min(this.width - 32, 640);
      this.panelH = this.height - 4;
      this.panelX = (this.width - this.panelW) / 2;
      this.panelY = 2;
      this.listTop = this.panelY + 58;
      this.listBottom = this.panelY + this.panelH - 58;
   }

   /** Packs matching the search and chip filter: favourites first, then by name (not by on/off, so rows don't jump when clicked). */
   private List<Pack> visible() {
      String q = this.search == null ? "" : this.search.getValue().trim().toLowerCase(Locale.ROOT);
      List<Pack> out = new ArrayList<>();

      for (Pack p : this.repo().getAvailablePacks()) {
         if (p.isRequired()) {
            continue; // Default and mod packs can't be turned off, so they only clutter the list
         }

         boolean on = this.selected.contains(p.getId());
         boolean match = q.isEmpty()
            || p.getTitle().getString().toLowerCase(Locale.ROOT).contains(q)
            || p.getDescription().getString().toLowerCase(Locale.ROOT).contains(q);
         boolean chip = switch (this.filter) {
            case "All" -> true;
            case "On" -> on;
            case "Favourites" -> PackMeta.favourite(p.getId());
            default -> this.filter.equalsIgnoreCase(PackMeta.folder(p.getId()));
         };
         if (match && chip) {
            out.add(p);
         }
      }

      out.sort(
         Comparator.<Pack, Boolean>comparing(p -> !PackMeta.favourite(p.getId()))
            .thenComparing(p -> p.getTitle().getString().toLowerCase(Locale.ROOT))
      );
      return out;
   }

   private void toggle(Pack p) {
      if (this.selected.contains(p.getId())) {
         if (!p.isRequired()) {
            this.selected.remove(p.getId());
         }
      } else {
         // newest pack goes on top, like dragging it to the top of the vanilla list
         this.selected.add(p.getId());
      }
   }

   private void cycleFolder(Pack p) {
      List<String> options = new ArrayList<>(PackMeta.folders());

      for (String f : SUGGESTED_FOLDERS) {
         if (options.stream().noneMatch(f::equalsIgnoreCase)) {
            options.add(f);
         }
      }

      String current = PackMeta.folder(p.getId());
      int index = -1;

      for (int i = 0; i < options.size(); i++) {
         if (options.get(i).equalsIgnoreCase(current)) {
            index = i;
         }
      }

      String next = index + 1 < options.size() ? options.get(index + 1) : "";
      PackMeta.setFolder(p.getId(), next);
   }

   private void saveSet() {
      String name = this.setName.getValue().trim();
      if (name.isEmpty()) {
         name = "Set " + (PackMeta.sets().size() + 1);
      }

      PackMeta.saveSet(name, this.userPacks());
      this.setName.setValue("");
      NightshadeClient.client().notifications().success("Resource Packs", "Saved pack set '" + name + "'");
   }

   private void applySet(String name, List<String> ids) {
      List<String> missing = new ArrayList<>();
      this.selected.clear();

      for (String id : ids) {
         if (this.repo().isAvailable(id)) {
            this.selected.add(id);
         } else {
            missing.add(id);
         }
      }

      for (Pack p : this.repo().getAvailablePacks()) {
         if (p.isRequired() && !this.selected.contains(p.getId())) {
            this.selected.add(0, p.getId());
         }
      }

      NightshadeClient.client()
         .notifications()
         .info("Resource Packs", missing.isEmpty() ? "Switched to '" + name + "'" : "Switched to '" + name + "' (" + missing.size() + " pack(s) not found)");
   }

   /** Writes the new pack list to the game and reloads resources, only if something changed. */
   private void apply() {
      if (!this.selected.equals(this.startSelected)) {
         this.repo().setSelected(this.selected);
         this.minecraft.options.updateResourcePacks(this.repo());
         this.startSelected.clear();
         this.startSelected.addAll(this.selected);
      }
   }

   private void openVanilla() {
      this.apply();
      this.minecraft.gui.setScreen(new PackSelectionScreen(this.repo(), repo -> {
         this.minecraft.options.updateResourcePacks(repo);
         this.search = null;
         this.minecraft.gui.setScreen(this);
      }, this.minecraft.getResourcePackDirectory(), Component.translatable("resourcePack.title")));
   }

   public void onClose() {
      this.apply();
      this.minecraft.gui.setScreen(this.parent);
   }

   public void extractRenderState(GuiGraphicsExtractor ctx) {
      int mouseX = ctx.mouseX();
      int mouseY = ctx.mouseY();
      float delta = ctx.partialTicks();
      this.layout();
      this.renderPage(ctx, this.panelX, this.panelX + this.panelW);
      Fonts.draw(ctx, "Resource Packs", this.panelX + 16, this.panelY + 12, -1906960, false);
      Fonts.draw(ctx, this.userPacks().size() + " on  ·  right-click a pack to file it in a folder", this.panelX + 16, this.panelY + 24, Theme.TEXT_DIM, false);
      int sx = this.panelX + this.panelW - 202;
      RenderUtil.roundedRect(ctx, sx, this.panelY + 10, sx + 186, this.panelY + 28, 4, this.search.isFocused() ? Theme.SELECTED : Theme.PANEL);
      RenderUtil.roundedOutline(ctx, sx, this.panelY + 10, sx + 186, this.panelY + 28, 4, this.search.isFocused() ? Theme.accent() : 654311423);
      this.search.extractRenderState(ctx);
      this.renderChips(ctx, mouseX, mouseY);
      List<Pack> list = this.visible();
      int maxScroll = Math.max(0, list.size() * ROW_H - (this.listBottom - this.listTop));
      this.scroll = Math.max(0.0, Math.min(maxScroll, this.scroll));
      ctx.enableScissor(this.panelX + 8, this.listTop, this.panelX + this.panelW - 8, this.listBottom);

      for (int i = 0; i < list.size(); i++) {
         Pack p = list.get(i);
         int y = this.listTop + i * ROW_H - (int)this.scroll;
         if (y + ROW_H < this.listTop || y > this.listBottom) {
            continue;
         }

         int x1 = this.panelX + 12;
         int x2 = this.panelX + this.panelW - 12;
         boolean on = this.selected.contains(p.getId());
         boolean hovered = mouseY >= this.listTop && mouseY < this.listBottom && RenderUtil.isHovered(mouseX, mouseY, x1, y, x2, y + ROW_H - 2);
         RenderUtil.roundedRect(ctx, x1, y, x2, y + ROW_H - 2, 4, hovered ? Theme.PANEL_HOVER : Theme.PANEL);
         boolean fav = PackMeta.favourite(p.getId());
         PixelIcons.menu(ctx, PixelIcons.ICON_STAR, x1 + 6, y + 6, 1, fav ? -14249 : Theme.TEXT_DIM, fav ? -14249 : Theme.TEXT_DIM);
         String tag = PackMeta.folder(p.getId());
         if (!p.getCompatibility().isCompatible()) {
            tag = tag.isEmpty() ? "Old version" : tag + "  ·  Old version";
         }

         int right = x2 - 8 - GuiDraw.SWITCH_W;
         int textW = right - (x1 + 22) - (tag.isEmpty() ? 8 : GuiDraw.pillWidth(tag) + 14);
         Fonts.draw(ctx, Fonts.trim(p.getTitle().getString(), textW), x1 + 22, y + 3, on ? -1906960 : Theme.TEXT_MUTED, false);
         Fonts.draw(ctx, Fonts.trim(p.getDescription().getString().replace('\n', ' '), textW), x1 + 22, y + 12, Theme.TEXT_DIM, false);
         if (!tag.isEmpty()) {
            GuiDraw.pill(ctx, right - 8 - GuiDraw.pillWidth(tag), y + 5, tag, 12, false, Theme.TEXT_MUTED, Theme.SWITCH_OFF);
         }

         GuiDraw.toggle(ctx, right, y + 6, on ? 1.0F : 0.0F, hovered);
      }

      if (list.isEmpty()) {
         Fonts.drawCentered(ctx, "No packs match", this.width / 2, this.listTop + 16, Theme.TEXT_DIM, false);
      }

      ctx.disableScissor();
      this.renderFooter(ctx, mouseX, mouseY, delta);
      Notifications.renderIfEnabled(ctx);
   }

   /** Selected packs the player chose (no Default or mod packs), lowest priority first. */
   private List<String> userPacks() {
      List<String> out = new ArrayList<>();

      for (String id : this.selected) {
         Pack p = this.repo().getPack(id);
         if (p == null || !p.isRequired()) {
            out.add(id);
         }
      }

      return out;
   }

   private void renderChips(GuiGraphicsExtractor ctx, int mouseX, int mouseY) {
      List<String> chips = new ArrayList<>(List.of("All", "On", "Favourites"));
      chips.addAll(PackMeta.folders());
      this.chipRects.clear();
      int x = this.panelX + 16;
      int y = this.panelY + 40;

      for (String c : chips) {
         int w = GuiDraw.pillWidth(c);
         if (x + w > this.panelX + this.panelW - 16) {
            break;
         }

         boolean active = this.filter.equalsIgnoreCase(c);
         boolean hov = RenderUtil.isHovered(mouseX, mouseY, x, y, x + w, y + 13);
         GuiDraw.pill(ctx, x, y, c, 13, hov, active ? -1 : Theme.TEXT_MUTED, active ? ColorUtil.withAlpha(Theme.accent(), 150) : Theme.SWITCH_OFF);
         this.chipRects.add(new Object[]{c, x, x + w});
         x += w + 4;
      }
   }

   private void renderFooter(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float delta) {
      int fy = this.panelY + this.panelH - 52;
      RenderUtil.roundedRect(ctx, this.panelX + 16, fy, this.panelX + 148, fy + 18, 4, this.setName.isFocused() ? Theme.SELECTED : Theme.PANEL);
      RenderUtil.roundedOutline(ctx, this.panelX + 16, fy, this.panelX + 148, fy + 18, 4, this.setName.isFocused() ? Theme.accent() : 654311423);
      this.setName.extractRenderState(ctx);
      this.saveSet.render(ctx, this.panelX + 152, fy, 64, 18, mouseX, mouseY);
      this.setRects.clear();
      int x = this.panelX + 224;
      Map<String, List<String>> sets = PackMeta.sets();
      if (sets.isEmpty()) {
         Fonts.draw(ctx, Fonts.trim("Pack sets: save the packs you have on, swap back in one click", this.panelX + this.panelW - 16 - x), x, fy + 5, Theme.TEXT_DIM, false);
      }

      for (Map.Entry<String, List<String>> e : sets.entrySet()) {
         int w = GuiDraw.pillWidth(e.getKey());
         if (x + w > this.panelX + this.panelW - 16) {
            break;
         }

         boolean active = e.getValue().equals(this.userPacks());
         boolean hov = RenderUtil.isHovered(mouseX, mouseY, x, fy + 2, x + w, fy + 16);
         GuiDraw.pill(ctx, x, fy + 2, e.getKey(), 14, hov, active ? -1 : -1906960, active ? ColorUtil.withAlpha(Theme.accent(), 150) : Theme.SWITCH_OFF);
         this.setRects.add(new Object[]{e.getKey(), x, x + w});
         x += w + 4;
      }

      int by = this.panelY + this.panelH - 26;
      this.vanilla.render(ctx, this.panelX + 16, by, 90, 16, mouseX, mouseY);
      this.folder.render(ctx, this.panelX + 110, by, 90, 16, mouseX, mouseY);
      this.done.render(ctx, this.panelX + this.panelW - 86, by, 70, 16, mouseX, mouseY);
   }

   @Override
   protected boolean onMouseClicked(double mouseX, double mouseY, int button) {
      if (this.saveSet.click(mouseX, mouseY, button) || this.vanilla.click(mouseX, mouseY, button) || this.folder.click(mouseX, mouseY, button)
         || this.done.click(mouseX, mouseY, button)) {
         return true;
      }

      int fy = this.panelY + this.panelH - 52;
      int sx = this.panelX + this.panelW - 202;
      if (RenderUtil.isHovered(mouseX, mouseY, sx, this.panelY + 10, sx + 186, this.panelY + 28)) {
         return this.focus(this.search);
      } else if (RenderUtil.isHovered(mouseX, mouseY, this.panelX + 16, fy, this.panelX + 148, fy + 18)) {
         return this.focus(this.setName);
      }

      for (Object[] c : this.chipRects) {
         if (mouseY >= this.panelY + 40 && mouseY < this.panelY + 53 && mouseX >= (int)c[1] && mouseX < (int)c[2]) {
            this.filter = (String)c[0];
            this.scroll = 0.0;
            return true;
         }
      }

      for (Object[] c : this.setRects) {
         if (mouseY >= fy + 2 && mouseY < fy + 16 && mouseX >= (int)c[1] && mouseX < (int)c[2]) {
            String name = (String)c[0];
            if (button == 1) {
               PackMeta.deleteSet(name);
               NightshadeClient.client().notifications().info("Resource Packs", "Deleted pack set '" + name + "'");
            } else {
               this.applySet(name, PackMeta.sets().getOrDefault(name, List.of()));
            }

            return true;
         }
      }

      if (mouseY >= this.listTop && mouseY < this.listBottom) {
         List<Pack> list = this.visible();
         int i = (int)((mouseY - this.listTop + this.scroll) / ROW_H);
         if (i >= 0 && i < list.size()) {
            Pack p = list.get(i);
            if (button == 1) {
               this.cycleFolder(p);
            } else if (mouseX < this.panelX + 12 + 20) {
               PackMeta.setFavourite(p.getId(), !PackMeta.favourite(p.getId()));
            } else {
               this.toggle(p);
            }

            return true;
         }
      }

      return false;
   }

   private boolean focus(EditBox box) {
      this.setFocused(box);
      box.setFocused(true);
      return true;
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
      this.scroll -= verticalAmount * 18.0;
      return true;
   }
}
