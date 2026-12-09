package com.oculifelis.atramentum.effect;

import com.oculifelis.atramentum.Atramentum;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Ink Fatigue: while it lasts, Codex pages stay put. Started by the Fundamentum Sickness rule in data. */
public final class ModEffects {
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, Atramentum.ID);

    public static final DeferredHolder<MobEffect, MobEffect> INK_FATIGUE = EFFECTS.register("ink_fatigue", Plain::new);

    private ModEffects() {}

    public static void init(IEventBus bus) {
        EFFECTS.register(bus);
    }

    private static final class Plain extends MobEffect {
        Plain() {
            super(MobEffectCategory.NEUTRAL, 0x2b2118);
        }
    }
}
