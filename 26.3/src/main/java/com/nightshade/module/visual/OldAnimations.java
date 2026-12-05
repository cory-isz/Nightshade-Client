package com.nightshade.module.visual;

import com.nightshade.NightshadeClient;
import com.nightshade.event.events.TickEvent;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.util.EffectProbe;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;

public final class OldAnimations extends Module {
   private static OldAnimations instance;
   private final BooleanSetting noDip = this.add(new BooleanSetting("No Hand Dip", "Keep your hand up after hitting and switching items", true));
   private final BooleanSetting blockHit = this.add(
      new BooleanSetting("Block-hit Animation", "Swing while blocking or using an item when you hold attack", true)
   );

   public OldAnimations() {
      super("Old Animations", "1.7-style hand animations: no cooldown dip and block-hitting", ModuleCategory.VISUAL);
      instance = this;
      this.listen(TickEvent.Post.class, event -> {
         if (this.blockHit.get() && mc.player != null && mc.gui.screen() == null) {
            if (mc.player.isUsingItem() && mc.options.keyAttack.isDown() && !mc.player.isSwinging()) {
               mc.player.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
               EffectProbe.hit("Old Animations");
            }
         }
      });
   }

   public static float equipProgress(float vanilla) {
      OldAnimations module = instance;
      if (module != null && module.isEnabled() && module.noDip.get() && NightshadeClient.client().isInitialized()) {
         if (vanilla > 0.0F) {
            EffectProbe.hit("Old Animations");
         }

         return 0.0F;
      } else {
         return vanilla;
      }
   }
}
