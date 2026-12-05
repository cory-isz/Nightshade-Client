package com.nightshade.module.pvp;

import com.nightshade.NightshadeClient;
import com.nightshade.event.events.TickEvent;
import com.nightshade.event.events.TotemPopEvent;
import com.nightshade.event.events.WorldChangeEvent;
import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.BooleanSetting;
import com.nightshade.util.EffectProbe;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

public final class TotemPopCounter extends Module {
   private final BooleanSetting chat = this.add(new BooleanSetting("Chat Message", "Print pops in your chat (client-side only)", true));
   private final BooleanSetting toast = this.add(new BooleanSetting("Notification", "Show a notification for each pop", false));
   private final BooleanSetting self = this.add(new BooleanSetting("Include Yourself", "Also count your own pops", true));
   private final BooleanSetting deaths = this.add(new BooleanSetting("Announce Deaths", "Report the total when a counted player dies", true));
   private final Map<UUID, Integer> pops = new HashMap<>();
   private final Map<UUID, Player> tracked = new HashMap<>();

   public TotemPopCounter() {
      super("Totem Pop Counter", "Counts totems popped by each player", ModuleCategory.PVP);
      this.listen(TotemPopEvent.class, event -> this.onPop(event.player()));
      this.listen(WorldChangeEvent.class, event -> this.reset());
      this.listen(TickEvent.Post.class, event -> this.checkDeaths());
   }

   private void onPop(Player player) {
      if (player != mc.player || this.self.get()) {
         int count = this.pops.merge(player.getUUID(), 1, Integer::sum);
         EffectProbe.hit("Totem Pop Counter");
         this.tracked.put(player.getUUID(), player);
         String name = player == mc.player ? "You" : player.getName().getString();
         String message = name + (player == mc.player ? " popped " : " popped ") + count + (count == 1 ? " totem" : " totems");
         if (this.chat.get() && mc.gui != null) {
            mc.gui
               .hud
               .getChat()
               .addClientSystemMessage(
                  Component.literal("[Totems] ").withStyle(ChatFormatting.LIGHT_PURPLE).append(Component.literal(message).withStyle(ChatFormatting.GRAY))
               );
         }

         if (this.toast.get()) {
            NightshadeClient.client().notifications().info("Totem Pop", message);
         }
      }
   }

   private void checkDeaths() {
      Iterator<Entry<UUID, Player>> it = this.tracked.entrySet().iterator();

      while (it.hasNext()) {
         Entry<UUID, Player> entry = it.next();
         Player player = entry.getValue();
         if (player.isDeadOrDying() || player.getHealth() <= 0.0F) {
            int count = this.pops.getOrDefault(entry.getKey(), 0);
            if (this.deaths.get() && this.chat.get() && mc.gui != null) {
               String name = player == mc.player ? "You" : player.getName().getString();
               mc.gui
                  .hud
                  .getChat()
                  .addClientSystemMessage(
                     Component.literal("[Totems] ")
                        .withStyle(ChatFormatting.LIGHT_PURPLE)
                        .append(Component.literal(name + " died after popping " + count + (count == 1 ? " totem" : " totems")).withStyle(ChatFormatting.RED))
                  );
            }

            this.pops.remove(entry.getKey());
            it.remove();
         } else if (player.isRemoved()) {
            Player again = mc.level == null ? null : mc.level.getPlayerByUUID(entry.getKey());
            if (again != null) {
               entry.setValue(again);
            }
         }
      }
   }

   public int pops(UUID player) {
      return this.pops.getOrDefault(player, 0);
   }

   private void reset() {
      this.pops.clear();
      this.tracked.clear();
   }

   @Override
   protected void onDisable() {
      this.reset();
   }
}
