package com.nightshade.gui;

import com.nightshade.NightshadeClient;
import com.nightshade.manager.ConfigManager;
import com.nightshade.module.Module;
import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.Fx;
import com.nightshade.render.PixelIcons;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;
import com.nightshade.module.ModuleCategory;
import org.jetbrains.annotations.Nullable;

/** One square module tile: icon, name, keybind chip and an Enabled/Disabled bar. */
public final class ModuleCard {
   public static final int ON = -11942542;
   public static final int OFF = -2271426;
   private String matchHint;
   private final Module module;
   private final Animation hover = new Animation(16.0F, 0.0F);
   private final Animation toggle;
   private boolean searchMode;
   private int x;
   private int y;
   private int w;
   private int h;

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

   public ModuleCard(Module module) {
      this.module = module;
      this.toggle = new Animation(16.0F, module.isEnabled() ? 1.0F : 0.0F);
   }

   public void setMatchHint(String hint) {
      this.matchHint = hint;
   }

   public void setSearchMode(boolean searchMode) {
      this.searchMode = searchMode;
   }

   public Module module() {
      return this.module;
   }

   static void star(GuiGraphicsExtractor ctx, int x, int y, int color, boolean filled) {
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

   /** Tile background shared with folder tiles. */
   static void tileBackground(GuiGraphicsExtractor ctx, int x, int y, int w, int h, float hp, float glow) {
      int accent = Theme.accent();
      if (hp > 0.01F) {
         Fx.glowRect(ctx, x - 10, y - 8, x + w + 10, y + h + 8, ColorUtil.withAlpha(accent, Math.round(40.0F * hp)));
      }

      RenderUtil.roundedRect(ctx, x, y, x + w, y + h, 6, ColorUtil.lerp(ColorUtil.withAlpha(Theme.BACKGROUND, 200), ColorUtil.withAlpha(Theme.PANEL_HOVER, 236), hp));
      if (glow > 0.01F) {
         Fx.verticalGradient(ctx, x + 2, y + 2, x + w - 2, y + h / 2, ColorUtil.withAlpha(accent, Math.round(46.0F * glow)), 0);
      }

      ctx.fill(x + 6, y + 1, x + w - 6, y + 2, ColorUtil.withAlpha(16777215, 14 + Math.round(22.0F * hp)));
      RenderUtil.roundedOutline(ctx, x, y, x + w, y + h, 6, ColorUtil.lerp(486539263, ColorUtil.withAlpha(accent, 150), Math.max(hp * 0.7F, glow * 0.45F)));
   }

   /** The item icon, drawn 1.5x and lifted slightly on hover. */
   static void icon(GuiGraphicsExtractor ctx, @Nullable ItemStack stack, ModuleCategory fallback, int cx, int top, float hp) {
      if (stack == null) {
         ctx.pose().pushMatrix();
         ctx.pose().translate(cx - 10.5F, top + 2 - Math.round(hp * 2.0F));
         ctx.pose().scale(3.0F, 3.0F);
         PixelIcons.category(ctx, fallback, 0, 0, Theme.accentLight());
         ctx.pose().popMatrix();
         return;
      }

      ctx.pose().pushMatrix();
      ctx.pose().translate(cx - 12, top - Math.round(hp * 2.0F));
      ctx.pose().scale(1.5F, 1.5F);
      ctx.item(stack, 0, 0);
      ctx.pose().popMatrix();
   }

   /** The full-width bar at the bottom of a tile. */
   static void bar(GuiGraphicsExtractor ctx, int x1, int y1, int x2, int y2, int color, String label, boolean hovered) {
      RenderUtil.roundedRect(ctx, x1, y1, x2, y2, 3, ColorUtil.withAlpha(color, hovered ? 230 : 190));
      ctx.fill(x1 + 3, y1, x2 - 3, y1 + 1, ColorUtil.withAlpha(16777215, 40));
      Fonts.drawCentered(ctx, label, (x1 + x2) / 2, y1 + (y2 - y1 - Fonts.height()) / 2 + 1, -1, false);
   }

   private int barY() {
      return this.y + this.h - 18;
   }

   private int gearX() {
      return this.x + this.w - 14;
   }

   private int chipY() {
      return this.y + 43;
   }

   private String bindLabel(boolean binding) {
      if (binding) {
         return "Press a key...";
      } else {
         String key = this.module.getKeybind().displayName();
         return key.equalsIgnoreCase("None") ? "+ Bind" : key;
      }
   }

   private int chipW(boolean binding) {
      return Fonts.width(this.bindLabel(binding)) + 8;
   }

   private int chipX(boolean binding) {
      return this.x + (this.w - this.chipW(binding)) / 2;
   }

   public void render(GuiGraphicsExtractor ctx, int x, int y, int w, int h, int mouseX, int mouseY, boolean binding, boolean interactive) {
      this.x = x;
      this.y = y;
      this.w = w;
      this.h = h;
      boolean hovered = interactive && RenderUtil.isHovered(mouseX, mouseY, x, y, x + w, y + h);
      float hp = this.hover.setTarget(hovered ? 1.0F : 0.0F).update();
      float on = this.toggle.setTarget(this.module.isEnabled() ? 1.0F : 0.0F).update();
      boolean suspended = NightshadeClient.client().modules().isSuspended(this.module);
      tileBackground(ctx, x, y, w, h, hp, on);
      boolean favourite = isFavourite(this.module);
      if (favourite || hp > 0.01F) {
         boolean starHover = interactive && RenderUtil.isHovered(mouseX, mouseY, x + 3, y + 3, x + 15, y + 15);
         star(ctx, x + 6, y + 6, favourite ? -14249 : ColorUtil.withAlpha(starHover ? -1 : Theme.TEXT_DIM, Math.round(255.0F * Math.max(hp, 0.2F))), favourite || starHover);
      }

      if (hp > 0.01F || binding) {
         boolean gearHover = interactive && RenderUtil.isHovered(mouseX, mouseY, this.gearX() - 3, y + 3, x + w - 2, y + 17);
         int gc = ColorUtil.withAlpha(gearHover ? -1 : Theme.TEXT_MUTED, Math.round(255.0F * hp));
         PixelIcons.menu(ctx, PixelIcons.MENU_SETTINGS, this.gearX(), y + 5, 1, gc, ColorUtil.withAlpha(Theme.accentLight(), Math.round(255.0F * hp)));
      }

      icon(ctx, ModuleIcons.of(this.module), this.module.getCategory(), x + w / 2, y + 7, hp);
      Fonts.drawCentered(ctx, Fonts.trim(this.module.getName(), w - 8), x + w / 2, y + 32, this.module.isEnabled() ? -1 : -1906960, false);
      String sub = null;
      int subColor = Theme.TEXT_DIM;
      if (suspended) {
         sub = "Category off";
         subColor = -14249;
      } else if (this.matchHint != null) {
         sub = this.matchHint;
         subColor = Theme.accentLight();
      } else if (this.searchMode) {
         sub = this.module.getCategory().displayName();
         subColor = Theme.accentLight();
      }

      if (sub != null && !hovered && !binding) {
         Fonts.drawCentered(ctx, Fonts.trim(sub, w - 8), x + w / 2, this.chipY() + 2, subColor, false);
      } else {
         boolean bound = !this.module.getKeybind().displayName().equalsIgnoreCase("None");
         if (bound || binding || hp > 0.01F) {
            int cx = this.chipX(binding);
            int cw = this.chipW(binding);
            boolean chipHover = interactive && RenderUtil.isHovered(mouseX, mouseY, cx, this.chipY(), cx + cw, this.chipY() + 11);
            boolean conflict = !binding && !NightshadeClient.client().keybinds().getConflicts(this.module).isEmpty();
            float a = bound || binding ? 1.0F : hp;
            RenderUtil.roundedRect(
               ctx, cx, this.chipY(), cx + cw, this.chipY() + 11, 3,
               binding ? ColorUtil.withAlpha(Theme.accent(), 160) : ColorUtil.withAlpha(chipHover ? Theme.accent() : 16777215, Math.round((chipHover ? 110 : 26) * a))
            );
            int tc = binding ? -1 : (conflict ? -14249 : (bound ? -1906960 : Theme.TEXT_DIM));
            Fonts.draw(ctx, this.bindLabel(binding), cx + 4, this.chipY() + 2, ColorUtil.withAlpha(tc, Math.round(255.0F * a)), false);
         }
      }

      boolean barHover = interactive && RenderUtil.isHovered(mouseX, mouseY, x + 5, this.barY(), x + w - 5, this.barY() + 13);
      if (this.module.isToggleable()) {
         bar(ctx, x + 5, this.barY(), x + w - 5, this.barY() + 13, ColorUtil.lerp(OFF, ON, on), this.module.isEnabled() ? "ENABLED" : "DISABLED", barHover);
      } else {
         bar(ctx, x + 5, this.barY(), x + w - 5, this.barY() + 13, Theme.accent(), "OPEN", barHover);
      }
   }

   public boolean isHovered(double mouseX, double mouseY) {
      return RenderUtil.isHovered(mouseX, mouseY, this.x, this.y, this.x + this.w, this.y + this.h);
   }

   public String tooltip(double mouseX, double mouseY) {
      if (!this.isHovered(mouseX, mouseY)) {
         return null;
      } else if (RenderUtil.isHovered(mouseX, mouseY, this.chipX(false), this.chipY(), this.chipX(false) + this.chipW(false), this.chipY() + 11)) {
         return !NightshadeClient.client().keybinds().getConflicts(this.module).isEmpty()
            ? "Also bound to: " + NightshadeClient.client().keybinds().getConflicts(this.module).get(0).getName()
            : "Click to set a key";
      } else if (RenderUtil.isHovered(mouseX, mouseY, this.gearX() - 3, this.y + 3, this.x + this.w - 2, this.y + 17)) {
         return "Settings";
      } else {
         return RenderUtil.isHovered(mouseX, mouseY, this.x, this.y + 18, this.x + this.w, this.chipY()) ? this.module.getDescription() : null;
      }
   }

   public ModuleCard.Action click(double mouseX, double mouseY, int button) {
      if (!this.isHovered(mouseX, mouseY)) {
         return ModuleCard.Action.NONE;
      } else if (button == 1) {
         return ModuleCard.Action.OPEN_SETTINGS;
      } else if (button != 0) {
         return ModuleCard.Action.NONE;
      } else if (RenderUtil.isHovered(mouseX, mouseY, this.x + 3, this.y + 3, this.x + 15, this.y + 15)) {
         return ModuleCard.Action.FAVOURITE;
      } else if (RenderUtil.isHovered(mouseX, mouseY, this.gearX() - 3, this.y + 3, this.x + this.w - 2, this.y + 17)) {
         return ModuleCard.Action.OPEN_SETTINGS;
      } else if (RenderUtil.isHovered(mouseX, mouseY, this.chipX(false), this.chipY() - 1, this.chipX(false) + this.chipW(false), this.chipY() + 12)) {
         return ModuleCard.Action.BIND;
      } else {
         return RenderUtil.isHovered(mouseX, mouseY, this.x + 5, this.barY() - 1, this.x + this.w - 5, this.barY() + 14) || !this.module.isToggleable()
            ? ModuleCard.Action.TOGGLE
            : ModuleCard.Action.OPEN_SETTINGS;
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
