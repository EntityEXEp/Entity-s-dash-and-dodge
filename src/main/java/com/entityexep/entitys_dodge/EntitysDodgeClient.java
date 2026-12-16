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
    private static final int INPUT_BUFFER_TICKS = 5;
    private static int bufferedDodgeTicks = 0;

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
        bufferedDodgeTicks = 0;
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
            bufferedDodgeTicks = 0;
            while (DODGE_KEY.get().consumeClick()) {
                // Drain queued key presses while paused or inside a GUI screen
            }
            return;
        }

        boolean pressedThisTick = false;
        while (DODGE_KEY.get().consumeClick()) {
            pressedThisTick = true;
        }

        if (pressedThisTick) {
            if (!hasAvailableCharge(player) || isHungerBlocked(player)) {
                bufferedDodgeTicks = 0;
                triggerDeniedFeedback(player);
                return;
            }
            bufferedDodgeTicks = INPUT_BUFFER_TICKS;
        }

        if (bufferedDodgeTicks > 0) {
            tryDispatchBufferedDodge(player);
            if (bufferedDodgeTicks > 0) {
                bufferedDodgeTicks--;
            }
        }
    }

    private static void tryDispatchBufferedDodge(LocalPlayer player) {
        if (ClientDodgeHandler.isDodgeBlocked()) {
            return;
        }
        if (!hasAvailableCharge(player) || isHungerBlocked(player)) {
            bufferedDodgeTicks = 0;
            triggerDeniedFeedback(player);
            return;
        }
        if (!isPlayerStateAllowed(player)) {
            return;
        }

        int forward = Math.round(Math.signum(player.input.forwardImpulse));
        int strafe = Math.round(Math.signum(player.input.leftImpulse));
        if (forward != 0 || strafe != 0 || ClientStaminaData.isBackstepWhenStill()) {
            bufferedDodgeTicks = 0;
            ClientDodgeHandler.markDodgeRequested();
            PacketDistributor.sendToServer(new DodgeRequestPayload(forward, strafe));
        }
    }

    private static boolean hasAvailableCharge(LocalPlayer player) {
        return (player.isCreative() && ClientStaminaData.isInfiniteStaminaInCreative())
                || ClientStaminaData.hasCharge();
    }

    private static boolean isHungerBlocked(LocalPlayer player) {
        if (player.isCreative()) {
            return false;
        }
        int threshold = ClientStaminaData.getBlockDodgeHungerThreshold();
        return threshold >= 0 && player.getFoodData().getFoodLevel() <= threshold;
    }

    private static boolean isPlayerStateAllowed(LocalPlayer player) {
        if (!player.isAlive()
                || player.isSpectator()
                || player.isPassenger()
                || player.isSleeping()
                || player.getAbilities().flying
                || player.isFallFlying()
                || player.onClimbable()
                || player.isInLava()
                || player.isAutoSpinAttack()
                || player.isInPowderSnow) {
            return false;
        }
        if (!ClientStaminaData.isAllowWhileUsingItem() && player.isUsingItem()) {
            return false;
        }
        if (player.isInWater()) {
            return ClientStaminaData.isWaterDodgeAllowed();
        }
        return player.onGround() || ClientStaminaData.isAirDodgeAllowed();
    }

    private static void triggerDeniedFeedback(LocalPlayer player) {
        if (ClientStaminaData.triggerDeniedFlash() && ClientConfig.DENIED_FEEDBACK_SOUND.getAsBoolean()) {
            player.playSound(ModSounds.DODGE_DENIED.get(), 1.0F, 1.0F);
        }
    }
}