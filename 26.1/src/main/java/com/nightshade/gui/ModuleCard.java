package com.nightshade.gui;

import com.nightshade.NightshadeClient;
import com.nightshade.manager.ConfigManager;
import com.nightshade.module.Module;
import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class ModuleCard {
   private String matchHint;
   private final Module module;
   private final Animation hover = new Animation(16.0F, 0.0F);
   private final Animation toggle;
   private boolean searchMode;
   private int x;
   private int y;
   private int w;
   private int h;
   private final Animation bindHover = new Animation(16.0F, 0.0F);
   private final Animation gearHover = new Animation(16.0F, 0.0F);
   private static final String GEAR = "Settings ›";

   public static boolean isFavourite(Module module) {
      return NightshadeClient.client().config().hasFlag("fav:" + module.getId());
   }

   public static void toggleFavourite(Module module) {
      ConfigManager config = NightshadeClient.client().config();
      if (isFavourite(module)) {
         config.clearFlag("fav:" + module.getId());
      } else {
         config.setFlag("fav:" + module.getId());
      }

      config.saveDirty();
   }

   public void setMatchHint(String hint) {
      this.matchHint = hint;
   }

   private int starX() {
      return this.switchX() - 16;
   }

   private int starY() {
      return this.y + 9;
   }

   private static void star(GuiGraphicsExtractor ctx, int x, int y, int color, boolean filled) {
      int[][] rows = new int[][]{{3, 3}, {3, 3}, {0, 6}, {1, 5}, {1, 5}, {0, 2, 4, 6}, {0, 1, 5, 6}};

      for (int r = 0; r < rows.length; r++) {
         int[] seg = rows[r];

         for (int i = 0; i + 1 < seg.length; i += 2) {
            if (!filled && r != 2 && i <= 0 && seg[i] != seg[i + 1] && r < 5) {
               RenderUtil.rect(ctx, x + seg[i], y + r, x + seg[i] + 1, y + r + 1, color);
               RenderUtil.rect(ctx, x + seg[i + 1], y + r, x + seg[i + 1] + 1, y + r + 1, color);
            } else {
               RenderUtil.rect(ctx, x + seg[i], y + r, x + seg[i + 1] + 1, y + r + 1, color);
            }
         }
      }
   }

   public ModuleCard(Module module) {
      this.module = module;
      this.toggle = new Animation(16.0F, module.isEnabled() ? 1.0F : 0.0F);
   }

   public void setSearchMode(boolean searchMode) {
      this.searchMode = searchMode;
   }

   public Module module() {
      return this.module;
   }

   private int switchX() {
      return this.x + this.w - 22 - 8;
   }

   private int switchY() {
      return this.y + 8;
   }

   private String bindLabel(boolean binding) {
      if (binding) {
         return "Press a key...";
      } else {
         String key = this.module.getKeybind().displayName();
         return key.equalsIgnoreCase("None") ? "+ Bind" : key;
      }
   }

   private int bindX() {
      return this.x + 8;
   }

   private int bottomY() {
      return this.y + this.h - 16;
   }

   private int gearX() {
      return this.x + this.w - 8 - Fonts.width("Settings ›") - 6;
   }

   private int bindW(boolean binding) {
      return Fonts.width(this.bindLabel(binding)) + 10;
   }

   public void render(
      GuiGraphicsExtractor ctx,
      int x,
      int y,
      int w,
      int h,
      int mouseX,
      int mouseY,
      boolean binding,
      boolean showDescription,
      boolean showSubCategory,
      boolean interactive
   ) {
      this.x = x;
      this.y = y;
      this.w = w;
      this.h = h;
      boolean hovered = interactive && RenderUtil.isHovered(mouseX, mouseY, x, y, x + w, y + h);
      float hp = this.hover.setTarget(hovered ? 1.0F : 0.0F).update();
      boolean suspended = NightshadeClient.client().modules().isSuspended(this.module);
      int accent = Theme.accent();
      float on = this.toggle.setTarget(this.module.isEnabled() ? 1.0F : 0.0F).update();
      if (hp > 0.01F) {
         Fx.glowRect(ctx, x - 14, y - 10, x + w + 14, y + h + 10, ColorUtil.withAlpha(accent, Math.round(48.0F * hp)));
      }

      RenderUtil.roundedRect(
         ctx, x, y, x + w, y + h, 6, ColorUtil.lerp(ColorUtil.withAlpha(Theme.BACKGROUND, 180), ColorUtil.withAlpha(Theme.PANEL_HOVER, 224), hp)
      );
      if (on > 0.01F) {
         RenderUtil.horizontalGradient(ctx, x + 2, y + 2, x + w / 2, y + h - 2, ColorUtil.withAlpha(accent, Math.round(52.0F * on)), 0);
         RenderUtil.roundedRect(ctx, x, y + 6, x + 2, y + h - 6, 1, ColorUtil.withAlpha(accent, Math.round(255.0F * on)));
      }

      ctx.fill(x + 6, y + 1, x + w - 6, y + 2, ColorUtil.withAlpha(16777215, 16 + Math.round(20.0F * hp)));
      RenderUtil.roundedOutline(ctx, x, y, x + w, y + h, 6, ColorUtil.lerp(486539263, ColorUtil.withAlpha(accent, 144), Math.max(hp * 0.6F, on * 0.5F)));
      int tx = x + 8;
      boolean favourite = isFavourite(this.module);
      int nameMax = this.starX() - tx - 4;
      Fonts.draw(ctx, Fonts.trim(this.module.getName(), nameMax), tx, y + 7, this.module.isEnabled() ? -1 : -1906960, false);
      String sub;
      int subColor;
      if (suspended) {
         sub = "Suspended (category off)";
         subColor = -14249;
      } else if (this.matchHint != null) {
         sub = "Setting: " + this.matchHint;
         subColor = Theme.accentLight();
      } else if (showSubCategory) {
         sub = this.module.getCategory().displayName();
         subColor = Theme.accentLight();
      } else {
         sub = this.module.isToggleable() ? (this.module.isEnabled() ? "On" : "Off") : "Action";
         subColor = this.module.isEnabled() ? Theme.accentLight() : Theme.TEXT_DIM;
      }

      Fonts.draw(ctx, Fonts.trim(sub, nameMax), tx, y + 17, subColor, false);
      boolean starHover = interactive && RenderUtil.isHovered(mouseX, mouseY, this.starX() - 2, this.starY() - 2, this.starX() + 9, this.starY() + 9);
      if (favourite || hp > 0.01F) {
         int starColor = favourite ? -14249 : ColorUtil.withAlpha(starHover ? -1 : Theme.TEXT_DIM, Math.round(255.0F * Math.max(hp, 0.2F)));
         star(ctx, this.starX(), this.starY(), starColor, favourite || starHover);
      }

      if (this.module.isToggleable()) {
         boolean switchHover = interactive && RenderUtil.isHovered(mouseX, mouseY, this.switchX(), this.switchY(), this.switchX() + 22, this.switchY() + 11);
         GuiDraw.toggle(ctx, this.switchX(), this.switchY(), on, switchHover);
      } else {
         String label = "Open";
         int pw = Fonts.width(label) + 12;
         int px = x + w - 8 - pw;
         boolean oh = interactive && RenderUtil.isHovered(mouseX, mouseY, px, y + 6, px + pw, y + 20);
         RenderUtil.roundedRect(ctx, px, y + 6, px + pw, y + 20, 4, oh ? Theme.accentLight() : accent);
         Fonts.draw(ctx, label, px + 6, y + 9, -1, false);
      }

      if (showDescription && y + 30 + Fonts.height() < this.bottomY() - 1) {
         Fonts.draw(ctx, Fonts.trim(this.module.getDescription(), w - 16), x + 8, y + 30, Theme.TEXT_MUTED, false);
      }

      String bind = this.bindLabel(binding);
      boolean conflict = !binding && !NightshadeClient.client().keybinds().getConflicts(this.module).isEmpty();
      boolean bound = !this.module.getKeybind().displayName().equalsIgnoreCase("None");
      int bw = this.bindW(binding);
      float bhp = this.bindHover
         .setTarget(interactive && RenderUtil.isHovered(mouseX, mouseY, this.bindX(), this.bottomY(), this.bindX() + bw, this.bottomY() + 11) ? 1.0F : 0.0F)
         .update();
      if (bound || binding || bhp > 0.01F) {
         RenderUtil.roundedRect(
            ctx,
            this.bindX(),
            this.bottomY(),
            this.bindX() + bw,
            this.bottomY() + 11,
            3,
            binding ? ColorUtil.withAlpha(accent, 144) : ColorUtil.lerp(822083583, ColorUtil.withAlpha(accent, 112), bhp)
         );
      }

      int bindColor = binding ? -1 : (conflict ? -14249 : (bound ? -1906960 : ColorUtil.lerp(Theme.TEXT_DIM, -1906960, bhp)));
      Fonts.draw(ctx, bind, this.bindX() + 5, this.bottomY() + 2, bindColor, false);
      float ghp = this.gearHover
         .setTarget(interactive && RenderUtil.isHovered(mouseX, mouseY, this.gearX(), this.bottomY(), x + w - 6, this.bottomY() + 11) ? 1.0F : 0.0F)
         .update();
      Fonts.draw(
         ctx, "Settings ›", this.gearX() + 3 + Math.round(ghp * 2.0F), this.bottomY() + 2, ColorUtil.lerp(Theme.TEXT_DIM, Theme.accentLight(), ghp), false
      );
   }

   public boolean isHovered(double mouseX, double mouseY) {
      return RenderUtil.isHovered(mouseX, mouseY, this.x, this.y, this.x + this.w, this.y + this.h);
   }

   public String tooltip(double mouseX, double mouseY) {
      if (!this.isHovered(mouseX, mouseY)) {
         return null;
      } else if (!NightshadeClient.client().keybinds().getConflicts(this.module).isEmpty()
         && RenderUtil.isHovered(mouseX, mouseY, this.bindX(), this.bottomY(), this.bindX() + this.bindW(false), this.bottomY() + 11)) {
         return "Also bound to: " + NightshadeClient.client().keybinds().getConflicts(this.module).get(0).getName();
      } else {
         return RenderUtil.isHovered(mouseX, mouseY, this.x, this.y + 26, this.x + this.w, this.bottomY()) ? this.module.getDescription() : null;
      }
   }

   public ModuleCard.Action click(double mouseX, double mouseY, int button) {
      if (!this.isHovered(mouseX, mouseY)) {
         return ModuleCard.Action.NONE;
      } else if (button == 1) {
         return ModuleCard.Action.OPEN_SETTINGS;
      } else if (button != 0) {
         return ModuleCard.Action.NONE;
      } else if (RenderUtil.isHovered(mouseX, mouseY, this.starX() - 3, this.starY() - 3, this.starX() + 10, this.starY() + 10)) {
         return ModuleCard.Action.FAVOURITE;
      } else if (RenderUtil.isHovered(mouseX, mouseY, this.bindX(), this.bottomY() - 1, this.bindX() + this.bindW(false), this.bottomY() + 12)) {
         return ModuleCard.Action.BIND;
      } else {
         return RenderUtil.isHovered(mouseX, mouseY, this.gearX(), this.bottomY() - 1, this.x + this.w - 6, this.bottomY() + 12)
            ? ModuleCard.Action.OPEN_SETTINGS
            : ModuleCard.Action.TOGGLE;
      }
   }

   public static enum Action {
      NONE,
      TOGGLE,
      OPEN_SETTINGS,
      BIND,
      FAVOURITE;
   }
}
