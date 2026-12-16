package com.entityexep.entitys_dodge;

import com.entityexep.entitys_dodge.api.DodgeEvent;
import com.entityexep.entitys_dodge.api.DodgeTags;
import com.entityexep.entitys_dodge.api.DodgeType;
import com.entityexep.entitys_dodge.network.ServerConfigSyncPayload;
import com.entityexep.entitys_dodge.network.StaminaSyncPayload;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

public class DodgeEvents {
    private static final double MAX_ARMOR_POINTS = 20.0;
    private static final Map<UUID, Integer> LAST_SYNCED_REGEN_TICKS = new ConcurrentHashMap<>();

    private DodgeEvents() {
    }

    public static double getArmorFactor(Player player) {
        return Math.min(1.0, Math.max(0, player.getArmorValue()) / MAX_ARMOR_POINTS);
    }

    public static int getEffectiveRegenTicks(Player player) {
        double ticks = Config.getBaseStaminaRegenTicks();
        if (Config.ENABLE_ARMOR_WEIGHT.getAsBoolean()) {
            ticks *= 1.0 + getArmorFactor(player) * Config.ARMOR_REGEN_PENALTY_MAX.get();
        }
        if (Config.ENABLE_HUNGER_PENALTY.getAsBoolean()
                && !player.isCreative()
                && player.getFoodData().getFoodLevel() <= Config.WEAK_DODGE_HUNGER_THRESHOLD.get()) {
            ticks *= Config.WEAK_DODGE_REGEN_MULTIPLIER.get();
        }
        return Math.max(1, (int) Math.round(ticks));
    }

    public static void syncStamina(ServerPlayer player) {
        int maxCharges = Config.MAX_STAMINA_CHARGES.get();
        int charges = player.getData(DodgeAttachments.STAMINA_CHARGES);
        if (charges < 0 || charges > maxCharges) {
            charges = maxCharges;
            player.setData(DodgeAttachments.STAMINA_CHARGES, charges);
            player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
        } else if (charges == maxCharges && player.getData(DodgeAttachments.STAMINA_REGEN_TICKS) != 0) {
            player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
        }

        int regenNeeded = getEffectiveRegenTicks(player);
        LAST_SYNCED_REGEN_TICKS.put(player.getUUID(), regenNeeded);

        PacketDistributor.sendToPlayer(player, new StaminaSyncPayload(
                charges,
                maxCharges,
                player.getData(DodgeAttachments.STAMINA_REGEN_TICKS),
                regenNeeded,
                player.getData(DodgeAttachments.STAMINA_DELAY_TICKS)
        ));
    }

    public static void syncServerConfig(ServerPlayer player) {
        int blockHungerThreshold = Config.ENABLE_HUNGER_PENALTY.getAsBoolean()
                ? Config.BLOCK_DODGE_HUNGER_THRESHOLD.get()
                : -1;
        PacketDistributor.sendToPlayer(player, new ServerConfigSyncPayload(
                Config.getCooldownTicks(),
                blockHungerThreshold,
                Config.INFINITE_STAMINA_IN_CREATIVE.getAsBoolean(),
                Config.ALLOW_IN_AIR.getAsBoolean(),
                Config.ALLOW_IN_WATER.getAsBoolean(),
                Config.BACKSTEP_WHEN_STILL.getAsBoolean(),
                Config.ALLOW_WHILE_USING_ITEM.getAsBoolean()
        ));
    }

    public static void onConfigReloading(ModConfigEvent.Reloading event) {
        if (event.getConfig().getSpec() != Config.SPEC) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        server.execute(() -> syncAllPlayers(server));
    }

