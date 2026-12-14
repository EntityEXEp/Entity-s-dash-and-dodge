package com.entityexep.entitys_dodge;

import org.lwjgl.glfw.GLFW;
import com.entityexep.entitys_dodge.network.DodgeRequestPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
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
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
        modEventBus.addListener(EntitysDodgeClient::registerKeyMappings);
        NeoForge.EVENT_BUS.addListener(EntitysDodgeClient::onClientTick);
    }

    private static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(DODGE_KEY.get());
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) {
            while (DODGE_KEY.get().consumeClick()) {
                // Drain queued key presses while a GUI screen is open
            }
            return;
        }

        while (DODGE_KEY.get().consumeClick()) {
            int forward = Math.round(Math.signum(mc.player.input.forwardImpulse));
            int strafe = Math.round(Math.signum(mc.player.input.leftImpulse));
            PacketDistributor.sendToServer(new DodgeRequestPayload(forward, strafe));
        }
    }
}