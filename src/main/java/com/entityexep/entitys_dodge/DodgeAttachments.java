package com.entityexep.entitys_dodge;

import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class DodgeAttachments {
    private DodgeAttachments() {
    }

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, EntitysDodge.MODID);

    // Remaining invincibility frame (i-frame) duration in ticks (20 ticks = 1 second)
    public static final Supplier<AttachmentType<Integer>> IFRAME_TICKS = ATTACHMENT_TYPES.register(
            "iframe_ticks",
            () -> AttachmentType.builder(() -> 0).build()
    );

    // Minimum delay between consecutive dodges in ticks
    public static final Supplier<AttachmentType<Integer>> COOLDOWN_TICKS = ATTACHMENT_TYPES.register(
            "cooldown_ticks",
            () -> AttachmentType.builder(() -> 0).build()
    );

    // Current stamina charges (-1 means uninitialized; filled to max on first tick/login)
    public static final Supplier<AttachmentType<Integer>> STAMINA_CHARGES = ATTACHMENT_TYPES.register(
            "stamina_charges",
            () -> AttachmentType.builder(() -> -1).build()
    );

    // Progress in ticks toward restoring the next stamina charge
    public static final Supplier<AttachmentType<Integer>> STAMINA_REGEN_TICKS = ATTACHMENT_TYPES.register(
            "stamina_regen_ticks",
            () -> AttachmentType.builder(() -> 0).build()
    );

    // Delay in ticks after dodging before stamina continues regenerating
    public static final Supplier<AttachmentType<Integer>> STAMINA_DELAY_TICKS = ATTACHMENT_TYPES.register(
            "stamina_delay_ticks",
            () -> AttachmentType.builder(() -> 0).build()
    );

    // Name of the active/most recent DodgeType (used by Perfect Dodge events)
    public static final Supplier<AttachmentType<String>> LAST_DODGE_TYPE = ATTACHMENT_TYPES.register(
            "last_dodge_type",
            () -> AttachmentType.builder(() -> "DASH_BACK").build()
    );

    // Prevents granting multiple Perfect Dodge rewards during a single dodge
    public static final Supplier<AttachmentType<Boolean>> PERFECT_DODGE_TRIGGERED = ATTACHMENT_TYPES.register(
            "perfect_dodge_triggered",
            () -> AttachmentType.builder(() -> false).build()
    );

    // Active ground-slide ticks and normalized horizontal direction for smooth flat dodging
    public static final Supplier<AttachmentType<Integer>> SLIDE_TICKS = ATTACHMENT_TYPES.register(
            "slide_ticks",
            () -> AttachmentType.builder(() -> 0).build()
    );

    public static final Supplier<AttachmentType<Double>> SLIDE_DIR_X = ATTACHMENT_TYPES.register(
            "slide_dir_x",
            () -> AttachmentType.builder(() -> 0.0).build()
    );

    public static final Supplier<AttachmentType<Double>> SLIDE_DIR_Z = ATTACHMENT_TYPES.register(
            "slide_dir_z",
            () -> AttachmentType.builder(() -> 0.0).build()
    );

    public static final Supplier<AttachmentType<Double>> SLIDE_SPEED = ATTACHMENT_TYPES.register(
            "slide_speed",
            () -> AttachmentType.builder(() -> 0.0).build()
    );
}