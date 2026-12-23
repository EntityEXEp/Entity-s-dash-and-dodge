package com.entityexep.entitys_dodge;

import com.entityexep.entitys_dodge.api.DodgeDamageTags;
import com.entityexep.entitys_dodge.api.DodgeEvent;
import com.entityexep.entitys_dodge.api.DodgeType;
import com.entityexep.entitys_dodge.network.ServerConfigSyncPayload;
import com.entityexep.entitys_dodge.network.StaminaSyncPayload;
import com.entityexep.entitys_dodge.network.SwimLeapSyncPayload;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

public final class DodgeEvents {
    private static final int REQUEST_PROCESS_BURST = 6;
    private static final int REQUEST_PROCESS_REFILL_INTERVAL_TICKS = 1;
    private static final int FAILED_EVENT_BURST = 3;
    private static final int FAILED_EVENT_REFILL_INTERVAL_TICKS = 4;
    private static final int REJECT_RESPONSE_BURST = 8;
    private static final int REJECT_RESPONSE_REFILL_INTERVAL_TICKS = 1;
    private static final int REJECT_RESYNC_INTERVAL_TICKS = 4;
    private static final int REJECT_DENY_MSG_INTERVAL_TICKS = 4;

    private static final Map<UUID, Integer> LAST_SYNCED_REGEN_TICKS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> LAST_SYNCED_MAX_CHARGES = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> LAST_COOLDOWN_MAX = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> LAST_REQUEST_ID = new ConcurrentHashMap<>();
    private static final Map<UUID, RateBucket> REQUEST_PROCESS_BUCKETS = new ConcurrentHashMap<>();
    private static final Map<UUID, RateBucket> FAILED_EVENT_BUCKETS = new ConcurrentHashMap<>();
    private static final Map<UUID, RateBucket> REJECT_RESPONSE_BUCKETS = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> LAST_REJECT_RESYNC_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Integer> LAST_DENY_MSG_TICK = new ConcurrentHashMap<>();
    private static final Map<UUID, Double> LAST_TICK_Y = new ConcurrentHashMap<>();

    private DodgeEvents() {
    }

    public static void recordCooldownMax(ServerPlayer player, int cooldownTicks) {
        LAST_COOLDOWN_MAX.put(player.getUUID(), Math.max(1, cooldownTicks));
    }

    public static void clearCooldownMax(ServerPlayer player) {
        LAST_COOLDOWN_MAX.remove(player.getUUID());
    }

    public static void recordProcessedRequest(ServerPlayer player, int requestId) {
        LAST_REQUEST_ID.put(player.getUUID(), requestId);
    }

    public static boolean tryAcquireRequestProcess(ServerPlayer player) {
        return tryAcquireToken(
                REQUEST_PROCESS_BUCKETS,
                player,
                REQUEST_PROCESS_BURST,
                REQUEST_PROCESS_REFILL_INTERVAL_TICKS
        );
    }

    public static boolean hasFailedEventToken(ServerPlayer player) {
        return peekTokens(
                FAILED_EVENT_BUCKETS,
                player,
                FAILED_EVENT_BURST,
                FAILED_EVENT_REFILL_INTERVAL_TICKS
        ) > 0;
    }

    public static void consumeFailedEventToken(ServerPlayer player) {
        tryAcquireToken(
                FAILED_EVENT_BUCKETS,
                player,
                FAILED_EVENT_BURST,
                FAILED_EVENT_REFILL_INTERVAL_TICKS
        );
    }

    public static boolean tryAcquireRejectResponse(ServerPlayer player) {
        return tryAcquireToken(
                REJECT_RESPONSE_BUCKETS,
                player,
                REJECT_RESPONSE_BURST,
                REJECT_RESPONSE_REFILL_INTERVAL_TICKS
        );
    }

    public static boolean tryAcquireRejectResync(ServerPlayer player) {
        return tryAcquireInterval(LAST_REJECT_RESYNC_TICK, player, REJECT_RESYNC_INTERVAL_TICKS);
    }

