package com.entityexep.entitys_dodge;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.PercentageAttribute;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class DodgeAttributes {
    private static final String KEY_PREFIX = "attribute." + EntitysDodge.MODID + ".";

    private DodgeAttributes() {
    }

    public static final DeferredRegister<Attribute> ATTRIBUTES =
            DeferredRegister.create(BuiltInRegistries.ATTRIBUTE, EntitysDodge.MODID);

    public static final Holder<Attribute> MAX_STAMINA = ATTRIBUTES.register(
            "max_stamina",
            () -> new RangedAttribute(KEY_PREFIX + "max_stamina", 3.0, 1.0, 20.0).setSyncable(true)
    );

    public static final Holder<Attribute> STAMINA_REGEN_SPEED = ATTRIBUTES.register(
            "stamina_regen_speed",
            () -> new PercentageAttribute(KEY_PREFIX + "stamina_regen_speed", 1.0, 0.1, 10.0).setSyncable(true)
    );

    public static final Holder<Attribute> DODGE_POWER = ATTRIBUTES.register(
            "dodge_power",
            () -> new RangedAttribute(KEY_PREFIX + "dodge_power", 1.15, 0.1, 5.0).setSyncable(true)
    );

    public static final Holder<Attribute> IFRAME_DURATION = ATTRIBUTES.register(
            "iframe_duration",
            () -> new RangedAttribute(KEY_PREFIX + "iframe_duration", 0.35, 0.0, 5.0).setSyncable(true)
    );

    public static final Holder<Attribute> COOLDOWN_MULTIPLIER = ATTRIBUTES.register(
            "cooldown_multiplier",
            () -> new PercentageAttribute(KEY_PREFIX + "cooldown_multiplier", 1.0, 0.1, 5.0)
                    .setSyncable(true)
                    .setSentiment(Attribute.Sentiment.NEGATIVE)
    );

    public static void onEntityAttributeModification(EntityAttributeModificationEvent event) {
        addIfAbsent(event, MAX_STAMINA);
        addIfAbsent(event, STAMINA_REGEN_SPEED);
        addIfAbsent(event, DODGE_POWER);
        addIfAbsent(event, IFRAME_DURATION);
        addIfAbsent(event, COOLDOWN_MULTIPLIER);
    }

    private static void addIfAbsent(EntityAttributeModificationEvent event, Holder<Attribute> attribute) {
        if (!event.has(EntityType.PLAYER, attribute)) {
            event.add(EntityType.PLAYER, attribute);
        }
    }

    public static void applyConfigBaseValues(Player player, Config.Snapshot config) {
        setBaseValueIfPresent(player, MAX_STAMINA, config.maxStaminaCharges());
        setBaseValueIfPresent(player, DODGE_POWER, config.dodgePower());
        setBaseValueIfPresent(player, IFRAME_DURATION, config.iFrameSeconds());
    }

    private static void setBaseValueIfPresent(Player player, Holder<Attribute> attribute, double value) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null && Double.compare(instance.getBaseValue(), value) != 0) {
            instance.setBaseValue(value);
        }
    }

    public static double getMaxStamina(Player player, double fallback) {
        return getValueOrFallback(player, MAX_STAMINA, fallback);
    }

    public static double getRegenSpeedMultiplier(Player player) {
        return Math.max(0.1, getValueOrFallback(player, STAMINA_REGEN_SPEED, 1.0));
    }

    public static double getDodgePower(Player player, double fallback) {
        return getValueOrFallback(player, DODGE_POWER, fallback);
    }

    public static double getIFrameSeconds(Player player, double fallback) {
        return Math.max(0.0, getValueOrFallback(player, IFRAME_DURATION, fallback));
    }

    public static double getCooldownMultiplier(Player player) {
        return Math.max(0.1, getValueOrFallback(player, COOLDOWN_MULTIPLIER, 1.0));
    }

    private static double getValueOrFallback(Player player, Holder<Attribute> attribute, double fallback) {
        AttributeInstance instance = player.getAttribute(attribute);
        return instance != null ? instance.getValue() : fallback;
    }
}