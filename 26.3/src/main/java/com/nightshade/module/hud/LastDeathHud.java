package com.nightshade.module.hud;

import com.nightshade.NightshadeClient;
import com.nightshade.event.events.PlayerRespawnEvent;
import com.nightshade.event.events.TickEvent;
import com.nightshade.module.HudModule;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.module.setting.ColorSetting;
import com.nightshade.render.Fonts;
import java.util.Optional;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;

public final class LastDeathHud extends HudModule {
   public static final String WAYPOINT_NAME = "Last Death";
   private final BooleanSetting showDistance = this.add(new BooleanSetting("Show Distance", "Blocks to your death spot and which way it is", true));
   private final BooleanSetting addWaypoint = this.add(
      new BooleanSetting("Add Waypoint", "Mark it with a \"Last Death\" waypoint (replaces the previous one)", true)
   );
   private final BooleanSetting chatMessage = this.add(
      new BooleanSetting("Chat Message", "Say where you died in chat when you respawn (only you see it)", true)
   );
   private final BooleanSetting hideUntilDeath = this.add(new BooleanSetting("Hide Until You Die", "Only show once there is a death to show", true));
   private final ColorSetting labelColor = this.add(new ColorSetting("Label Color", "Colour of the label", -38037));
   private BlockPos deathPos;
   private String deathDim;
   private boolean announced = true;
   private boolean wasDead;
   private String line1 = "";
   private String line2 = "";
   private int width = 80;

   public LastDeathHud() {
      super("Last Death", "Shows where you last died, with a waypoint and a chat line", ModuleCategory.HUD, 0.0, 0.42);
      this.listen(TickEvent.Post.class, event -> this.tick());
      this.listen(PlayerRespawnEvent.class, event -> this.onRespawn());
   }

   private void tick() {
      if (mc.player != null) {
         boolean dead = mc.player.isDeadOrDying();
         if (dead && !this.wasDead) {
            this.record(mc.player.blockPosition(), this.dimensionId(), false);
         }

         this.wasDead = dead;
         if (this.deathPos == null) {
            this.fromServer(false);
         }
      }
   }

   private void onRespawn() {
      this.fromServer(true);
      if (!this.announced && this.deathPos != null) {
         this.announce();
      }
   }

   private void fromServer(boolean respawn) {
      if (mc.player != null) {
         Optional<GlobalPos> last = mc.player.getLastDeathLocation();
         if (last.isPresent()) {
            GlobalPos g = last.get();
            String dim = g.dimension().identifier().toString();
            boolean changed = this.deathPos == null || !g.pos().equals(this.deathPos) || !dim.equals(this.deathDim);
            if (changed) {
               this.record(g.pos(), dim, !respawn);
            }
         }
      }
   }

   private void record(BlockPos pos, String dim, boolean old) {
      this.deathPos = pos.immutable();
      this.deathDim = dim;
      this.announced = old;
   }

   private void announce() {
      this.announced = true;
      String where = this.deathPos.getX() + ", " + this.deathPos.getY() + ", " + this.deathPos.getZ();
      if (this.chatMessage.get()) {
         mc.gui
            .hud
            .getChat()
            .addClientSystemMessage(
               Component.literal("§c☠ You died at §f" + where + (this.deathDim.equals(this.dimensionId()) ? "" : " §7(" + dimName(this.deathDim) + ")"))
            );
      }

      if (this.addWaypoint.get()) {
         NightshadeClient.client()
            .waypoints()
            .replaceNamed("Last Death", this.deathPos.getX(), this.deathPos.getY(), this.deathPos.getZ(), this.deathDim, -45747);
      }
   }

   private String dimensionId() {
      return mc.level == null ? "" : mc.level.dimension().identifier().toString();
   }

   private static String dimName(String id) {
      return switch (id) {
         case "minecraft:the_nether" -> "the Nether";
         case "minecraft:the_end" -> "the End";
         case "minecraft:overworld" -> "the Overworld";
         default -> id.substring(id.indexOf(58) + 1).replace('_', ' ');
      };
   }

   private String direction() {
      double dx = this.deathPos.getX() + 0.5 - mc.player.getX();
      double dz = this.deathPos.getZ() + 0.5 - mc.player.getZ();
      double deg = (Math.toDegrees(Math.atan2(dx, -dz)) + 360.0) % 360.0;
      return new String[]{"N", "NE", "E", "SE", "S", "SW", "W", "NW"}[(int)Math.round(deg / 45.0) % 8];
   }

   @Override
   public boolean shouldRender() {
      return mc.player != null && (this.deathPos != null || !this.hideUntilDeath.get());
   }

   @Override
   protected void refresh() {
      if (this.deathPos == null) {
         this.line1 = "No deaths yet";
         this.line2 = "";
      } else {
         this.line1 = this.deathPos.getX() + ", " + this.deathPos.getY() + ", " + this.deathPos.getZ();
         this.line2 = "";
         if (this.showDistance.get() && mc.player != null) {
            if (this.deathDim.equals(this.dimensionId())) {
               double d = Math.sqrt(mc.player.blockPosition().distSqr(this.deathPos));
               this.line2 = (int)Math.round(d) + " blocks " + this.direction();
            } else {
               this.line2 = "in " + dimName(this.deathDim);
            }
         }
      }

      this.width = Math.max(Fonts.width("Death ") + Fonts.width(this.line1), Fonts.width(this.line2)) + 8;
   }

   @Override
   public int getWidth() {
      return this.width;
   }

   @Override
   public int getHeight() {
      return (this.line2.isEmpty() ? 1 : 2) * (Fonts.height() + 2) + 5;
   }

   @Override
   protected void renderElement(GuiGraphicsExtractor context, float tickDelta, boolean preview) {
      if (preview && this.deathPos == null) {
         this.line1 = "120, 64, -340";
         this.line2 = "86 blocks NE";
         this.width = Math.max(Fonts.width("Death ") + Fonts.width(this.line1), Fonts.width(this.line2)) + 8;
      }

      this.drawBackground(context, this.getWidth(), this.getHeight());
      int x = Fonts.draw(context, "Death ", 4, 4, this.labelColor.argb(), this.shadow()) - 1;
      Fonts.draw(context, this.line1, x, 4, this.textColor.argb(), this.shadow());
      if (!this.line2.isEmpty()) {
         Fonts.draw(context, this.line2, 4, 4 + Fonts.height() + 2, this.textColor.argb(), this.shadow());
      }
   }

   public BlockPos deathPosForTest() {
      return this.deathPos;
   }

   public String linesForTest() {
      this.refresh();
      return this.line1 + " | " + this.line2;
   }
}
