package com.nightshade.mixin;

import com.nightshade.module.pvp.AutoGG;
import com.nightshade.module.utility.ChatTabs;
import com.nightshade.module.utility.ChatTimestamps;
import com.nightshade.module.utility.ChatTools;
import com.nightshade.module.utility.NickHider;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ChatComponent.class})
public abstract class ChatHudMixin {
   @ModifyVariable(
      method = {"method_44811(Lnet/minecraft/class_2561;Lnet/minecraft/class_7469;Lnet/minecraft/class_7591;)V"},
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0
   )
   private Component nightshade$timestamp(Component message) {
      AutoGG.onChat(message);
      Component hidden = NickHider.chat(message);
      Component shown = ChatTimestamps.decorate(ChatTools.mention(ChatTools.stack((ChatComponent)(Object)(Object)(Object)(Object)(Object)(Object)(Object)this, hidden)));
      ChatTabs.tag(hidden, shown);
      return shown;
   }

   @Inject(method = {"method_1815"}, at = @At("HEAD"), cancellable = true)
   private void nightshade$tabFilter(GuiMessage message, CallbackInfo ci) {
      if (!ChatTabs.shows(message.content())) {
         ci.cancel();
      }
   }

   @Inject(method = {"method_1808"}, at = @At("HEAD"))
   private void nightshade$keepOnRejoin(boolean clearSentHistory, CallbackInfo ci) {
      ChatTabs.beforeClear((ChatComponent)(Object)this, clearSentHistory);
   }

   @ModifyConstant(
      method = {"method_1815", "method_58744"},
      constant = {@Constant(
         intValue = 100
      )}
   )
   private int nightshade$history(int original) {
      return Math.max(original, ChatTools.historyLimit());
   }
}
