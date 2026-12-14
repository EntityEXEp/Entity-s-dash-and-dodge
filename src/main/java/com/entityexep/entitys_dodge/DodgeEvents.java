package com.entityexep.entitys_dodge;

import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

public class DodgeEvents {

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide()) {
            return;
        }

        int iFrames = player.getData(DodgeAttachments.IFRAME_TICKS);
        if (iFrames > 0) {
            player.setData(DodgeAttachments.IFRAME_TICKS, iFrames - 1);
        }

        int cooldown = player.getData(DodgeAttachments.COOLDOWN_TICKS);
        if (cooldown > 0) {
            player.setData(DodgeAttachments.COOLDOWN_TICKS, cooldown - 1);
        }
    }

    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide()) {
            if (player.getData(DodgeAttachments.IFRAME_TICKS) > 0) {
                // Allow damage that bypasses invulnerability (e.g. void damage or /kill)
                if (!event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                    event.setCanceled(true);
                }
            }
        }
    }
}