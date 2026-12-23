package com.entityexep.entitys_dodge;

import com.entityexep.entitys_dodge.client.ClientConfig;
import com.entityexep.entitys_dodge.client.ClientDodgeHandler;
import com.entityexep.entitys_dodge.client.ClientStaminaData;
import com.entityexep.entitys_dodge.client.DodgeAnimationHandler;
import com.entityexep.entitys_dodge.client.DodgeCameraHandler;
import com.entityexep.entitys_dodge.client.DodgeConfigScreen;
import com.entityexep.entitys_dodge.client.HudTextureRegistry;
import com.entityexep.entitys_dodge.client.StaminaHudOverlay;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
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
import org.lwjgl.glfw.GLFW;

@Mod(value = EntitysDodge.MODID, dist = Dist.CLIENT)
public class EntitysDodgeClient {

    public static final Lazy<KeyMapping> DODGE_KEY = Lazy.of(() -> new KeyMapping(
            "key.entitys_dodge.dodge",
            KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_R,
            "key.categories.entitys_dodge"
    ));

    private static final int[] TAP_FORWARD = {1, -1, 0, 0};
    private static final int[] TAP_STRAFE = {0, 0, 1, -1};
    private static final boolean[] WAS_MOVEMENT_DOWN = new boolean[4];
    private static final int[] LAST_TAP_TICK = {-100, -100, -100, -100};
    private static int inputTickCounter = 0;

    @SuppressWarnings("java:S1118") // Required public constructor for NeoForge @Mod instantiation
    public EntitysDodgeClient(IEventBus modEventBus, ModContainer container) {
        ServerWorldConfig.setClientConfigSupplier(ClientStaminaData::getServerConfig);

        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        container.registerExtensionPoint(IConfigScreenFactory.class, (modContainer, parent) -> new DodgeConfigScreen(parent));

        modEventBus.addListener(EntitysDodgeClient::onClientSetup);
        modEventBus.addListener(EntitysDodgeClient::registerKeyMappings);
        modEventBus.addListener(EntitysDodgeClient::registerGuiLayers);
        modEventBus.addListener(EntitysDodgeClient::registerClientReloadListeners);

        NeoForge.EVENT_BUS.addListener(EntitysDodgeClient::onClientTickPost);
        NeoForge.EVENT_BUS.addListener(EntitysDodgeClient::onClientClone);
        NeoForge.EVENT_BUS.addListener(EntitysDodgeClient::onClientLoggingOut);
        NeoForge.EVENT_BUS.addListener(DodgeCameraHandler::onComputeCameraAngles);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ClientDodgeHandler::onRenderPlayerPre);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ClientDodgeHandler::onRenderPlayerPost);
    }

    private static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(DodgeAnimationHandler::init);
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

    private static void onClientClone(ClientPlayerNetworkEvent.Clone event) {
        ClientDodgeHandler.clear();
        clearDoubleTapState();
    }

    private static void onClientLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientStaminaData.clear();
        ClientDodgeHandler.clear();
        clearDoubleTapState();
    }

    private static void onClientTickPost(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null) {
            return;
        }

        boolean inGameplay = mc.screen == null && !mc.isPaused();
        if (!mc.isPaused()) {
            ClientStaminaData.tick();
            ClientDodgeHandler.onClientTickPost(player, inGameplay);
        }

        if (!inGameplay) {
            while (DODGE_KEY.get().consumeClick()) {
                // Drain queued key presses while paused or inside a GUI screen
            }
            clearAllLastTapTicks();
            syncMovementKeyDownStates(mc);
            if (!mc.isPaused()) {
                ClientDodgeHandler.tickClientCoyoteTime(player);
            }
            return;
        }

        inputTickCounter++;

        boolean triggered = false;
        boolean attempted = false;
        while (DODGE_KEY.get().consumeClick()) {
            if (!attempted) {
                int forward = Math.round(Math.signum(player.input.forwardImpulse));
                int strafe = Math.round(Math.signum(player.input.leftImpulse));
                triggered = ClientDodgeHandler.requestOrBufferDodge(player, forward, strafe);
                attempted = true;
            }
        }

        if (!triggered) {
            handleDoubleTapInput(mc, player);
        } else {
            syncMovementKeyDownStates(mc);
        }

        // Update coyote time after consuming dodge inputs so client and server both allow 2 full grace ticks
        ClientDodgeHandler.tickClientCoyoteTime(player);
    }

    private static void handleDoubleTapInput(Minecraft mc, LocalPlayer player) {
        if (!ClientConfig.ENABLE_DOUBLE_TAP_DODGE.getAsBoolean()) {
            clearDoubleTapState();
            return;
        }

        KeyMapping[] keys = getMovementKeys(mc);
        int windowTicks = ClientConfig.DOUBLE_TAP_WINDOW_TICKS.get();

        for (int i = 0; i < keys.length; i++) {
            boolean down = keys[i].isDown();
            if (down && !WAS_MOVEMENT_DOWN[i]) {
                if (inputTickCounter - LAST_TAP_TICK[i] <= windowTicks) {
                    ClientDodgeHandler.requestOrBufferDodge(player, TAP_FORWARD[i], TAP_STRAFE[i]);
                    clearAllLastTapTicks();
                    syncMovementKeyDownStates(mc);
                    return;
                }
                clearAllLastTapTicks();
                LAST_TAP_TICK[i] = inputTickCounter;
            }
            WAS_MOVEMENT_DOWN[i] = down;
        }
    }

    private static void syncMovementKeyDownStates(Minecraft mc) {
        KeyMapping[] keys = getMovementKeys(mc);
        for (int i = 0; i < keys.length; i++) {
            WAS_MOVEMENT_DOWN[i] = keys[i].isDown();
        }
    }

    private static KeyMapping[] getMovementKeys(Minecraft mc) {
        return new KeyMapping[]{
                mc.options.keyUp,
                mc.options.keyDown,
                mc.options.keyLeft,
                mc.options.keyRight
        };
    }

    private static void clearAllLastTapTicks() {
        for (int i = 0; i < 4; i++) {
            LAST_TAP_TICK[i] = -100;
        }
    }

    private static void clearDoubleTapState() {
        for (int i = 0; i < 4; i++) {
            WAS_MOVEMENT_DOWN[i] = false;
            LAST_TAP_TICK[i] = -100;
        }
    }
}