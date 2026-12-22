package com.entityexep.entitys_dodge;

import com.entityexep.entitys_dodge.api.DodgeType;
import com.mojang.serialization.Codec;
import java.util.function.Supplier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class DodgeAttachments {
    private DodgeAttachments() {
    }

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, EntitysDodge.MODID);

    // Remaining invincibility frame (i-frame) duration in ticks (20 ticks = 1 second)
    public static final Supplier<AttachmentType<Integer>> IFRAME_TICKS = ATTACHMENT_TYPES.register(
            "iframe_ticks",
            () -> AttachmentType.builder(() -> 0).build()
    );

    // Remaining ticks during which the player is actively executing a dodge motion
    public static final Supplier<AttachmentType<Integer>> ACTIVE_DODGE_TICKS = ATTACHMENT_TYPES.register(
            "active_dodge_ticks",
            () -> AttachmentType.builder(() -> 0).build()
    );

    // Remaining ticks to hold Pose.SWIMMING after a swim-dash (e.g. dolphin-leap out of water)
    public static final Supplier<AttachmentType<Integer>> SWIM_POSE_TICKS = ATTACHMENT_TYPES.register(
            "swim_pose_ticks",
            () -> AttachmentType.builder(() -> 0).build()
    );

    // True once a swim-dash leaves water into air, so splash-down resumes swimming smoothly
    public static final Supplier<AttachmentType<Boolean>> SWIM_LEAP_AIRBORNE = ATTACHMENT_TYPES.register(
            "swim_leap_airborne",
            () -> AttachmentType.builder(() -> false).build()
    );

    // Minimum delay between consecutive dodges in ticks
    public static final Supplier<AttachmentType<Integer>> COOLDOWN_TICKS = ATTACHMENT_TYPES.register(
            "cooldown_ticks",
            () -> AttachmentType.builder(() -> 0).build()
    );

    // Ground-grace ticks after stepping off a ledge without jumping (coyote time)
    public static final Supplier<AttachmentType<Integer>> COYOTE_TICKS = ATTACHMENT_TYPES.register(
            "coyote_ticks",
            () -> AttachmentType.builder(() -> 0).build()
    );

    // Current stamina charges (-1 means uninitialized; filled to max on first tick/login).
    // Copied across End portal return (!isWasDeath) in DodgeEvents.onPlayerClone.
    public static final Supplier<AttachmentType<Integer>> STAMINA_CHARGES = ATTACHMENT_TYPES.register(
            "stamina_charges",
            () -> AttachmentType.builder(() -> -1).serialize(Codec.INT).build()
    );

    // Progress in ticks toward restoring the next stamina charge.
    // Copied across End portal return (!isWasDeath) in DodgeEvents.onPlayerClone.
    public static final Supplier<AttachmentType<Integer>> STAMINA_REGEN_TICKS = ATTACHMENT_TYPES.register(
            "stamina_regen_ticks",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).build()
    );

    // Delay in ticks after dodging before stamina continues regenerating.
    // Persisted across relogs and copied across End portal return (!isWasDeath) in DodgeEvents.onPlayerClone.
    public static final Supplier<AttachmentType<Integer>> STAMINA_DELAY_TICKS = ATTACHMENT_TYPES.register(
            "stamina_delay_ticks",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT).build()
    );

    // Last config values applied to attribute base values (-1.0 sentinel = not applied yet).
    // Copied across End portal return (!isWasDeath) only; intentionally reset on death.
    public static final Supplier<AttachmentType<Double>> LAST_CONFIG_MAX_STAMINA = ATTACHMENT_TYPES.register(
            "last_config_max_stamina",
            () -> AttachmentType.builder(() -> -1.0).serialize(Codec.DOUBLE).build()
    );

    public static final Supplier<AttachmentType<Double>> LAST_CONFIG_DODGE_POWER = ATTACHMENT_TYPES.register(
            "last_config_dodge_power",
            () -> AttachmentType.builder(() -> -1.0).serialize(Codec.DOUBLE).build()
    );

    public static final Supplier<AttachmentType<Double>> LAST_CONFIG_IFRAME_SECONDS = ATTACHMENT_TYPES.register(
            "last_config_iframe_seconds",
            () -> AttachmentType.builder(() -> -1.0).serialize(Codec.DOUBLE).build()
    );

    // Name of the active/most recent DodgeType (used by Perfect Dodge events)
    public static final Supplier<AttachmentType<String>> LAST_DODGE_TYPE = ATTACHMENT_TYPES.register(
            "last_dodge_type",
            () -> AttachmentType.builder(DodgeType.DASH_BACK::name).build()
    );

    // Prevents granting multiple Perfect Dodge rewards during a single dodge
    public static final Supplier<AttachmentType<Boolean>> PERFECT_DODGE_TRIGGERED = ATTACHMENT_TYPES.register(
            "perfect_dodge_triggered",
            () -> AttachmentType.builder(() -> false).build()
    );

    public static int getOrInitStaminaCharges(Player player, int maxCharges) {
        int charges = player.getData(STAMINA_CHARGES);
        if (charges < 0 || charges > maxCharges) {
            charges = Math.max(1, maxCharges);
            player.setData(STAMINA_CHARGES, charges);
            player.setData(STAMINA_REGEN_TICKS, 0);
        }
        return Mth.clamp(charges, 0, Math.max(1, maxCharges));
    }

    public static DodgeType parseDodgeType(String name) {
        if (name == null) {
            return DodgeType.DASH_BACK;
        }
        try {
            return DodgeType.valueOf(name);
        } catch (IllegalArgumentException ex) {
            return DodgeType.DASH_BACK;
        }
    }
}