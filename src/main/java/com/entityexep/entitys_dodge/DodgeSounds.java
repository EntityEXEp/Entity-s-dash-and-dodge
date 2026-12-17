package com.entityexep.entitys_dodge;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class DodgeSounds {
    private DodgeSounds() {
    }

    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(BuiltInRegistries.SOUND_EVENT, EntitysDodge.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> DODGE_ROLL = register("dodge_roll");
    public static final DeferredHolder<SoundEvent, SoundEvent> DODGE_DASH = register("dodge_dash");
    public static final DeferredHolder<SoundEvent, SoundEvent> DODGE_AIR = register("dodge_air");
    public static final DeferredHolder<SoundEvent, SoundEvent> DODGE_WATER = register("dodge_water");
    public static final DeferredHolder<SoundEvent, SoundEvent> PERFECT_DODGE = register("perfect_dodge");

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, name);
        return SOUND_EVENTS.register(name, () -> SoundEvent.createVariableRangeEvent(id));
    }
}