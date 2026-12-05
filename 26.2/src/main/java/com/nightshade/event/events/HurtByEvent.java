package com.nightshade.event.events;

import net.minecraft.world.entity.Entity;

public record HurtByEvent(Entity attacker) {
}
