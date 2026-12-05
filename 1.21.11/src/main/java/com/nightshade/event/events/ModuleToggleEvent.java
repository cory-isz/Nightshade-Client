package com.nightshade.event.events;

import com.nightshade.module.Module;

public record ModuleToggleEvent(Module module, boolean enabled) {
}
