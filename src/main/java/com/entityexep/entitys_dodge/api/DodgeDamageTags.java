package com.entityexep.entitys_dodge.api;

import com.entityexep.entitys_dodge.EntitysDodge;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;

public final class DodgeDamageTags {
    private DodgeDamageTags() {
    }

    /**
     * Damage types in this tag bypass dodge invincibility frames (i-frames).
     */
    public static final TagKey<DamageType> UNAVOIDABLE = TagKey.create(
            Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "unavoidable")
    );

    /**
     * Damage types in this tag can be evaded if not unavoidable,
     * but will not trigger Perfect Dodge rewards.
     */
    public static final TagKey<DamageType> PREVENTS_PERFECT_DODGE = TagKey.create(
            Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "prevents_perfect_dodge")
    );
}