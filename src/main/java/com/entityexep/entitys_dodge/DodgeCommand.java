package com.entityexep.entitys_dodge;

import com.entityexep.entitys_dodge.api.DodgeAPI;
import com.entityexep.entitys_dodge.api.DodgeType;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.Locale;
import java.util.OptionalDouble;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class DodgeCommand {
    private static final String TARGET_ARG = "target";
    private static final String AMOUNT_ARG = "amount";
    private static final String CMD_STAMINA_SET = "commands.entitys_dodge.stamina.set";
    private static final String CMD_STAMINA_MAX_SET = "commands.entitys_dodge.max.set";
    private static final String CMD_STAMINA_MAX_INVALID_MULT = "commands.entitys_dodge.max.invalid_multiplier";
    private static final ResourceLocation COMMAND_MAX_MODIFIER_ID =
            ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "command_max_stamina");

    private DodgeCommand() {
    }

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(buildTree("dodge"));
        dispatcher.register(buildTree("entitysdodge"));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildTree(String rootName) {
        return Commands.literal(rootName)
                .then(buildRefillNode())
                .then(buildStaminaNode())
                .then(buildMaxNode())
                .then(buildInfoNode());
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildRefillNode() {
        return Commands.literal("refill")
                .requires(src -> src.hasPermission(2))
                .executes(ctx -> refill(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                .then(Commands.argument(TARGET_ARG, EntityArgument.player())
                        .executes(ctx -> refill(
                                ctx.getSource(),
                                EntityArgument.getPlayer(ctx, TARGET_ARG)
                        )));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildStaminaNode() {
        return Commands.literal("stamina")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("set")
                        .then(Commands.argument(AMOUNT_ARG, IntegerArgumentType.integer(0, 20))
                                .executes(ctx -> setStamina(
                                        ctx.getSource(),
                                        ctx.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(ctx, AMOUNT_ARG)
                                ))
                                .then(Commands.argument(TARGET_ARG, EntityArgument.player())
                                        .executes(ctx -> setStamina(
                                                ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, TARGET_ARG),
                                                IntegerArgumentType.getInteger(ctx, AMOUNT_ARG)
                                        )))))
                .then(Commands.literal("add")
                        .then(Commands.argument(AMOUNT_ARG, IntegerArgumentType.integer(-20, 20))
                                .executes(ctx -> addStamina(
                                        ctx.getSource(),
                                        ctx.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(ctx, AMOUNT_ARG)
                                ))
                                .then(Commands.argument(TARGET_ARG, EntityArgument.player())
                                        .executes(ctx -> addStamina(
                                                ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, TARGET_ARG),
                                                IntegerArgumentType.getInteger(ctx, AMOUNT_ARG)
                                        )))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildMaxNode() {
        return Commands.literal("max")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("set")
                        .then(Commands.argument(AMOUNT_ARG, IntegerArgumentType.integer(1, 20))
                                .executes(ctx -> setMaxStamina(
                                        ctx.getSource(),
                                        ctx.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(ctx, AMOUNT_ARG)
                                ))
                                .then(Commands.argument(TARGET_ARG, EntityArgument.player())
                                        .executes(ctx -> setMaxStamina(
                                                ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, TARGET_ARG),
                                                IntegerArgumentType.getInteger(ctx, AMOUNT_ARG)
                                        )))))
                .then(Commands.literal("add")
                        .then(Commands.argument(AMOUNT_ARG, IntegerArgumentType.integer(-20, 20))
                                .executes(ctx -> addMaxStamina(
                                        ctx.getSource(),
                                        ctx.getSource().getPlayerOrException(),
                                        IntegerArgumentType.getInteger(ctx, AMOUNT_ARG)
                                ))
                                .then(Commands.argument(TARGET_ARG, EntityArgument.player())
                                        .executes(ctx -> addMaxStamina(
                                                ctx.getSource(),
                                                EntityArgument.getPlayer(ctx, TARGET_ARG),
                                                IntegerArgumentType.getInteger(ctx, AMOUNT_ARG)
                                        )))))
                .then(Commands.literal("reset")
                        .executes(ctx -> resetMaxStamina(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument(TARGET_ARG, EntityArgument.player())
                                .executes(ctx -> resetMaxStamina(
                                        ctx.getSource(),
                                        EntityArgument.getPlayer(ctx, TARGET_ARG)
                                ))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> buildInfoNode() {
        return Commands.literal("info")
                .executes(ctx -> showInfo(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                .then(Commands.argument(TARGET_ARG, EntityArgument.player())
                        .requires(src -> src.hasPermission(2))
                        .executes(ctx -> showInfo(
                                ctx.getSource(),
                                EntityArgument.getPlayer(ctx, TARGET_ARG)
                        )));
    }

    private static int refill(CommandSourceStack source, ServerPlayer target) {
        int maxCharges = DodgeAPI.getMaxStaminaCharges(target);
        target.setData(DodgeAttachments.COOLDOWN_TICKS, 0);
        target.setData(DodgeAttachments.STAMINA_DELAY_TICKS, 0);
        target.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
        DodgeEvents.clearCooldownMax(target);
        DodgeAPI.setStaminaCharges(target, maxCharges);

        source.sendSuccess(
                () -> Component.translatable("commands.entitys_dodge.refill.success", target.getDisplayName()),
                true
        );
        return 1;
    }

    private static int setStamina(CommandSourceStack source, ServerPlayer target, int amount) {
        DodgeAPI.setStaminaCharges(target, amount);
        int actual = DodgeAPI.getStaminaCharges(target);
        int max = DodgeAPI.getMaxStaminaCharges(target);

        String key = amount > max ? "commands.entitys_dodge.stamina.clamped" : CMD_STAMINA_SET;
        source.sendSuccess(
                () -> Component.translatable(key, target.getDisplayName(), actual, max),
                true
        );
        return actual;
    }

    private static int addStamina(CommandSourceStack source, ServerPlayer target, int delta) {
        int before = DodgeAPI.getStaminaCharges(target);
        int requested = before + delta;
        DodgeAPI.addStaminaCharges(target, delta);
        int actual = DodgeAPI.getStaminaCharges(target);
        int max = DodgeAPI.getMaxStaminaCharges(target);

        String key = requested > max ? "commands.entitys_dodge.stamina.clamped" : CMD_STAMINA_SET;
        source.sendSuccess(
                () -> Component.translatable(key, target.getDisplayName(), actual, max),
                true
        );
        return actual;
    }

    private static int setMaxStamina(CommandSourceStack source, ServerPlayer target, int amount) {
        AttributeInstance instance = target.getAttribute(DodgeAttributes.MAX_STAMINA);
        if (instance == null) {
            return 0;
        }
        int currentCharges = DodgeAPI.getStaminaCharges(target);
        if (!applyCommandBonusForTarget(instance, amount)) {
            source.sendFailure(Component.translatable(CMD_STAMINA_MAX_INVALID_MULT, target.getDisplayName()));
            return 0;
        }

        int newMax = DodgeAPI.getMaxStaminaCharges(target);
        DodgeAPI.setStaminaCharges(target, Math.min(newMax, currentCharges));

        source.sendSuccess(
                () -> Component.translatable(CMD_STAMINA_MAX_SET, target.getDisplayName(), newMax),
                true
        );
        return newMax;
    }

    private static int addMaxStamina(CommandSourceStack source, ServerPlayer target, int delta) {
        AttributeInstance instance = target.getAttribute(DodgeAttributes.MAX_STAMINA);
        if (instance == null) {
            return 0;
        }
        int currentMax = DodgeAPI.getMaxStaminaCharges(target);
        int desiredMax = Math.clamp((long) currentMax + delta, 1, 20);
        int currentCharges = DodgeAPI.getStaminaCharges(target);
        if (!applyCommandBonusForTarget(instance, desiredMax)) {
            source.sendFailure(Component.translatable(CMD_STAMINA_MAX_INVALID_MULT, target.getDisplayName()));
            return 0;
        }

        int newMax = DodgeAPI.getMaxStaminaCharges(target);
        int gainedMax = Math.max(0, newMax - currentMax);
        int nextCharges = gainedMax > 0
                ? Math.min(newMax, currentCharges + gainedMax)
                : Math.min(newMax, currentCharges);
        DodgeAPI.setStaminaCharges(target, nextCharges);

        source.sendSuccess(
                () -> Component.translatable(CMD_STAMINA_MAX_SET, target.getDisplayName(), newMax),
                true
        );
        return newMax;
    }

    private static int resetMaxStamina(CommandSourceStack source, ServerPlayer target) {
        AttributeInstance instance = target.getAttribute(DodgeAttributes.MAX_STAMINA);
        if (instance == null) {
            return 0;
        }
        instance.removeModifier(COMMAND_MAX_MODIFIER_ID);
        int newMax = DodgeAPI.getMaxStaminaCharges(target);
        DodgeAPI.setStaminaCharges(target, Math.min(newMax, DodgeAPI.getStaminaCharges(target)));

        source.sendSuccess(
                () -> Component.translatable("commands.entitys_dodge.max.reset", target.getDisplayName(), newMax),
                true
        );
        return newMax;
    }

    private static boolean applyCommandBonusForTarget(AttributeInstance instance, int desiredValue) {
        double addSum = 0.0;
        double baseMultSum = 0.0;
        double totalMult = 1.0;

        for (AttributeModifier modifier : instance.getModifiers()) {
            if (COMMAND_MAX_MODIFIER_ID.equals(modifier.id())) {
                continue;
            }
            switch (modifier.operation()) {
                case ADD_VALUE -> addSum += modifier.amount();
                case ADD_MULTIPLIED_BASE -> baseMultSum += modifier.amount();
                case ADD_MULTIPLIED_TOTAL -> totalMult *= 1.0 + modifier.amount();
            }
        }

        OptionalDouble computed = computeCommandBonus(
                instance.getBaseValue(),
                addSum,
                baseMultSum,
                totalMult,
                desiredValue
        );
        if (computed.isEmpty()) {
            return false;
        }
        applyCommandBonusModifier(instance, computed.getAsDouble());
        return true;
    }

    static OptionalDouble computeCommandBonus(
            double baseValue,
            double addSum,
            double baseMultSum,
            double totalMult,
            int desiredValue
    ) {
        double combinedMult = (1.0 + baseMultSum) * totalMult;
        if (!Double.isFinite(combinedMult) || Math.abs(combinedMult) < 1.0E-6) {
            return OptionalDouble.empty();
        }
        double effectiveBase = baseValue + addSum;
        if (!Double.isFinite(effectiveBase)) {
            return OptionalDouble.empty();
        }
        double bonus = (desiredValue / combinedMult) - effectiveBase;
        if (!Double.isFinite(bonus)) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(bonus);
    }

    private static void applyCommandBonusModifier(AttributeInstance instance, double bonus) {
        if (Math.abs(bonus) < 1.0E-6) {
            instance.removeModifier(COMMAND_MAX_MODIFIER_ID);
            return;
        }
        instance.addOrReplacePermanentModifier(new AttributeModifier(
                COMMAND_MAX_MODIFIER_ID,
                bonus,
                AttributeModifier.Operation.ADD_VALUE
        ));
    }

    private static int showInfo(CommandSourceStack source, ServerPlayer target) {
        Config.Snapshot settings = ServerWorldConfig.getEffectiveSnapshot();
        int charges = DodgeAPI.getStaminaCharges(target);
        int maxCharges = DodgeAPI.getMaxStaminaCharges(target);
        double regenSec = DodgeRules.computeEffectiveRegenTicks(target, settings) / 20.0;
        double cooldownSec = DodgeRules.computeCooldownTicks(target, settings) / 20.0;
        double iFrameSec = DodgeRules.computeIFrameTicks(target, settings) / 20.0;
        // Always report effective base ground dash power so values stay comparable across states
        double basePower = DodgeRules.computeDodgePower(
                target,
                settings,
                DodgeType.DASH_BACK,
                true,
                false
        );

        source.sendSuccess(
                () -> Component.translatable(
                        "commands.entitys_dodge.info",
                        target.getDisplayName(),
                        charges,
                        maxCharges,
                        formatNum(regenSec),
                        formatNum(cooldownSec),
                        formatNum(iFrameSec),
                        formatNum(basePower)
                ),
                false
        );
        return 1;
    }

    private static String formatNum(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}