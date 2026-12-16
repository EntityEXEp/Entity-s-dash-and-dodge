package com.entityexep.entitys_dodge.api;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;

/**
 * Public NeoForge/datapack tags exposed by Entity's Dash &amp; Dodge.
 */
public final class DodgeTags {
    private DodgeTags() {
    }

    public static final class DamageTypes {
        private DamageTypes() {
        }

        /**
         * Damage types inside this tag bypass dodge invincibility frames (i-frames).
         * Modpacks and datapacks can override or extend:
         * {@code data/entitys_dodge/tags/damage_type/bypasses_dodge_iframes.json}.
         */
        public static final TagKey<DamageType> BYPASSES_DODGE_IFRAMES = TagKey.create(
                Registries.DAMAGE_TYPE,
                ResourceLocation.fromNamespaceAndPath("entitys_dodge", "bypasses_dodge_iframes")
        );
    }
}