    public static void syncAllPlayers(MinecraftServer server) {
        if (server == null || server.isStopped()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            syncServerConfig(player);
            syncStamina(player);
        }
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncServerConfig(player);
            syncStamina(player);
        }
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            LAST_SYNCED_REGEN_TICKS.remove(player.getUUID());
        }
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        LAST_SYNCED_REGEN_TICKS.clear();
    }

    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (!event.isEndConquered()) {
            player.setData(DodgeAttachments.STAMINA_CHARGES, Config.MAX_STAMINA_CHARGES.get());
            player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
            player.setData(DodgeAttachments.STAMINA_DELAY_TICKS, 0);
            player.setData(DodgeAttachments.IFRAME_TICKS, 0);
            player.setData(DodgeAttachments.COOLDOWN_TICKS, 0);
            player.setData(DodgeAttachments.PERFECT_DODGE_TRIGGERED, false);
        }
        syncServerConfig(player);
        syncStamina(player);
    }

    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            syncServerConfig(player);
            syncStamina(player);
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        tickTimers(player);
        tickStaminaRegen(player);
    }

    private static void tickTimers(ServerPlayer player) {
        int iFrames = player.getData(DodgeAttachments.IFRAME_TICKS);
        if (iFrames > 0) {
            int nextIFrames = iFrames - 1;
            player.setData(DodgeAttachments.IFRAME_TICKS, nextIFrames);
            if (nextIFrames == 0) {
                player.setData(DodgeAttachments.PERFECT_DODGE_TRIGGERED, false);
            }
        }

        int cooldown = player.getData(DodgeAttachments.COOLDOWN_TICKS);
        if (cooldown > 0) {
            player.setData(DodgeAttachments.COOLDOWN_TICKS, cooldown - 1);
        }
    }

    private static void tickStaminaRegen(ServerPlayer player) {
        int maxCharges = Config.MAX_STAMINA_CHARGES.get();
        int charges = player.getData(DodgeAttachments.STAMINA_CHARGES);
        if (charges < 0) {
            player.setData(DodgeAttachments.STAMINA_CHARGES, maxCharges);
            player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
            player.setData(DodgeAttachments.STAMINA_DELAY_TICKS, 0);
            syncStamina(player);
            return;
        }
        if (charges > maxCharges) {
            charges = maxCharges;
            player.setData(DodgeAttachments.STAMINA_CHARGES, charges);
            player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
            syncStamina(player);
        }

        int delay = player.getData(DodgeAttachments.STAMINA_DELAY_TICKS);
        if (delay > 0) {
            player.setData(DodgeAttachments.STAMINA_DELAY_TICKS, delay - 1);
            return;
        }

        if (charges < maxCharges) {
            int regen = player.getData(DodgeAttachments.STAMINA_REGEN_TICKS) + 1;
            int regenNeeded = getEffectiveRegenTicks(player);
            if (regen >= regenNeeded) {
                player.setData(DodgeAttachments.STAMINA_CHARGES, charges + 1);
                player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
                syncStamina(player);
            } else {
                player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, regen);
                Integer lastSynced = LAST_SYNCED_REGEN_TICKS.get(player.getUUID());
                if (lastSynced == null || lastSynced != regenNeeded) {
                    syncStamina(player);
                }
            }
        } else if (player.getData(DodgeAttachments.STAMINA_REGEN_TICKS) != 0) {
            player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
        }
    }

    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.getData(DodgeAttachments.IFRAME_TICKS) <= 0 || event.getAmount() <= 0.0F) {
            return;
        }

        DamageSource source = event.getSource();
        if (!canEvadeDamageSource(source)) {
            return;
        }

        event.setCanceled(true);

        if (!Config.ENABLE_PERFECT_DODGE.getAsBoolean()
                || Boolean.TRUE.equals(player.getData(DodgeAttachments.PERFECT_DODGE_TRIGGERED))) {
            return;
        }

        boolean validPerfectSource = source.getEntity() != null
                || source.getDirectEntity() != null
                || source.is(DamageTypeTags.IS_EXPLOSION);
        if (!validPerfectSource) {
            return;
        }

        triggerPerfectDodge(player, source, event.getAmount());
    }

    private static void triggerPerfectDodge(ServerPlayer player, DamageSource source, float evadedDamage) {
        DodgeType dodgeType = DodgeType.fromName(player.getData(DodgeAttachments.LAST_DODGE_TYPE));
        int refund = Config.PERFECT_DODGE_STAMINA_REFUND.get();
        int speedTicks = Config.secondsToTicks(Config.PERFECT_DODGE_SPEED_SECONDS.get());

        DodgeEvent.Perfect perfectEvent = new DodgeEvent.Perfect(
                player,
                dodgeType,
                source,
                evadedDamage,
                refund,
                speedTicks > 0,
                speedTicks,
                0
        );
        NeoForge.EVENT_BUS.post(perfectEvent);
        if (perfectEvent.isCanceled()) {
            return;
        }

        player.setData(DodgeAttachments.PERFECT_DODGE_TRIGGERED, true);
        player.awardStat(ModStats.PERFECT_DODGES.get());

        int actualRefund = perfectEvent.getStaminaRefund();
        if (actualRefund > 0) {
            int maxCharges = Config.MAX_STAMINA_CHARGES.get();
            int currentCharges = player.getData(DodgeAttachments.STAMINA_CHARGES);
            int updatedCharges = Math.min(maxCharges, Math.max(0, currentCharges) + actualRefund);
            player.setData(DodgeAttachments.STAMINA_CHARGES, updatedCharges);
            player.setData(DodgeAttachments.STAMINA_DELAY_TICKS, 0);
            if (updatedCharges >= maxCharges) {
                player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
            }
            syncStamina(player);
        }

        int actualSpeedTicks = perfectEvent.getSpeedDurationTicks();
        if (perfectEvent.shouldGrantSpeedBoost() && actualSpeedTicks > 0) {
            player.addEffect(new MobEffectInstance(
                    MobEffects.MOVEMENT_SPEED,
                    actualSpeedTicks,
                    perfectEvent.getSpeedAmplifier(),
                    false,
                    true,
                    true
            ));
        }

        if (player.level() instanceof ServerLevel level) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    ModSounds.PERFECT_DODGE.get(), SoundSource.PLAYERS, 0.75F, 1.55F);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    player.getX(), player.getY() + 1.0, player.getZ(),
                    16, 0.45, 0.45, 0.45, 0.08);
        }
    }

    private static boolean canEvadeDamageSource(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false;
        }
        return !source.is(DodgeTags.DamageTypes.BYPASSES_DODGE_IFRAMES);
    }
}