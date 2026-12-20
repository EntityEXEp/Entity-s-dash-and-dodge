package com.entityexep.entitys_dodge;

import com.entityexep.entitys_dodge.client.ClientPayloadHandler;
import com.entityexep.entitys_dodge.network.DodgeAnimSyncPayload;
import com.entityexep.entitys_dodge.network.DodgeConfirmPayload;
import com.entityexep.entitys_dodge.network.DodgeRejectPayload;
import com.entityexep.entitys_dodge.network.DodgeRequestPayload;
import com.entityexep.entitys_dodge.network.ServerConfigSyncPayload;
import com.entityexep.entitys_dodge.network.StaminaSyncPayload;
import com.entityexep.entitys_dodge.network.SwimLeapSyncPayload;
import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.slf4j.Logger;

@Mod(EntitysDodge.MODID)
public class EntitysDodge {
    public static final String MODID = "entitys_dodge";
    public static final Logger LOGGER = LogUtils.getLogger();

    public EntitysDodge(IEventBus modEventBus, ModContainer modContainer) {
        DodgeAttachments.ATTACHMENT_TYPES.register(modEventBus);
        DodgeAttributes.ATTRIBUTES.register(modEventBus);
        DodgeSounds.SOUND_EVENTS.register(modEventBus);

        modEventBus.addListener(this::registerPayloads);
        modEventBus.addListener(DodgeAttributes::onEntityAttributeModification);
        modEventBus.addListener(DodgeEvents::onConfigLoading);
        modEventBus.addListener(DodgeEvents::onConfigReloading);

        NeoForge.EVENT_BUS.addListener(DodgeCommand::register);
        NeoForge.EVENT_BUS.addListener(DodgeEvents::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(DodgeEvents::onPlayerLoggedOut);
        NeoForge.EVENT_BUS.addListener(DodgeEvents::onPlayerClone);
        NeoForge.EVENT_BUS.addListener(DodgeEvents::onPlayerRespawn);
        NeoForge.EVENT_BUS.addListener(DodgeEvents::onPlayerChangedDimension);
        NeoForge.EVENT_BUS.addListener(DodgeEvents::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, DodgeEvents::onLivingIncomingDamage);
        NeoForge.EVENT_BUS.addListener(DodgeEvents::onServerStopping);

        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
        modContainer.registerConfig(ModConfig.Type.SERVER, ServerWorldConfig.SPEC);
    }

    /**
     * NeoForge 1.21.1 does not provide RegisterClientPayloadHandlersEvent; playToClient handlers
     * are routed through ClientPayloadHandler, which must never reference net.minecraft.client.*
     * types in its fields or method signatures so dedicated servers stay safe.
     */
    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        final PayloadRegistrar registrar = event.registrar("2");
        registrar.playToServer(
                DodgeRequestPayload.TYPE,
                DodgeRequestPayload.STREAM_CODEC,
                DodgeRequestPayload::handleOnServer
        );
        registrar.playToClient(
                StaminaSyncPayload.TYPE,
                StaminaSyncPayload.STREAM_CODEC,
                ClientPayloadHandler::handleStaminaSync
        );
        registrar.playToClient(
                DodgeConfirmPayload.TYPE,
                DodgeConfirmPayload.STREAM_CODEC,
                ClientPayloadHandler::handleDodgeConfirm
        );
        registrar.playToClient(
                DodgeRejectPayload.TYPE,
                DodgeRejectPayload.STREAM_CODEC,
                ClientPayloadHandler::handleDodgeReject
        );
        registrar.playToClient(
                ServerConfigSyncPayload.TYPE,
                ServerConfigSyncPayload.STREAM_CODEC,
                ClientPayloadHandler::handleServerConfigSync
        );
        registrar.playToClient(
                DodgeAnimSyncPayload.TYPE,
                DodgeAnimSyncPayload.STREAM_CODEC,
                ClientPayloadHandler::handleDodgeAnimSync
        );
        registrar.playToClient(
                SwimLeapSyncPayload.TYPE,
                SwimLeapSyncPayload.STREAM_CODEC,
                ClientPayloadHandler::handleSwimLeapSync
        );
    }
}