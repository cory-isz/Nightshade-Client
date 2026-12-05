package com.nightshade.module.hud;

import com.nightshade.NightshadeClient;
import com.nightshade.module.HudModule;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ModeSetting;
import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.PanelCache;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class ModuleListHud extends HudModule {
   private final BooleanSetting hideHud = this.add(new BooleanSetting("Hide HUD Modules", "Do not list HUD components", true));
   private final ModeSetting sort = this.add(new ModeSetting("Sort", "Ordering of entries", "Length", "Length", "Alphabetical"));
   private final ModeSetting alignment = this.add(new ModeSetting("Alignment", "Text alignment", "Right", "Right", "Left"));
   private final BooleanSetting accentBar = this.add(new BooleanSetting("Accent Bar", "Draw an accent bar beside entries", true));
   private final List<Module> entries = new ArrayList<>();
   private final Map<Module, Animation> animations = new IdentityHashMap<>();
   private int width = 60;

   public ModuleListHud() {
      super("Module List", "Lists currently enabled modules", ModuleCategory.HUD, 0.99, 0.07, false);
   }

   @Override
   protected void refresh() {
      this.entries.clear();

      for (Module module : NightshadeClient.client().modules().getModules()) {
         boolean visible = module.isEnabled() && module != this && module.isToggleable() && (!this.hideHud.get() || module.getCategory() != ModuleCategory.HUD);
         Animation animation = this.animations.get(module);
         if (visible && animation == null) {
            animation = new Animation(12.0F, 0.0F);
            this.animations.put(module, animation);
         }

         if (animation != null) {
            animation.setTarget(visible ? 1.0F : 0.0F);
            if (!visible && !(animation.get() > 0.01F)) {
               this.animations.remove(module);
            } else {
               this.entries.add(module);
            }
         }
      }

      if (this.sort.is("Length")) {
         this.entries.sort(Comparator.<Module>comparingInt(m -> Fonts.width(m.getName())).reversed());
      } else {
         this.entries.sort(Comparator.comparing(Module::getName, String.CASE_INSENSITIVE_ORDER));
      }

      int max = Fonts.width("Module List");

      for (Module module : this.entries) {
         max = Math.max(max, Fonts.width(module.getName()));
      }

      this.width = max + 8;
   }

   @Override
   public int getWidth() {
      return this.width;
   }

   @Override
   public int getHeight() {
      return Math.max(1, this.entries.size()) * (Fonts.height() + 3) + 2;
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      int lineHeight = Fonts.height() + 3;
      if (this.entries.isEmpty()) {
         if (preview) {
            Fonts.draw(context, "Module List", 4, 2, Theme.TEXT_DIM, this.shadow());
         }
      } else {
         boolean right = this.alignment.is("Right");
         float y = 1.0F;

         for (Module module : this.entries) {
            Animation animation = this.animations.get(module);
            float progress = animation == null ? 1.0F : animation.update();
            String name = module.getName();
            int textWidth = Fonts.width(name);
            int slide = Math.round((1.0F - progress) * (textWidth + 8));
            int x = right ? this.width - textWidth - 4 + slide : 4 - slide;
            int top = Math.round(y);
            int color = this.textColor.argb();
            if (this.background.get()) {
               String style = Theme.hudStyle();
               if ("Classic".equals(style)) {
                  RenderUtil.rect(context, x - 3, top, x + textWidth + 3, top + lineHeight, ColorUtil.fade(this.backgroundColor.argb(), progress));
               } else if (!"Minimal".equals(style)) {
                  PanelCache.shape(
                     context,
                     x - 3,
                     top,
                     x + textWidth + 3,
                     top + lineHeight - 1,
                     3,
                     ColorUtil.fade(
                        ColorUtil.withAlpha(this.backgroundColor.argb(), Math.min(255, ColorUtil.alpha(this.backgroundColor.argb()) + 24)), progress
                     ),
                     false
                  );
               }
            }

            if (this.accentBar.get()) {
               int barX = right ? x + textWidth + 3 : x - 4;
               RenderUtil.rect(context, barX, top, barX + 1, top + lineHeight, ColorUtil.fade(Theme.accent(), progress));
            }

            Fonts.draw(context, name, x, top + 2, ColorUtil.fade(color, progress), this.shadow());
            y += lineHeight * progress;
         }
      }
   }
}
