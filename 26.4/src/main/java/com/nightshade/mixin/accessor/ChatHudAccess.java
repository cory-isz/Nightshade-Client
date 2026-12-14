package com.nightshade.mixin.accessor;

import java.util.List;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({ChatComponent.class})
public interface ChatHudAccess {
   @Accessor("allMessages")
   List<GuiMessage> nightshade$getMessages();

   @Accessor("trimmedMessages")
   List<GuiMessage.Line> nightshade$getLines();

   @Accessor("chatScrollbarPos")
   int nightshade$getScroll();

   @Invoker("refreshTrimmedMessages")
   void nightshade$refresh();
}
