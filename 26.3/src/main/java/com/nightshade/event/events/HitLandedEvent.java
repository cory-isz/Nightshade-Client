package com.nightshade.event.events;

import net.minecraft.world.entity.LivingEntity;

public record HitLandedEvent(LivingEntity target) {
}
