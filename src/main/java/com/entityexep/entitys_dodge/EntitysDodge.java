package com.entityexep.entitys_dodge;

import org.slf4j.Logger;
import com.entityexep.entitys_dodge.client.ClientPayloadHandler;
import com.entityexep.entitys_dodge.network.DodgeAnimSyncPayload;
import com.entityexep.entitys_dodge.network.DodgeConfirmPayload;
import com.entityexep.entitys_dodge.network.DodgeRequestPayload;
import com.entityexep.entitys_dodge.network.ServerConfigSyncPayload;
import com.entityexep.entitys_dodge.network.StaminaSyncPayload;
import com.mojang.logging.LogUtils;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@Mod(EntitysDodge.MODID)
public class EntitysDodge {
    public static final String MODID = "entitys_dodge";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EntitysDodge(IEventBus modEventBus, ModContainer modContainer) {
        DodgeAttachments.ATTACHMENT_TYPES.register(modEventBus);
        ModSounds.SOUND_EVENTS.register(modEventBus);
        ModStats.CUSTOM_STATS.register(modEventBus);

        modEventBus.addListener(ModStats::onCommonSetup);
        modEventBus.addListener(this::registerPayloads);
        modEventBus.addListener(DodgeEvents::onConfigReloading);

        NeoForge.EVENT_BUS.addListener(DodgeEvents::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(DodgeEvents::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(DodgeEvents::onPlayerRespawn);
        NeoForge.EVENT_BUS.addListener(DodgeEvents::onPlayerChangedDimension);
        NeoForge.EVENT_BUS.addListener(DodgeEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(DodgeEvents::onLivingIncomingDamage);
        NeoForge.EVENT_BUS.addListener(DodgeEvents::onServerStopping);

        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(
                DodgeRequestPayload.TYPE,
                DodgeRequestPayload.STREAM_CODEC,
                DodgeRequestPayload::handleOnServer
        );
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientPayloadHandler.registerClientHandlers(registrar);
        } else {
            registrar.playToClient(StaminaSyncPayload.TYPE, StaminaSyncPayload.STREAM_CODEC, (payload, context) -> {});
            registrar.playToClient(DodgeConfirmPayload.TYPE, DodgeConfirmPayload.STREAM_CODEC, (payload, context) -> {});
            registrar.playToClient(ServerConfigSyncPayload.TYPE, ServerConfigSyncPayload.STREAM_CODEC, (payload, context) -> {});
            registrar.playToClient(DodgeAnimSyncPayload.TYPE, DodgeAnimSyncPayload.STREAM_CODEC, (payload, context) -> {});
        }
    }
}