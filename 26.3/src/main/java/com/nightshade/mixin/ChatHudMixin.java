package com.nightshade.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.nightshade.module.pvp.AutoGG;
import com.nightshade.module.utility.ChatTabs;
import com.nightshade.module.utility.ChatTimestamps;
import com.nightshade.module.utility.ChatTools;
import com.nightshade.module.utility.NickHider;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ChatComponent.class})
public abstract class ChatHudMixin {
   /** Hidden message types and filtered words never reach chat. Wraps the whole method, so nothing else sees them either. */
   @WrapMethod(method = {"addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V"})
   private void nightshade$hide(Component message, MessageSignature signature, GuiMessageSource source, GuiMessageTag tag, Operation<Void> original) {
      if (ChatTools.hidden(message)) {
         AutoGG.onChat(message);
      } else {
         original.call(message, signature, source, tag);
      }
   }

   @ModifyVariable(
      method = {"addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V"},
      at = {@At("HEAD")},
      argsOnly = true,
      ordinal = 0
   )
   private Component nightshade$timestamp(Component message) {
      AutoGG.onChat(message);
      Component hidden = ChatTools.censor(NickHider.chat(message));
      Component shown = ChatTimestamps.decorate(ChatTools.mention(ChatTools.stack((ChatComponent)(Object)this, hidden)));
      ChatTabs.tag(hidden, shown);
      return shown;
   }

   @Inject(method = {"addMessageToDisplayQueue"}, at = @At("HEAD"), cancellable = true)
   private void nightshade$tabFilter(GuiMessage message, CallbackInfo ci) {
      if (!ChatTabs.shows(message.content())) {
         ci.cancel();
      }
   }

   @Inject(method = {"clearMessages"}, at = @At("HEAD"))
   private void nightshade$keepOnRejoin(boolean clearSentHistory, CallbackInfo ci) {
      ChatTabs.beforeClear((ChatComponent)(Object)this, clearSentHistory);
   }

   @ModifyConstant(
      method = {"addMessageToDisplayQueue", "addMessageToQueue"},
      constant = {@Constant(
         intValue = 100
      )}
   )
   private int nightshade$history(int original) {
      return Math.max(original, ChatTools.historyLimit());
   }
}
