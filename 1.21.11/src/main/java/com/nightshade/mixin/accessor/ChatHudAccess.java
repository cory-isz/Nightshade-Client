package com.nightshade.mixin.accessor;

import java.util.List;
import net.minecraft.client.GuiMessage;
import net.minecraft.client.gui.components.ChatComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({ChatComponent.class})
public interface ChatHudAccess {
   @Accessor("field_2061")
   List<GuiMessage> nightshade$getMessages();

   @Accessor("field_2064")
   List<GuiMessage.Line> nightshade$getLines();

   @Accessor("field_2066")
   int nightshade$getScroll();

   @Invoker("method_44813")
   void nightshade$refresh();
}
