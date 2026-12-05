package com.nightshade.event.events;

import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;

public record WorldChangeEvent(@Nullable ClientLevel world) {
}
