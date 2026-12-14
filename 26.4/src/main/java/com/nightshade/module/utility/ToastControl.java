package com.nightshade.module.utility;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.util.EffectProbe;
import net.minecraft.client.gui.components.toasts.AdvancementToast;
import net.minecraft.client.gui.components.toasts.RecipeToast;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.TutorialToast;

public final class ToastControl extends Module {
   private static ToastControl instance;
   private final BooleanSetting recipes = this.add(new BooleanSetting("Hide Recipe Toasts", "\"New recipes unlocked\"", true));
   private final BooleanSetting tutorial = this.add(new BooleanSetting("Hide Tutorial Toasts", "Movement and crafting hints", true));
   private final BooleanSetting advancements = this.add(new BooleanSetting("Hide Advancement Toasts", "Advancement and challenge pop-ups", false));
   private final BooleanSetting system = this.add(
      new BooleanSetting("Hide System Toasts", "Warnings such as \"world backup\" or narrator (not recommended)", false)
   );

   public ToastControl() {
      super("Toast Control", "Hides recipe, tutorial and advancement pop-ups", ModuleCategory.UTILITY);
      this.enabledByDefault();
      instance = this;
   }

   public static boolean shouldHide(Toast toast) {
      ToastControl control = instance;
      if (control != null && control.isEnabled()) {
         boolean hide = toast instanceof RecipeToast && control.recipes.get()
            || toast instanceof TutorialToast && control.tutorial.get()
            || toast instanceof AdvancementToast && control.advancements.get()
            || toast instanceof SystemToast && control.system.get();
         if (hide) {
            EffectProbe.hit("Toast Control");
         }

         return hide;
      } else {
         return false;
      }
   }
}
