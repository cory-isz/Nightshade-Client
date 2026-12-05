package com.nightshade.module.hud;

import com.nightshade.event.events.AttackEntityEvent;
import com.nightshade.event.events.HitLandedEvent;
import com.nightshade.event.events.HurtByEvent;
import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.render.Animation;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.render.RenderUtil;
import com.nightshade.render.Theme;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class TargetHud extends HudModule {
   private final NumberSetting hideAfter = this.add(new NumberSetting("Hide After", "Seconds after the last hit before hiding", 5.0, 1.0, 30.0, 1.0, "s"));
   private final BooleanSetting showDamage = this.add(new BooleanSetting("Last Hit Damage", "Show how much health your last hit removed", true));
   private final BooleanSetting showGear = this.add(new BooleanSetting("Show Gear", "Show what your target is holding and wearing", true));
   private final BooleanSetting armourWarning = this.add(new BooleanSetting("Armour Warning", "Mark your target's armour pieces that are about to break", true));
   private final NumberSetting breakAt = this.add(
      new NumberSetting("Warn Below", "Warn when a piece has less durability left than this", 15.0, 5.0, 50.0, 5.0, "%")
   );
   private final BooleanSetting showTrade = this.add(new BooleanSetting("Hit Trade", "Hits you landed on them : hits they landed on you", true));
   private LivingEntity target;
   private long lastHitMillis;
   private float healthBefore = -1.0F;
   private float lastDamage;
   private final Animation bar = new Animation(10.0F, 1.0F);
   private int hitsGiven;
   private int hitsTaken;
   private static final EquipmentSlot[] ARMOR = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

   public TargetHud() {
      super("Target HUD", "Shows health and info of the entity you are fighting", ModuleCategory.HUD, 0.5, 0.7);
      this.listen(AttackEntityEvent.class, event -> {
         if (event.target() instanceof LivingEntity living) {
            if (living != this.target) {
               this.bar.snap(living.getHealth() / Math.max(1.0F, living.getMaxHealth()));
               this.hitsGiven = 0;
               this.hitsTaken = 0;
               this.lastDamage = 0.0F;
            }

            this.target = living;
            this.healthBefore = living.getHealth();
            this.lastHitMillis = System.currentTimeMillis();
         }
      });
      this.listen(HitLandedEvent.class, event -> {
         if (event.target() == this.target) {
            this.hitsGiven++;
         }
      });
      this.listen(HurtByEvent.class, event -> {
         if (event.attacker() != null && event.attacker() == this.target) {
            this.hitsTaken++;
            this.lastHitMillis = System.currentTimeMillis();
         }
      });
   }

   public int hitsGivenForTest() {
      return this.hitsGiven;
   }

   @Override
   public boolean shouldRender() {
      return mc.player != null
         && this.target != null
         && !this.target.isRemoved()
         && System.currentTimeMillis() - this.lastHitMillis < this.hideAfter.get() * 1000.0;
   }

   @Override
   public int getWidth() {
      return 150;
   }

   @Override
   public int getHeight() {
      return this.showGear.get() ? 52 : 36;
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      int w = this.getWidth();
      int h = this.getHeight();
      if (this.background.get()) {
         panel(context, 0, 0, w, h, this.backgroundColor.argb());
      }

      if (this.target == null) {
         Fonts.draw(context, "Target HUD", 6, 6, Theme.TEXT_DIM, this.shadow());
      } else {
         float health = this.target.getHealth();
         float max = Math.max(1.0F, this.target.getMaxHealth());
         if (this.healthBefore >= 0.0F && health < this.healthBefore) {
            this.lastDamage = this.healthBefore - health;
            this.healthBefore = -1.0F;
         }

         int textX = 6;
         if (this.target instanceof Player player && mc.getConnection() != null) {
            PlayerInfo entry = mc.getConnection().getPlayerInfo(player.getUUID());
            if (entry != null) {
               PlayerFaceExtractor.extractRenderState(context, entry.getSkin(), 5, 5, 26);
               textX = 36;
            }
         }

         String trade = this.showTrade.get() && this.hitsGiven + this.hitsTaken > 0 ? this.hitsGiven + " : " + this.hitsTaken : "";
         int tradeW = trade.isEmpty() ? 0 : Fonts.width(trade) + 6;
         Fonts.draw(context, Fonts.trim(this.target.getName().getString(), w - textX - 6 - tradeW), textX, 5, this.textColor.argb(), this.shadow());
         if (!trade.isEmpty()) {
            int tc = this.hitsGiven > this.hitsTaken ? -10754917 : (this.hitsGiven < this.hitsTaken ? -41862 : Theme.TEXT_MUTED);
            Fonts.draw(context, trade, w - 6 - Fonts.width(trade), 5, tc, this.shadow());
         }

         String info = String.format(Locale.ROOT, "%.1f hp  |  %.1fm", health, mc.player == null ? 0.0 : mc.player.distanceTo(this.target));
         if (this.showDamage.get() && this.lastDamage > 0.0F) {
            info = info + String.format(Locale.ROOT, "  |  -%.1f", this.lastDamage);
         }

         Fonts.draw(context, Fonts.trim(info, w - textX - 6), textX, 15, Theme.TEXT_MUTED, this.shadow());
         float fraction = this.bar.setTarget(Math.max(0.0F, Math.min(1.0F, health / max))).update();
         int barX2 = w - 6;
         RenderUtil.roundedRect(context, textX, 27, barX2, 31, 2, 1879048192);
         int color = ColorUtil.lerp(-41862, -10754917, fraction);
         int fill = textX + Math.max(2, Math.round((barX2 - textX) * fraction));
         RenderUtil.roundedRect(context, textX, 27, fill, 31, 2, color);
         RenderUtil.horizontalGradient(context, textX + 1, 27, fill - 1, 28, 16777215, 1358954495);
         if (this.showGear.get()) {
            context.pose().pushMatrix();
            context.pose().translate(textX, 35.0F);
            context.pose().scale(0.75F, 0.75F);
            int ix = 0;
            ItemStack held = this.target.getMainHandItem();
            if (!held.isEmpty()) {
               context.item(held, ix, 0);
               ix += 22;
            }

            boolean breaking = false;

            for (EquipmentSlot slot : ARMOR) {
               ItemStack piece = this.target.getItemBySlot(slot);
               if (!piece.isEmpty()) {
                  if (this.armourWarning.get()
                     && piece.isDamageableItem()
                     && piece.getMaxDamage() > 0
                     && 1.0F - (float)piece.getDamageValue() / piece.getMaxDamage() < this.breakAt.floatValue() / 100.0F) {
                     RenderUtil.roundedRect(context, ix - 1, -1, ix + 17, 17, 3, -1593885860);
                     breaking = true;
                  }

                  context.item(piece, ix, 0);
                  ix += 17;
               }
            }

            context.pose().popMatrix();
            if (breaking && this.armourWarning.get()) {
               int tx = textX + Math.round(ix * 0.75F) + 4;
               Fonts.draw(context, Fonts.trim("Armour breaking", Math.max(8, w - tx - 4)), tx, 38, -41862, this.shadow());
            }
         }
      }
   }
}
