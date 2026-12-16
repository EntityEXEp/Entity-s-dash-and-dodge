package com.entityexep.entitys_dodge;

import org.lwjgl.glfw.GLFW;
import com.entityexep.entitys_dodge.client.ClientConfig;
import com.entityexep.entitys_dodge.client.ClientDodgeHandler;
import com.entityexep.entitys_dodge.client.ClientStaminaData;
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
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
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
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);

        modEventBus.addListener(EntitysDodgeClient::registerKeyMappings);
        modEventBus.addListener(EntitysDodgeClient::registerGuiLayers);
        modEventBus.addListener(EntitysDodgeClient::registerClientReloadListeners);

        NeoForge.EVENT_BUS.addListener(ClientDodgeHandler::onClientTickPre);
        NeoForge.EVENT_BUS.addListener(EntitysDodgeClient::onClientTickPost);
        NeoForge.EVENT_BUS.addListener(EntitysDodgeClient::onClientLoggingOut);
    }

    private static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(DODGE_KEY.get());
    }

    private static void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.FOOD_LEVEL, StaminaHudOverlay.LAYER_ID, StaminaHudOverlay::render);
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
            ClientDodgeHandler.onClientTickPost(player);
        }

        if (mc.screen != null) {
            while (DODGE_KEY.get().consumeClick()) {
                // Drain queued key presses while a GUI screen is open
            }
            return;
        }

        while (DODGE_KEY.get().consumeClick()) {
            if (ClientDodgeHandler.isOnCooldown()) {
                continue;
            }
            boolean infinite = player.isCreative() && Config.INFINITE_STAMINA_IN_CREATIVE.getAsBoolean();
            if (!infinite && !ClientStaminaData.hasCharge()) {
                continue;
            }
            int forward = Math.round(Math.signum(player.input.forwardImpulse));
            int strafe = Math.round(Math.signum(player.input.leftImpulse));
            PacketDistributor.sendToServer(new DodgeRequestPayload(forward, strafe));
        }
    }
}