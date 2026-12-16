package com.entityexep.entitys_dodge;

import org.lwjgl.glfw.GLFW;
import com.entityexep.entitys_dodge.client.ClientConfig;
import com.entityexep.entitys_dodge.client.ClientDodgeHandler;
import com.entityexep.entitys_dodge.client.ClientStaminaData;
import com.entityexep.entitys_dodge.client.DodgeAnimationHandler;
import com.entityexep.entitys_dodge.client.DodgeCameraHandler;
import com.entityexep.entitys_dodge.client.DodgeConfigScreen;
import com.entityexep.entitys_dodge.client.HudTextureRegistry;
import com.entityexep.entitys_dodge.client.StaminaHudOverlay;
import com.entityexep.entitys_dodge.network.DodgeRequestPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.Lazy;
import net.neoforged.neoforge.network.PacketDistributor;

@Mod(value = EntitysDodge.MODID, dist = Dist.CLIENT)
public class EntitysDodgeClient {

    public static final Lazy<KeyMapping> DODGE_KEY = Lazy.of(() -> new KeyMapping(
            "key.entitys_dodge.dodge",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            "key.categories.entitys_dodge"
    ));

    public EntitysDodgeClient(IEventBus modEventBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, (modContainer, parent) -> new DodgeConfigScreen(parent));

        DodgeAnimationHandler.init();

        modEventBus.addListener(EntitysDodgeClient::registerKeyMappings);
        modEventBus.addListener(EntitysDodgeClient::registerGuiLayers);
        modEventBus.addListener(EntitysDodgeClient::registerClientReloadListeners);

        NeoForge.EVENT_BUS.addListener(EntitysDodgeClient::onClientTickPost);
        NeoForge.EVENT_BUS.addListener(EntitysDodgeClient::onClientLoggingOut);
        NeoForge.EVENT_BUS.addListener(DodgeCameraHandler::onComputeCameraAngles);
    }

    private static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(DODGE_KEY.get());
    }

    private static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.AIR_LEVEL, StaminaHudOverlay.LAYER_ID, StaminaHudOverlay::render);
    }

    private static void registerClientReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) HudTextureRegistry::reload);
    }

    private static void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientStaminaData.clear();
        ClientDodgeHandler.clear();
    }

    private static void onClientTickPost(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }

        if (!mc.isPaused()) {
            ClientStaminaData.tick();
            ClientDodgeHandler.onClientTickPost();
        }

        if (mc.screen != null || mc.isPaused()) {
            while (DODGE_KEY.get().consumeClick()) {
                // Drain queued key presses while paused or inside a GUI screen
            }
            return;
        }

        boolean triggered = false;
        while (DODGE_KEY.get().consumeClick()) {
            if (!triggered && canAttemptDodge(player)) {
                int forward = Math.round(Math.signum(player.input.forwardImpulse));
                int strafe = Math.round(Math.signum(player.input.leftImpulse));
                if (forward != 0 || strafe != 0 || ClientStaminaData.isBackstepWhenStill()) {
                    ClientDodgeHandler.markDodgeRequested();
                    PacketDistributor.sendToServer(new DodgeRequestPayload(forward, strafe));
                    triggered = true;
                }
            }
        }
    }

    private static boolean canAttemptDodge(LocalPlayer player) {
        if (ClientDodgeHandler.isDodgeBlocked()) {
            return false;
        }
        boolean infinite = player.isCreative() && ClientStaminaData.isInfiniteStaminaInCreative();
        if (!infinite && !ClientStaminaData.hasCharge()) {
            return false;
        }
        boolean inWater = player.isInWater();
        if (!player.isAlive()
                || player.isSpectator()
                || player.isPassenger()
                || player.isSleeping()
                || player.getAbilities().flying
                || player.isFallFlying()
                || player.onClimbable()
                || player.isInLava()) {
            return false;
        }
        if (inWater) {
            return ClientStaminaData.isWaterDodgeAllowed();
        }
        return player.onGround() || ClientStaminaData.isAirDodgeAllowed();
    }
}