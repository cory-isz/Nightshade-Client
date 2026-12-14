package com.nightshade.gui.settings;

import com.nightshade.NightshadeClient;
import com.nightshade.manager.ModuleManager;
import com.nightshade.gui.GuiDraw;
import com.nightshade.module.BindMode;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleSetting;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class SettingsPanel {
   private static final int ROW_GAP = 3;
   private final Module module;
   private final List<SettingComponent<?>> components = new ArrayList<>();
   private final Animation toggle;
   private int x;
   private int y;
   private int w;
   private int contentTop;
   private static final int SECTION_H = 16;
   private static final Set<String> APPEARANCE = Set.of(
      "scale", "background", "text shadow", "width", "size", "shape", "style", "outline", "thickness", "opacity", "rounded", "font", "icon size"
   );
   private final String highlight;
   private final Map<SettingComponent<?>, int[]> resetRects = new HashMap<>();
   private int highlightY = -1;

   public SettingsPanel(Module module) {
      this(module, null);
   }

   public SettingsPanel(Module module, String highlight) {
      this.highlight = highlight != null && !highlight.isBlank() ? highlight.trim().toLowerCase(Locale.ROOT) : null;
      this.module = module;

      for (ModuleSetting<?> setting : module.getSettings()) {
         this.components.add(SettingComponents.create(setting));
      }

      this.toggle = new Animation(16.0F, module.isEnabled() ? 1.0F : 0.0F);
   }

   public Module module() {
      return this.module;
   }

   public static int headerHeight() {
      return 40;
   }

   private static boolean appearance(ModuleSetting<?> setting) {
      String name = setting.getName().toLowerCase(Locale.ROOT);
      return setting instanceof ColorSetting || name.contains("color") || name.contains("colour") || APPEARANCE.contains(name);
   }

   private List<Entry<String, List<SettingComponent<?>>>> sections() {
      List<SettingComponent<?>> main = new ArrayList<>();
      List<SettingComponent<?>> look = new ArrayList<>();

      for (SettingComponent<?> component : this.components) {
         if (component.setting().isVisible()) {
            (appearance(component.setting()) ? look : main).add(component);
         }
      }

      List<Entry<String, List<SettingComponent<?>>>> out = new ArrayList<>();
      if (!main.isEmpty()) {
         out.add(Map.entry("Settings", main));
      }

      if (!look.isEmpty()) {
         out.add(Map.entry("Appearance", look));
      }

      return out;
   }

   private boolean matches(SettingComponent<?> component) {
      return this.highlight != null && settingMatches(this.module, component.setting(), this.highlight);
   }

   /** Every query word is in the module name or the setting, and at least one is in the setting itself. */
   public static boolean settingMatches(Module module, ModuleSetting<?> setting, String query) {
      String own = setting.getName() + " " + setting.getDescription();
      if (!ModuleManager.matchesAll(module.getName() + " " + own, query)) {
         return false;
      }

      for (String word : query.toLowerCase(Locale.ROOT).trim().split("\\s+")) {
         if (own.toLowerCase(Locale.ROOT).contains(word)) {
            return true;
         }
      }

      return false;
   }

   public int firstHighlightY() {
      int y = 62;

      for (Entry<String, List<SettingComponent<?>>> section : this.sections()) {
         y += 16;

         for (SettingComponent<?> component : section.getValue()) {
            if (this.matches(component)) {
               return y;
            }

            y += component.fullHeight() + 3;
         }
      }

      return 0;
   }

   private void sectionTitle(GuiGraphicsExtractor ctx, String title, int y) {
      String text = title.toUpperCase(Locale.ROOT);
      Fonts.draw(ctx, text, this.x + 2, y + 4, Theme.accentLight(), false);
      int lx = this.x + 2 + Fonts.width(text) + 6;
      RenderUtil.horizontalGradient(ctx, lx, y + 8, this.x + this.w, y + 9, ColorUtil.withAlpha(Theme.accent(), 128), 0);
   }

   public int contentHeight() {
      int height = 62;

      for (Entry<String, List<SettingComponent<?>>> section : this.sections()) {
         height += 16;

         for (SettingComponent<?> component : section.getValue()) {
            height += component.fullHeight() + 3;
         }
      }

      return height;
   }

   public void renderHeader(GuiGraphicsExtractor ctx, int x, int y, int w, int mouseX, int mouseY) {
      this.x = x;
      this.y = y;
      this.w = w;
      int backW = GuiDraw.pill(
         ctx, x, y, "< Back", 14, RenderUtil.isHovered(mouseX, mouseY, x, y, x + GuiDraw.pillWidth("< Back"), y + 14), -1906960, Theme.SWITCH_OFF
      );
      Fonts.draw(ctx, this.module.getName(), x + backW + 8, y + 3, -1906960, false);
      int resetW = GuiDraw.pillWidth("Reset");
      int resetX = x + w - resetW;
      GuiDraw.pill(ctx, resetX, y, "Reset", 14, RenderUtil.isHovered(mouseX, mouseY, resetX, y, resetX + resetW, y + 14), -14249, Theme.SWITCH_OFF);
      if (this.module.isToggleable()) {
         int sx = resetX - 22 - 8;
         GuiDraw.toggle(
            ctx,
            sx,
            y + 2,
            this.toggle.setTarget(this.module.isEnabled() ? 1.0F : 0.0F).update(),
            RenderUtil.isHovered(mouseX, mouseY, sx, y + 2, sx + 22, y + 2 + 11)
         );
      }

      Fonts.draw(ctx, Fonts.trim(this.module.getDescription(), w), x, y + 20, Theme.TEXT_MUTED, false);
      String issue = this.module.getCompatibilityIssue();
      if (issue != null) {
         Fonts.draw(ctx, Fonts.trim(issue, w), x, y + 30, -14249, false);
      }
   }

   public void renderContent(GuiGraphicsExtractor ctx, int top, int mouseX, int mouseY, boolean binding) {
      this.contentTop = top;
      this.sectionTitle(ctx, "Controls", top);
      int rowY = top + 16;
      RenderUtil.roundedRect(ctx, this.x, rowY, this.x + this.w, rowY + 20, 3, Theme.PANEL);
      Fonts.draw(ctx, "Keybind", this.x + 6, rowY + 6, -1906960, false);
      String bind = binding ? "Press a key... (Esc cancel, Del clear)" : this.module.getKeybind().displayName();
      int clearW = GuiDraw.pillWidth("Clear");
      int clearX = this.x + this.w - clearW - 5;
      GuiDraw.pill(
         ctx,
         clearX,
         rowY + 3,
         "Clear",
         14,
         RenderUtil.isHovered(mouseX, mouseY, clearX, rowY + 3, clearX + clearW, rowY + 17),
         Theme.TEXT_MUTED,
         Theme.SWITCH_OFF
      );
      int bindW = GuiDraw.pillWidth(bind);
      int bindX = clearX - bindW - 4;
      String clash = binding ? null : NightshadeClient.client().keybinds().conflictName(this.module);
      boolean conflict = clash != null;
      GuiDraw.pill(
         ctx,
         bindX,
         rowY + 3,
         bind,
         14,
         RenderUtil.isHovered(mouseX, mouseY, bindX, rowY + 3, bindX + bindW, rowY + 17),
         binding ? Theme.accentLight() : (conflict ? -14249 : -1906960),
         binding ? Theme.SELECTED : Theme.SWITCH_OFF
      );
      if (conflict) {
         String note = "Shared with " + clash;
         Fonts.draw(ctx, Fonts.trim(note, Math.max(10, bindX - this.x - 60)), this.x + 52, rowY + 6, -14249, false);
      }

      rowY += 23;
      RenderUtil.roundedRect(ctx, this.x, rowY, this.x + this.w, rowY + 20, 3, Theme.PANEL);
      Fonts.draw(ctx, "Bind Mode", this.x + 6, rowY + 6, this.module.isToggleable() ? -1906960 : Theme.TEXT_DIM, false);
      String mode = this.module.isToggleable() ? "< " + (this.module.getBindMode() == BindMode.TOGGLE ? "Toggle" : "Hold") + " >" : "Action";
      int modeW = GuiDraw.pillWidth(mode);
      int modeX = this.x + this.w - modeW - 5;
      GuiDraw.pill(
         ctx,
         modeX,
         rowY + 3,
         mode,
         14,
         this.module.isToggleable() && RenderUtil.isHovered(mouseX, mouseY, modeX, rowY + 3, modeX + modeW, rowY + 17),
         -1906960,
         Theme.SELECTED
      );
      rowY += 23;
      this.resetRects.clear();

      for (Entry<String, List<SettingComponent<?>>> section : this.sections()) {
         this.sectionTitle(ctx, section.getKey(), rowY);
         rowY += 16;

         for (SettingComponent<?> component : section.getValue()) {
            component.render(ctx, this.x, rowY, this.w, mouseX, mouseY);
            if (this.matches(component)) {
               RenderUtil.roundedOutline(ctx, this.x - 1, rowY - 1, this.x + this.w + 1, rowY + component.fullHeight() + 1, 4, Theme.accentLight());
            }

            ModuleSetting<?> setting = component.setting();
            if (setting.persistent() && !setting.isDefault()) {
               int rx = this.x + 6 + Fonts.width(setting.getName()) + 6;
               int rw = Fonts.width("Reset") + 6;
               boolean hov = RenderUtil.isHovered(mouseX, mouseY, rx, rowY + 4, rx + rw, rowY + 15);
               RenderUtil.roundedRect(ctx, rx, rowY + 4, rx + rw, rowY + 15, 3, hov ? ColorUtil.withAlpha(-14249, 80) : 687865855);
               Fonts.draw(ctx, "Reset", rx + 3, rowY + 6, hov ? -14249 : Theme.TEXT_DIM, false);
               this.resetRects.put(component, new int[]{rx, rowY + 4, rx + rw, rowY + 15});
            }

            rowY += component.fullHeight() + 3;
         }
      }
   }

   public String tooltip(double mouseX, double mouseY) {
      for (SettingComponent<?> component : this.components) {
         if (component.setting().isVisible() && component.isLabelHovered(mouseX, mouseY)) {
            return component.setting().getDescription();
         }
      }

      return null;
   }

   public SettingsPanel.Action clickHeader(double mouseX, double mouseY, int button) {
      if (button != 0) {
         return SettingsPanel.Action.NONE;
      } else if (RenderUtil.isHovered(mouseX, mouseY, this.x, this.y, this.x + GuiDraw.pillWidth("< Back"), this.y + 14)) {
         return SettingsPanel.Action.BACK;
      } else {
         int resetW = GuiDraw.pillWidth("Reset");
         int resetX = this.x + this.w - resetW;
         if (RenderUtil.isHovered(mouseX, mouseY, resetX, this.y, resetX + resetW, this.y + 14)) {
            return SettingsPanel.Action.RESET;
         } else {
            int sx = resetX - 22 - 8;
            return this.module.isToggleable() && RenderUtil.isHovered(mouseX, mouseY, sx, this.y + 2, sx + 22, this.y + 2 + 11)
               ? SettingsPanel.Action.TOGGLE
               : SettingsPanel.Action.NONE;
         }
      }
   }

   public SettingsPanel.Action clickContent(double mouseX, double mouseY, int button) {
      if (button == 0) {
         for (Entry<SettingComponent<?>, int[]> e : this.resetRects.entrySet()) {
            int[] r = e.getValue();
            if (RenderUtil.isHovered(mouseX, mouseY, r[0], r[1], r[2], r[3])) {
               e.getKey().setting().reset();
               return SettingsPanel.Action.CONSUMED;
            }
         }
      }

      int rowY = this.contentTop + 16;
      if (RenderUtil.isHovered(mouseX, mouseY, this.x, rowY, this.x + this.w, rowY + 20)) {
         int clearW = GuiDraw.pillWidth("Clear");
         int clearX = this.x + this.w - clearW - 5;
         if (button == 0 && RenderUtil.isHovered(mouseX, mouseY, clearX, rowY + 3, clearX + clearW, rowY + 17)) {
            return SettingsPanel.Action.CLEAR_BIND;
         } else {
            return button == 0 ? SettingsPanel.Action.BIND : SettingsPanel.Action.CONSUMED;
         }
      } else {
         rowY += 23;
         if (!RenderUtil.isHovered(mouseX, mouseY, this.x, rowY, this.x + this.w, rowY + 20)) {
            for (SettingComponent<?> component : this.components) {
               if (component.setting().isVisible() && component.mouseClicked(mouseX, mouseY, button)) {
                  for (SettingComponent<?> other : this.components) {
                     if (other != component) {
                        other.unfocus();
                     }
                  }

                  return SettingsPanel.Action.CONSUMED;
               }
            }

            this.unfocusAll();
            return SettingsPanel.Action.NONE;
         } else {
            if (this.module.isToggleable() && (button == 0 || button == 1)) {
               this.module.setBindMode(this.module.getBindMode() == BindMode.TOGGLE ? BindMode.HOLD : BindMode.TOGGLE);
            }

            return SettingsPanel.Action.CONSUMED;
         }
      }
   }

   public void mouseDragged(double mouseX, double mouseY) {
      for (SettingComponent<?> component : this.components) {
         component.mouseDragged(mouseX, mouseY);
      }
   }

   public void mouseReleased() {
      for (SettingComponent<?> component : this.components) {
         component.mouseReleased();
      }
   }

   public boolean keyPressed(int key) {
      for (SettingComponent<?> component : this.components) {
         if (component.hasFocus() && component.keyPressed(key)) {
            return true;
         }
      }

      return false;
   }

   public boolean charTyped(char chr) {
      for (SettingComponent<?> component : this.components) {
         if (component.hasFocus() && component.charTyped(chr)) {
            return true;
         }
      }

      return false;
   }

   public boolean hasFocus() {
      for (SettingComponent<?> component : this.components) {
         if (component.hasFocus()) {
            return true;
         }
      }

      return false;
   }

   public void unfocusAll() {
      for (SettingComponent<?> component : this.components) {
         component.unfocus();
      }
   }

   public static enum Action {
      NONE,
      BACK,
      TOGGLE,
      BIND,
      CLEAR_BIND,
      RESET,
      CONSUMED;
   }
}
