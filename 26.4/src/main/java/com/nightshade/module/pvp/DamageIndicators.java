package com.nightshade.module.pvp;

import com.nightshade.event.events.HudRenderEvent;
import com.nightshade.event.events.TickEvent;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.NumberSetting;
import com.nightshade.render.ColorUtil;
import com.nightshade.render.Fonts;
import com.nightshade.util.EffectProbe;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class DamageIndicators extends Module {
   private final NumberSetting range = this.add(new NumberSetting("Range", "Show numbers for entities this close", 24.0, 8.0, 64.0, 4.0, " blocks"));
   private final BooleanSetting playersOnly = this.add(new BooleanSetting("Players Only", "Only show numbers for players", false));
   private final BooleanSetting healing = this.add(new BooleanSetting("Show Healing", "Green numbers when health goes up", true));
   private final NumberSetting size = this.add(new NumberSetting("Size", "Text size", 1.0, 0.5, 2.0, 0.1, "x"));
   private final Map<LivingEntity, Float> lastHealth = new IdentityHashMap<>();
   private final List<DamageIndicators.Popup> popups = new ArrayList<>();

   public DamageIndicators() {
      super("Damage Indicators", "Floating damage numbers above entities you fight", ModuleCategory.PVP);
      this.listen(TickEvent.Post.class, event -> this.tick());
      this.listen(HudRenderEvent.class, event -> this.render(event.context(), event.tickDelta()));
   }

   private void tick() {
      if (mc.level != null && mc.player != null) {
         double r2 = this.range.get() * this.range.get();
         Map<LivingEntity, Float> seen = new IdentityHashMap<>();

         for (Entity e : mc.level.entitiesForRendering()) {
            if (e instanceof LivingEntity living && e != mc.player && !(e.distanceToSqr(mc.player) > r2) && (!this.playersOnly.get() || e instanceof Player)) {
               float hp = living.getHealth() + living.getAbsorptionAmount();
               Float before = this.lastHealth.get(living);
               if (before != null) {
                  float diff = before - hp;
                  if (diff > 0.05F || this.healing.get() && diff < -0.5F) {
                     float drift = (float)((Math.random() - 0.5) * 0.6);
                     this.popups.add(new DamageIndicators.Popup(living.position().add(0.0, living.getBbHeight() * 0.85, 0.0), diff, drift));
                     if (this.popups.size() > 40) {
                        this.popups.remove(0);
                     }
                  }
               }

               seen.put(living, hp);
            }
         }

         this.lastHealth.clear();
         this.lastHealth.putAll(seen);
         Iterator<DamageIndicators.Popup> it = this.popups.iterator();

         while (it.hasNext()) {
            if (++it.next().age > 30) {
               it.remove();
            }
         }
      } else {
         this.lastHealth.clear();
         this.popups.clear();
      }
   }

   private void render(GuiGraphicsExtractor ctx, float tickDelta) {
      if (!this.popups.isEmpty() && !mc.gui.hud.isHidden()) {
         int w = ctx.guiWidth();
         int h = ctx.guiHeight();

         for (DamageIndicators.Popup p : this.popups) {
            float t = (p.age + tickDelta) / 30.0F;
            Vec3 world = p.pos.add(p.drift * t, t * 0.6, 0.0);
            Vec3 ndc = mc.gameRenderer.projectPointToScreen(world);
            if (!(ndc.z <= 0.0) && !(ndc.z >= 1.0) && !(Math.abs(ndc.x) > 1.2) && !(Math.abs(ndc.y) > 1.2)) {
               float sx = (float)((ndc.x + 1.0) / 2.0 * w);
               float sy = (float)((1.0 - ndc.y) / 2.0 * h);
               boolean damage = p.amount > 0.0F;
               String text = (damage ? "" : "+")
                  + String.format(Locale.ROOT, !(p.amount >= 10.0F) && !(p.amount <= -10.0F) ? "%.1f" : "%.0f", Math.abs(p.amount));
               int base = damage ? (p.amount >= 6.0F ? -50373 : (p.amount >= 3.0F ? -30147 : -11174)) : -10754917;
               float pop = t < 0.15F ? 0.6F + t / 0.15F * 0.6F : 1.2F - Math.min(0.2F, t - 0.15F);
               float scale = this.size.floatValue() * pop;
               int alpha = Math.round(255.0F * Math.min(1.0F, (1.0F - t) * 2.5F));
               if (alpha > 4) {
                  ctx.pose().pushMatrix();
                  ctx.pose().translate(sx, sy);
                  ctx.pose().scale(scale, scale);
                  Fonts.drawCentered(ctx, text, 0, -Fonts.height() / 2, ColorUtil.withAlpha(base, alpha), true);
                  ctx.pose().popMatrix();
                  EffectProbe.hit("Damage Indicators");
               }
            }
         }
      }
   }

   @Override
   protected void onDisable() {
      this.lastHealth.clear();
      this.popups.clear();
   }

   private static final class Popup {
      final Vec3 pos;
      final float amount;
      final float drift;
      int age;

      Popup(Vec3 pos, float amount, float drift) {
         this.pos = pos;
         this.amount = amount;
         this.drift = drift;
      }
   }
}
