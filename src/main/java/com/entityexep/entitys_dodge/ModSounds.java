package com.entityexep.entitys_dodge;

import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModSounds {
    private ModSounds() {
    }

    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(Registries.SOUND_EVENT, EntitysDodge.MODID);

    public static final Supplier<SoundEvent> DODGE_DASH = register("dodge_dash");
    public static final Supplier<SoundEvent> DODGE_SWIM = register("dodge_swim");
    public static final Supplier<SoundEvent> PERFECT_DODGE = register("perfect_dodge");
    public static final Supplier<SoundEvent> DODGE_DENIED = register("dodge_denied");

    private static Supplier<SoundEvent> register(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, name);
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }
}