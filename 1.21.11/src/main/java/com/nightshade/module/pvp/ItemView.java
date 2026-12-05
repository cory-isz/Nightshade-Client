package com.nightshade.module.pvp;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nightshade.NightshadeClient;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.util.EffectProbe;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ItemView extends Module {
   private static ItemView instance;
   private final NumberSetting scale = this.add(new NumberSetting("Scale", "Size of items in your hands", 1.0, 0.3, 1.5, 0.05, "x"));
   private final NumberSetting offsetX = this.add(new NumberSetting("Offset X", "Move held items sideways", 0.0, -0.6, 0.6, 0.02));
   private final NumberSetting offsetY = this.add(new NumberSetting("Offset Y", "Move held items up or down", 0.0, -0.6, 0.6, 0.02));
   private final NumberSetting offsetZ = this.add(new NumberSetting("Offset Z", "Move held items closer or further", 0.0, -0.6, 0.6, 0.02));
   private final BooleanSetting lowShield = this.add(new BooleanSetting("Low Shield", "Lower the shield when you are not blocking", true));
   private final NumberSetting shieldDrop = this.add(new NumberSetting("Shield Drop", "How far the shield is lowered", 0.2, 0.05, 0.5, 0.05))
      .visibleWhen(this.lowShield::get);

   public ItemView() {
      super("Item View", "Resize and move first-person held items", ModuleCategory.PVP);
      instance = this;
   }

   private static boolean active() {
      return instance != null && instance.isEnabled() && NightshadeClient.client().isInitialized();
   }

   public static void apply(PoseStack matrices, AbstractClientPlayer player, InteractionHand hand, ItemStack item) {
      if (active()) {
         ItemView view = instance;
         EffectProbe.hit("Item View");
         HumanoidArm arm = hand == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
         float side = arm == HumanoidArm.RIGHT ? 1.0F : -1.0F;
         float y = view.offsetY.get().floatValue();
         if (view.lowShield.get() && item.is(Items.SHIELD) && (!player.isUsingItem() || player.getUsedItemHand() != hand)) {
            y -= view.shieldDrop.get().floatValue();
         }

         matrices.translate(side * view.offsetX.get().floatValue(), y, view.offsetZ.get().floatValue());
         float s = view.scale.get().floatValue();
         if (s != 1.0F) {
            matrices.translate(side * 0.56F, -0.52F, -0.72F);
            matrices.scale(s, s, s);
            matrices.translate(-side * 0.56F, 0.52F, 0.72F);
         }
      }
   }
}
