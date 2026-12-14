package com.nightshade.module.hud;

import com.nightshade.module.setting.BooleanSetting;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LightLayer;

public final class LightLevelHud extends SimpleTextHud {
   private final BooleanSetting sky = this.add(new BooleanSetting("Show Sky Light", "Also show the sky light level", false));

   public LightLevelHud() {
      super("Light Level", "Shows the light level at your feet (red where mobs can spawn)", "Light ", 0.0, 0.46);
   }

   @Override
   protected void refresh() {
      if (mc.player != null && mc.level != null) {
         BlockPos pos = mc.player.blockPosition();
         int block = mc.level.getBrightness(LightLayer.BLOCK, pos);
         this.value = Integer.toString(block) + (this.sky.get() ? "  (sky " + mc.level.getBrightness(LightLayer.SKY, pos) + ")" : "");
         this.valueColor = block == 0 ? -41862 : (block < 8 ? -14249 : 0);
      }
   }
}
