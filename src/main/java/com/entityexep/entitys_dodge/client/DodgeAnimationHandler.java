package com.entityexep.entitys_dodge.client;

import com.entityexep.entitys_dodge.EntitysDodge;
import com.entityexep.entitys_dodge.api.DodgeType;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.animation.layered.IAnimation;
import com.zigythebird.playeranimcore.animation.layered.modifier.AbstractFadeModifier;
import com.zigythebird.playeranimcore.api.firstPerson.FirstPersonMode;
import com.zigythebird.playeranimcore.easing.EasingType;
import com.zigythebird.playeranimcore.enums.PlayState;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

public final class DodgeAnimationHandler {
    public static final ResourceLocation ANIMATION_LAYER_ID =
            ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "dodge_animation");

    private static final int ANIMATION_LAYER_PRIORITY = 1500;
    private static final String FIRST_PERSON_MOD_ID = "firstperson";

    private static final ResourceLocation ANIM_ROLL_FORWARD =
            ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "roll_forward");
    private static final ResourceLocation ANIM_DASH_FORWARD =
            ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "dash_forward");
    private static final ResourceLocation ANIM_DASH_BACK =
            ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "dash_back");
    private static final ResourceLocation ANIM_DASH_LEFT =
            ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "dash_left");
    private static final ResourceLocation ANIM_DASH_RIGHT =
            ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "dash_right");

    private static final ResourceLocation ANIM_SWIM_FORWARD =
            ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "swim_forward");
    private static final ResourceLocation ANIM_SWIM_DASH_FORWARD =
            ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "swim_dash_forward");
    private static final ResourceLocation ANIM_SWIM_BACK =
            ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "swim_back");
    private static final ResourceLocation ANIM_SWIM_LEFT =
            ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "swim_left");
    private static final ResourceLocation ANIM_SWIM_RIGHT =
            ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "swim_right");

    private static boolean initialized = false;
    private static boolean firstPersonApiResolved = false;
    private static MethodHandle firstPersonEnabledHandle = null;

    private DodgeAnimationHandler() {
    }

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(
                ANIMATION_LAYER_ID,
                ANIMATION_LAYER_PRIORITY,
                player -> {
                    PlayerAnimationController controller = new PlayerAnimationController(
                            player,
                            (ctrl, state, animSetter) -> PlayState.STOP
                    );
                    controller.setFirstPersonMode(FirstPersonMode.NONE);
                    return controller;
                }
        );
    }

    public static void playDodge(AbstractClientPlayer player, DodgeType dodgeType, boolean swimming) {
        if (player == null) {
            return;
        }

        IAnimation layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, ANIMATION_LAYER_ID);
        if (!(layer instanceof PlayerAnimationController controller)) {
            return;
        }

        ResourceLocation animId = getAnimationId(player, dodgeType, swimming);
        if (!PlayerAnimResources.hasAnimation(animId)) {
            return;
        }

        controller.replaceAnimationWithFade(
                AbstractFadeModifier.standardFadeIn(2, EasingType.EASE_OUT_SINE),
                animId,
                true
        );
    }

    public static void stopDodge(AbstractClientPlayer player) {
        if (player == null) {
            return;
        }
        IAnimation layer = PlayerAnimationAccess.getPlayerAnimationLayer(player, ANIMATION_LAYER_ID);
        if (layer instanceof PlayerAnimationController controller) {
            controller.stop();
        }
    }

    public static void playRemoteDodge(int entityId, DodgeType dodgeType, boolean swimming) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            return;
        }
        if (mc.player != null && entityId == mc.player.getId()) {
            return;
        }
        if (mc.level.getEntity(entityId) instanceof AbstractClientPlayer remotePlayer) {
            playDodge(remotePlayer, dodgeType, swimming);
        }
    }

    private static ResourceLocation getAnimationId(AbstractClientPlayer player, DodgeType dodgeType, boolean swimming) {
        boolean suppressFirstPersonFlip = shouldUseDashInFirstPerson(player);

        if (swimming) {
            return switch (dodgeType) {
                case ROLL_FORWARD -> suppressFirstPersonFlip ? ANIM_SWIM_DASH_FORWARD : ANIM_SWIM_FORWARD;
                case DASH_BACK -> ANIM_SWIM_BACK;
                case DASH_LEFT -> ANIM_SWIM_LEFT;
                case DASH_RIGHT -> ANIM_SWIM_RIGHT;
            };
        }
        return switch (dodgeType) {
            case ROLL_FORWARD -> suppressFirstPersonFlip ? ANIM_DASH_FORWARD : ANIM_ROLL_FORWARD;
            case DASH_BACK -> ANIM_DASH_BACK;
            case DASH_LEFT -> ANIM_DASH_LEFT;
            case DASH_RIGHT -> ANIM_DASH_RIGHT;
        };
    }

    private static boolean shouldUseDashInFirstPerson(AbstractClientPlayer player) {
        Minecraft mc = Minecraft.getInstance();
        if (player != mc.player || !mc.options.getCameraType().isFirstPerson()) {
            return false;
        }
        return switch (ClientConfig.FIRST_PERSON_ANIM.get()) {
            case DASH -> true;
            case ROLL -> false;
            case AUTO -> ClientConfig.CAMERA_MODE.get() != ClientConfig.CameraMode.FULL_ROLL
                    && isFirstPersonModActive();
        };
    }

    private static boolean isFirstPersonModActive() {
        if (!ModList.get().isLoaded(FIRST_PERSON_MOD_ID)) {
            return false;
        }
        if (!firstPersonApiResolved) {
            firstPersonApiResolved = true;
            try {
                Class<?> apiClass = Class.forName("dev.tr7zw.firstperson.api.FirstPersonAPI");
                firstPersonEnabledHandle = MethodHandles.publicLookup().findStatic(
                        apiClass,
                        "isEnabled",
                        MethodType.methodType(boolean.class)
                );
            } catch (ReflectiveOperationException | LinkageError ex) {
                EntitysDodge.LOGGER.debug(
                        "FirstPersonAPI.isEnabled() unavailable; falling back to mod presence check",
                        ex
                );
                firstPersonEnabledHandle = null;
            }
        }
        if (firstPersonEnabledHandle == null) {
            return true;
        }
        try {
            return (boolean) firstPersonEnabledHandle.invokeExact();
        } catch (Throwable ex) { // MethodHandle#invokeExact declares throws Throwable
            EntitysDodge.LOGGER.debug(
                    "Failed to invoke FirstPersonAPI.isEnabled(); falling back to mod presence check",
                    ex
            );
            firstPersonEnabledHandle = null;
            return true;
        }
    }
}