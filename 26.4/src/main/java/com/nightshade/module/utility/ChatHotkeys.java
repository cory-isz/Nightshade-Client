package com.nightshade.module.utility;

import com.nightshade.module.Module;
import com.nightshade.module.ModuleCategory;
import com.nightshade.module.setting.TextSetting;
import com.nightshade.util.EffectProbe;

public final class ChatHotkeys {
   private ChatHotkeys() {
   }

   public static final class Four extends ChatHotkeys.Hotkey {
      public Four() {
         super(4, "");
      }
   }

   private abstract static class Hotkey extends Module {
      private final TextSetting message;
      private long lastSent;

      Hotkey(int number, String defaultMessage) {
         super("Chat Hotkey " + number, "Press its key to send a message or /command", ModuleCategory.UTILITY);
         this.message = this.add(new TextSetting("Message", "What to send; start with / for a command", defaultMessage, 128));
      }

      @Override
      public boolean isToggleable() {
         return false;
      }

      @Override
      public void onAction() {
         String text = this.message.get().trim();
         long now = System.currentTimeMillis();
         if (!text.isEmpty() && mc.getConnection() != null && now - this.lastSent >= 1000L) {
            this.lastSent = now;
            if (text.startsWith("/")) {
               mc.getConnection().sendCommand(text.substring(1));
            } else {
               mc.getConnection().sendChat(text);
            }

            EffectProbe.hit(this.getName());
         }
      }

      public void setMessageForTest(String text) {
         this.message.set(text);
      }
   }

   public static final class One extends ChatHotkeys.Hotkey {
      public One() {
         super(1, "gg");
      }
   }

   public static final class Three extends ChatHotkeys.Hotkey {
      public Three() {
         super(3, "");
      }
   }

   public static final class Two extends ChatHotkeys.Hotkey {
      public Two() {
         super(2, "/lobby");
      }
   }
}
