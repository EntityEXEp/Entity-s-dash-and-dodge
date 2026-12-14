package com.entityexep.entitys_dodge;

import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class DodgeAttachments {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, EntitysDodge.MODID);

    // Remaining invincibility frame (i-frame) duration in ticks (20 ticks = 1 second)
    public static final Supplier<AttachmentType<Integer>> IFRAME_TICKS = ATTACHMENT_TYPES.register(
            "iframe_ticks",
            () -> AttachmentType.builder(() -> 0).build()
    );

    // Remaining dodge cooldown in ticks
    public static final Supplier<AttachmentType<Integer>> COOLDOWN_TICKS = ATTACHMENT_TYPES.register(
            "cooldown_ticks",
            () -> AttachmentType.builder(() -> 0).build()
    );
}