    public static boolean tryAcquireDenyMessage(ServerPlayer player) {
        return tryAcquireInterval(LAST_DENY_MSG_TICK, player, REJECT_DENY_MSG_INTERVAL_TICKS);
    }

    private static int peekTokens(
            Map<UUID, RateBucket> buckets,
            ServerPlayer player,
            int burst,
            int refillIntervalTicks
    ) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return burst;
        }
        int nowTick = server.getTickCount();
        RateBucket bucket = buckets.get(player.getUUID());
        if (bucket == null || nowTick < bucket.lastRefillTick()) {
            return burst;
        }
        int refilled = (nowTick - bucket.lastRefillTick()) / refillIntervalTicks;
        return Math.min(burst, bucket.tokens() + refilled);
    }

    private static boolean tryAcquireToken(
            Map<UUID, RateBucket> buckets,
            ServerPlayer player,
            int burst,
            int refillIntervalTicks
    ) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return true;
        }
        int nowTick = server.getTickCount();
        UUID uuid = player.getUUID();
        RateBucket bucket = buckets.get(uuid);
        int tokens;
        int lastRefillTick;
        if (bucket == null || nowTick < bucket.lastRefillTick()) {
            tokens = burst;
            lastRefillTick = nowTick;
        } else {
            int refilled = (nowTick - bucket.lastRefillTick()) / refillIntervalTicks;
            if (refilled > 0) {
                tokens = Math.min(burst, bucket.tokens() + refilled);
                lastRefillTick = bucket.lastRefillTick() + refilled * refillIntervalTicks;
            } else {
                tokens = bucket.tokens();
                lastRefillTick = bucket.lastRefillTick();
            }
        }
        if (tokens <= 0) {
            return false;
        }
        buckets.put(uuid, new RateBucket(tokens - 1, lastRefillTick));
        return true;
    }

    private static boolean tryAcquireInterval(Map<UUID, Integer> map, ServerPlayer player, int minIntervalTicks) {
        MinecraftServer server = player.getServer();
        if (server == null) {
            return true;
        }
        int nowTick = server.getTickCount();
        UUID uuid = player.getUUID();
        Integer lastTick = map.get(uuid);
        if (lastTick != null && nowTick >= lastTick && nowTick - lastTick < minIntervalTicks) {
            return false;
        }
        map.put(uuid, nowTick);
        return true;
    }

    public static void syncStamina(ServerPlayer player) {
        syncStamina(player, false);
    }

    public static void syncStamina(ServerPlayer player, boolean perfectDodgeFlash) {
        Config.Snapshot settings = ServerWorldConfig.getEffectiveSnapshot();
        int maxCharges = DodgeRules.computeMaxStaminaCharges(player, settings);
        int charges = DodgeAttachments.getOrInitStaminaCharges(player, maxCharges);
        if (charges == maxCharges && player.getData(DodgeAttachments.STAMINA_REGEN_TICKS) != 0) {
            player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
        }

        int regenNeeded = DodgeRules.computeEffectiveRegenTicks(player, settings);
        UUID uuid = player.getUUID();
        LAST_SYNCED_REGEN_TICKS.put(uuid, regenNeeded);
        LAST_SYNCED_MAX_CHARGES.put(uuid, maxCharges);

        int cooldownTicks = Math.max(0, player.getData(DodgeAttachments.COOLDOWN_TICKS));
        int defaultMaxCooldown = DodgeRules.computeCooldownTicks(player, settings);
        int maxCooldown = cooldownTicks > 0
                ? Math.max(cooldownTicks, LAST_COOLDOWN_MAX.getOrDefault(uuid, defaultMaxCooldown))
                : defaultMaxCooldown;

        PacketDistributor.sendToPlayer(player, new StaminaSyncPayload(
                new StaminaSyncPayload.StaminaState(
                        charges,
                        maxCharges,
                        player.getData(DodgeAttachments.STAMINA_REGEN_TICKS),
                        regenNeeded,
                        player.getData(DodgeAttachments.STAMINA_DELAY_TICKS)
                ),
                new StaminaSyncPayload.CooldownState(cooldownTicks, maxCooldown),
                perfectDodgeFlash,
                LAST_REQUEST_ID.getOrDefault(uuid, 0)
        ));
    }

    public static void syncServerConfig(ServerPlayer player) {
        Config.Snapshot settings = ServerWorldConfig.getEffectiveSnapshot();
        DodgeAttributes.applyConfigBaseValues(player, settings);
        PacketDistributor.sendToPlayer(player, new ServerConfigSyncPayload(
                settings,
                ServerWorldConfig.isOverrideEnabled()
        ));
    }

    public static void onConfigLoading(ModConfigEvent.Loading event) {
        handleConfigChange(event.getConfig().getSpec());
    }

    public static void onConfigReloading(ModConfigEvent.Reloading event) {
        handleConfigChange(event.getConfig().getSpec());
    }

    private static void handleConfigChange(Object spec) {
        if (spec != Config.SPEC && spec != ServerWorldConfig.SPEC) {
            return;
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        server.execute(() -> syncAllPlayers(server));
    }

    private static void syncAllPlayers(MinecraftServer server) {
        if (server.isStopped()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            syncServerConfig(player);
            syncStamina(player);
        }
    }

    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            LAST_REQUEST_ID.remove(player.getUUID());
            LAST_TICK_Y.remove(player.getUUID());
            player.setData(DodgeAttachments.COYOTE_TICKS, 0);
            syncServerConfig(player);
            syncStamina(player);
        }
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clearForcedSwimPose(player);
            player.setData(DodgeAttachments.COYOTE_TICKS, 0);
            clearPlayerTracking(player.getUUID());
        }
    }

    @SuppressWarnings("java:S1172") // Required parameter for NeoForge event listener signature
    public static void onServerStopping(ServerStoppingEvent event) {
        LAST_SYNCED_REGEN_TICKS.clear();
        LAST_SYNCED_MAX_CHARGES.clear();
        LAST_COOLDOWN_MAX.clear();
        LAST_REQUEST_ID.clear();
        REQUEST_PROCESS_BUCKETS.clear();
        FAILED_EVENT_BUCKETS.clear();
        REJECT_RESPONSE_BUCKETS.clear();
        LAST_REJECT_RESYNC_TICK.clear();
        LAST_DENY_MSG_TICK.clear();
        LAST_TICK_Y.clear();
    }

    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (event.isWasDeath()) {
            return;
        }
        if (!(event.getOriginal() instanceof ServerPlayer original)
                || !(event.getEntity() instanceof ServerPlayer cloned)) {
            return;
        }
        cloned.setData(DodgeAttachments.STAMINA_CHARGES, original.getData(DodgeAttachments.STAMINA_CHARGES));
        cloned.setData(DodgeAttachments.STAMINA_REGEN_TICKS, original.getData(DodgeAttachments.STAMINA_REGEN_TICKS));
        cloned.setData(DodgeAttachments.STAMINA_DELAY_TICKS, original.getData(DodgeAttachments.STAMINA_DELAY_TICKS));
        cloned.setData(DodgeAttachments.LAST_CONFIG_MAX_STAMINA, original.getData(DodgeAttachments.LAST_CONFIG_MAX_STAMINA));
        cloned.setData(DodgeAttachments.LAST_CONFIG_DODGE_POWER, original.getData(DodgeAttachments.LAST_CONFIG_DODGE_POWER));
        cloned.setData(DodgeAttachments.LAST_CONFIG_IFRAME_SECONDS, original.getData(DodgeAttachments.LAST_CONFIG_IFRAME_SECONDS));
    }

    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        Config.Snapshot settings = ServerWorldConfig.getEffectiveSnapshot();
        DodgeAttributes.applyConfigBaseValues(player, settings);
        LAST_TICK_Y.remove(player.getUUID());
        player.setData(DodgeAttachments.COYOTE_TICKS, 0);

        if (!event.isEndConquered()) {
            int maxCharges = DodgeRules.computeMaxStaminaCharges(player, settings);
            player.setData(DodgeAttachments.STAMINA_CHARGES, maxCharges);
            player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
            player.setData(DodgeAttachments.STAMINA_DELAY_TICKS, 0);
            player.setData(DodgeAttachments.IFRAME_TICKS, 0);
            player.setData(DodgeAttachments.ACTIVE_DODGE_TICKS, 0);
            clearForcedSwimPose(player);
            player.setData(DodgeAttachments.COOLDOWN_TICKS, 0);
            player.setData(DodgeAttachments.PERFECT_DODGE_TRIGGERED, false);
            LAST_COOLDOWN_MAX.remove(player.getUUID());
            LAST_REQUEST_ID.remove(player.getUUID());
        }
        syncServerConfig(player);
        syncStamina(player);
    }

    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            clearForcedSwimPose(player);
            LAST_TICK_Y.remove(player.getUUID());
            player.setData(DodgeAttachments.COYOTE_TICKS, 0);
            syncServerConfig(player);
            syncStamina(player);
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        tickTimers(player);
        tickCoyoteTime(player);
        tickSwimPose(player);
        tickStaminaRegen(player);
    }

    private static void clearPlayerTracking(UUID uuid) {
        LAST_SYNCED_REGEN_TICKS.remove(uuid);
        LAST_SYNCED_MAX_CHARGES.remove(uuid);
        LAST_COOLDOWN_MAX.remove(uuid);
        LAST_REQUEST_ID.remove(uuid);
        REQUEST_PROCESS_BUCKETS.remove(uuid);
        FAILED_EVENT_BUCKETS.remove(uuid);
        REJECT_RESPONSE_BUCKETS.remove(uuid);
        LAST_REJECT_RESYNC_TICK.remove(uuid);
        LAST_DENY_MSG_TICK.remove(uuid);
        LAST_TICK_Y.remove(uuid);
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

        int activeTicks = player.getData(DodgeAttachments.ACTIVE_DODGE_TICKS);
        if (activeTicks > 0) {
            player.setData(DodgeAttachments.ACTIVE_DODGE_TICKS, activeTicks - 1);
        }

        int cooldown = player.getData(DodgeAttachments.COOLDOWN_TICKS);
        if (cooldown > 0) {
            int nextCooldown = cooldown - 1;
            player.setData(DodgeAttachments.COOLDOWN_TICKS, nextCooldown);
            if (nextCooldown == 0) {
                LAST_COOLDOWN_MAX.remove(player.getUUID());
            }
        }
    }

    private static void tickCoyoteTime(ServerPlayer player) {
        double currentY = player.getY();
        Double previousY = LAST_TICK_Y.put(player.getUUID(), currentY);
        double dy = previousY != null ? currentY - previousY : 0.0;

        boolean invalid = !player.isAlive()
                || player.isSpectator()
                || player.isInWater()
                || player.isInLava()
                || player.isPassenger()
                || player.isSleeping()
                || player.getAbilities().flying
                || player.isFallFlying()
                || player.isAutoSpinAttack()
                || player.onClimbable()
                || player.getData(DodgeAttachments.SWIM_POSE_TICKS) > 0;
        if (invalid) {
            player.setData(DodgeAttachments.COYOTE_TICKS, 0);
            return;
        }

        if (player.onGround()) {
            player.setData(DodgeAttachments.COYOTE_TICKS, DodgeRules.COYOTE_TIME_TICKS);
            return;
        }

        if (dy > 0.08 || Math.abs(dy) > 1.0 || player.fallDistance > 1.5F) {
            player.setData(DodgeAttachments.COYOTE_TICKS, 0);
            return;
        }

        int coyote = player.getData(DodgeAttachments.COYOTE_TICKS);
        if (coyote > 0) {
            player.setData(DodgeAttachments.COYOTE_TICKS, coyote - 1);
        }
    }

    private static void tickSwimPose(ServerPlayer player) {
        int swimPoseTicks = player.getData(DodgeAttachments.SWIM_POSE_TICKS);
        if (swimPoseTicks <= 0) {
            return;
        }

        boolean invalidState = player.isRemoved()
                || !player.isAlive()
                || player.isPassenger()
                || player.isSleeping()
                || player.isInLava()
                || player.getAbilities().flying
                || player.isFallFlying()
                || player.isAutoSpinAttack()
                || player.onClimbable();
        if (invalidState) {
            clearForcedSwimPose(player);
            return;
        }

        boolean inWater = player.isInWater();
        boolean airborneLeap = Boolean.TRUE.equals(player.getData(DodgeAttachments.SWIM_LEAP_AIRBORNE));
        if (!airborneLeap) {
            handleSwimLaunchWindow(player, swimPoseTicks, inWater);
            return;
        }

        if (inWater) {
            clearForcedSwimPose(player);
            if (player.isSprinting()) {
                player.setSwimming(true);
                player.setPose(Pose.SWIMMING);
            }
            return;
        }

        if (player.onGround()) {
            clearForcedSwimPose(player);
            return;
        }

        int nextTicks = swimPoseTicks - 1;
        player.setData(DodgeAttachments.SWIM_POSE_TICKS, nextTicks);
        if (nextTicks == 0) {
            clearForcedSwimPose(player);
        }
    }

    private static void handleSwimLaunchWindow(ServerPlayer player, int swimPoseTicks, boolean inWater) {
        if (!inWater && !player.onGround()) {
            int leapTicks = ServerWorldConfig.getEffectiveSnapshot().getSwimLeapPoseTicks();
            if (leapTicks > 0) {
                player.setData(DodgeAttachments.SWIM_LEAP_AIRBORNE, true);
                player.setData(DodgeAttachments.SWIM_POSE_TICKS, leapTicks);
                PacketDistributor.sendToPlayersTrackingEntity(
                        player,
                        new SwimLeapSyncPayload(player.getId(), true)
                );
                return;
            }
        }
        int nextTicks = swimPoseTicks - 1;
        player.setData(DodgeAttachments.SWIM_POSE_TICKS, nextTicks);
        if (nextTicks == 0 && player.getForcedPose() == Pose.SWIMMING) {
            player.setForcedPose(null);
        }
    }

    private static void clearForcedSwimPose(ServerPlayer player) {
        boolean wasAirborne = Boolean.TRUE.equals(player.getData(DodgeAttachments.SWIM_LEAP_AIRBORNE));
        player.setData(DodgeAttachments.SWIM_POSE_TICKS, 0);
        player.setData(DodgeAttachments.SWIM_LEAP_AIRBORNE, false);
        if (player.getForcedPose() == Pose.SWIMMING) {
            player.setForcedPose(null);
        }
        if (wasAirborne && !player.level().isClientSide()) {
            PacketDistributor.sendToPlayersTrackingEntity(
                    player,
                    new SwimLeapSyncPayload(player.getId(), false)
            );
        }
    }

    private static void tickStaminaRegen(ServerPlayer player) {
        Config.Snapshot settings = ServerWorldConfig.getEffectiveSnapshot();
        int maxCharges = DodgeRules.computeMaxStaminaCharges(player, settings);
        Integer lastSyncedMax = LAST_SYNCED_MAX_CHARGES.get(player.getUUID());
        boolean maxChanged = lastSyncedMax == null || lastSyncedMax != maxCharges;

        int rawCharges = player.getData(DodgeAttachments.STAMINA_CHARGES);
        if (rawCharges < 0) {
            player.setData(DodgeAttachments.STAMINA_CHARGES, maxCharges);
            player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
            player.setData(DodgeAttachments.STAMINA_DELAY_TICKS, 0);
            syncStamina(player);
            return;
        }
        if (rawCharges > maxCharges) {
            player.setData(DodgeAttachments.STAMINA_CHARGES, maxCharges);
            player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
            syncStamina(player);
            return;
        }

        int delay = player.getData(DodgeAttachments.STAMINA_DELAY_TICKS);
        if (delay > 0) {
            player.setData(DodgeAttachments.STAMINA_DELAY_TICKS, delay - 1);
            syncIfNeeded(player, maxChanged);
            return;
        }

        if (rawCharges < maxCharges) {
            tickPartialRegen(player, settings, rawCharges, maxChanged);
            return;
        }

        if (player.getData(DodgeAttachments.STAMINA_REGEN_TICKS) != 0) {
            player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
        }
        syncIfNeeded(player, maxChanged);
    }

    private static void tickPartialRegen(
            ServerPlayer player,
            Config.Snapshot settings,
            int rawCharges,
            boolean maxChanged
    ) {
        int regen = player.getData(DodgeAttachments.STAMINA_REGEN_TICKS) + 1;
        int regenNeeded = DodgeRules.computeEffectiveRegenTicks(player, settings);
        if (regen >= regenNeeded) {
            player.setData(DodgeAttachments.STAMINA_CHARGES, rawCharges + 1);
            player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
            syncStamina(player);
            return;
        }
        player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, regen);
        Integer lastSynced = LAST_SYNCED_REGEN_TICKS.get(player.getUUID());
        syncIfNeeded(player, maxChanged || lastSynced == null || lastSynced != regenNeeded);
    }

    private static void syncIfNeeded(ServerPlayer player, boolean needed) {
        if (needed) {
            syncStamina(player);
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

        Config.Snapshot settings = ServerWorldConfig.getEffectiveSnapshot();
        if (!settings.enablePerfectDodge()
                || Boolean.TRUE.equals(player.getData(DodgeAttachments.PERFECT_DODGE_TRIGGERED))
                || source.is(DodgeDamageTags.PREVENTS_PERFECT_DODGE)
                || source.getEntity() == player
                || source.getDirectEntity() == player
                || (player.invulnerableTime > 10 && !source.is(DamageTypeTags.BYPASSES_COOLDOWN))) {
            return;
        }

        boolean validPerfectSource = source.getEntity() != null
                || source.getDirectEntity() != null
                || source.is(DamageTypeTags.IS_EXPLOSION);
        if (!validPerfectSource) {
            return;
        }

        triggerPerfectDodge(player, settings, source, event.getAmount());
    }

    private static void triggerPerfectDodge(
            ServerPlayer player,
            Config.Snapshot settings,
            DamageSource source,
            float evadedDamage
    ) {
        DodgeType dodgeType = DodgeAttachments.parseDodgeType(player.getData(DodgeAttachments.LAST_DODGE_TYPE));
        int refund = settings.perfectDodgeStaminaRefund();
        int speedTicks = Config.secondsToTicks(settings.perfectDodgeSpeedSeconds());

        DodgeEvent.PerfectOptions options = new DodgeEvent.PerfectOptions(
                refund,
                speedTicks,
                speedTicks > 0,
                settings.perfectDodgeParticles(),
                settings.perfectDodgeSound()
        );
        DodgeEvent.Perfect perfectEvent = new DodgeEvent.Perfect(
                player,
                dodgeType,
                source,
                evadedDamage,
                options
        );
        NeoForge.EVENT_BUS.post(perfectEvent);
        if (perfectEvent.isCanceled()) {
            return;
        }

        player.setData(DodgeAttachments.PERFECT_DODGE_TRIGGERED, true);

        int actualRefund = perfectEvent.getStaminaRefund();
        if (actualRefund > 0) {
            int maxCharges = DodgeRules.computeMaxStaminaCharges(player, settings);
            int currentCharges = DodgeAttachments.getOrInitStaminaCharges(player, maxCharges);
            int updatedCharges = Math.min(maxCharges, Math.max(0, currentCharges) + actualRefund);
            player.setData(DodgeAttachments.STAMINA_CHARGES, updatedCharges);
            player.setData(DodgeAttachments.STAMINA_DELAY_TICKS, 0);
            if (updatedCharges >= maxCharges) {
                player.setData(DodgeAttachments.STAMINA_REGEN_TICKS, 0);
            }
        }
        syncStamina(player, true);

        if (perfectEvent.shouldGrantSpeedBoost()) {
            player.addEffect(new MobEffectInstance(
                    MobEffects.MOVEMENT_SPEED,
                    perfectEvent.getSpeedBoostTicks(),
                    0,
                    false,
                    true,
                    true
            ));
        }

        if (player.level() instanceof ServerLevel level) {
            if (perfectEvent.shouldPlaySound()) {
                level.playSound(null, player.getX(), player.getY(), player.getZ(),
                        DodgeSounds.PERFECT_DODGE.get(), SoundSource.PLAYERS, 0.80F, 1.0F);
            }
            if (perfectEvent.shouldSpawnParticles()) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                        player.getX(), player.getY() + 1.0, player.getZ(),
                        16, 0.45, 0.45, 0.45, 0.08);
            }
        }
    }

    public static void spawnDodgeFeedback(
            ServerPlayer player,
            DodgeType dodgeType,
            boolean onGround,
            boolean inWater
    ) {
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }

        if (inWater) {
            float pitch = dodgeType.isForwardRoll() ? 0.95F : 1.15F;
            level.playSound(null, player.getX(), player.getY(), player.getZ(),
                    DodgeSounds.DODGE_WATER.get(), SoundSource.PLAYERS, 0.65F, pitch);
            level.sendParticles(ParticleTypes.BUBBLE,
                    player.getX(), player.getY() + 0.5, player.getZ(),
                    12, 0.30, 0.25, 0.30, 0.06);
            level.sendParticles(ParticleTypes.SPLASH,
                    player.getX(), player.getY() + 0.6, player.getZ(),
                    6, 0.25, 0.15, 0.25, 0.05);
            return;
        }

        SoundEvent sound = resolveLandSound(dodgeType, onGround);
        float pitch = dodgeType.isForwardRoll() ? 0.95F : 1.05F;
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                sound, SoundSource.PLAYERS, 0.55F, pitch);

        if (onGround) {
            BlockState groundState = level.getBlockState(player.getOnPos());
            if (!groundState.isAir() && groundState.getRenderShape() != RenderShape.INVISIBLE) {
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, groundState),
                        player.getX(), player.getY() + 0.05, player.getZ(),
                        10, 0.22, 0.05, 0.22, 0.12);
            }
            level.sendParticles(ParticleTypes.POOF,
                    player.getX(), player.getY() + 0.1, player.getZ(),
                    3, 0.18, 0.05, 0.18, 0.02);
        } else {
            level.sendParticles(ParticleTypes.POOF,
                    player.getX(), player.getY() + 0.1, player.getZ(),
                    4, 0.20, 0.08, 0.20, 0.02);
        }
    }

    private static SoundEvent resolveLandSound(DodgeType dodgeType, boolean onGround) {
        if (!onGround) {
            return DodgeSounds.DODGE_AIR.get();
        }
        return dodgeType.isForwardRoll() ? DodgeSounds.DODGE_ROLL.get() : DodgeSounds.DODGE_DASH.get();
    }

    private static boolean canEvadeDamageSource(DamageSource source) {
        return !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && !source.is(DodgeDamageTags.UNAVOIDABLE);
    }

    private record RateBucket(int tokens, int lastRefillTick) {
    }
}