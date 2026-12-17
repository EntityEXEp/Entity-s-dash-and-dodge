package com.entityexep.entitys_dodge.client;

import com.entityexep.entitys_dodge.EntitysDodge;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

public final class StaminaHudOverlay {
    public static final ResourceLocation LAYER_ID =
            ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "stamina_arrows");

    private static final int MAX_ROWS_PER_COLUMN = 3;
    private static final int FALLBACK_VERT_W = 6;
    private static final int FALLBACK_VERT_H = 8;
    private static final int FALLBACK_HORIZ_W = 13;
    private static final int FALLBACK_HORIZ_H = 5;
    private static final int PERFECT_FLASH_RGB = 0xFFF7D6;

    private StaminaHudOverlay() {
    }

    public static void render(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null
                || mc.options.hideGui
                || player.isSpectator()
                || !ClientConfig.SHOW_STAMINA_HUD.getAsBoolean()
                || !ClientStaminaData.isInitialized()) {
            return;
        }

        if (ClientConfig.HIDE_HUD_WHEN_FULL.getAsBoolean() && ClientStaminaData.isFull()) {
            return;
        }

        int maxCharges = ClientStaminaData.getMaxCharges();
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        ClientConfig.HudPosition position = ClientConfig.HUD_POSITION.get();
        boolean vertical = position == ClientConfig.HudPosition.RIGHT_OF_HOTBAR;

        HudTextureRegistry.ResolvedIcon icon = HudTextureRegistry.resolve(ClientConfig.TEXTURE_NAME.get(), vertical);
        int iconH = resolveHeight(icon, vertical);
        int iconW = resolveWidth(icon, iconH, vertical);
        int spacing = ClientConfig.ARROW_SPACING.get();

        float cooldownProgress = ClientConfig.SHOW_COOLDOWN_INDICATOR.getAsBoolean()
                ? ClientStaminaData.getCooldownProgress(partialTick)
                : 0.0F;
        float flashProgress = ClientConfig.SHOW_PERFECT_DODGE_FLASH.getAsBoolean()
                ? ClientStaminaData.getPerfectFlashProgress(partialTick)
                : 0.0F;

        float baseOpacity = ClientConfig.HUD_OPACITY.get().floatValue();
        float cooldownFactor = cooldownProgress > 0.0F ? (0.68F + 0.32F * (1.0F - cooldownProgress)) : 1.0F;
        float effectiveOpacity = Mth.clamp(baseOpacity * cooldownFactor + flashProgress * 0.20F, 0.2F, 1.0F);

        int baseRgb = ClientConfig.getActiveColorRgb();
        int activeRgb = flashProgress > 0.0F
                ? blendRgb(baseRgb, PERFECT_FLASH_RGB, flashProgress * 0.85F)
                : baseRgb;

        RenderStyle style = new RenderStyle(
                icon,
                iconW,
                iconH,
                spacing,
                activeRgb,
                effectiveOpacity,
                ClientConfig.TINT_TEXTURE.getAsBoolean(),
                cooldownProgress,
                flashProgress
        );

        if (vertical) {
            renderVerticalBesideHotbar(player, guiGraphics, maxCharges, partialTick, style);
        } else {
            renderHorizontal(mc, player, guiGraphics, position, maxCharges, partialTick, style);
        }
    }

    private static void renderVerticalBesideHotbar(
            LocalPlayer player,
            GuiGraphics guiGraphics,
            int maxCharges,
            float partialTick,
            RenderStyle style
    ) {
        int screenWidth = guiGraphics.guiWidth();
        int screenHeight = guiGraphics.guiHeight();
        int baseX = screenWidth / 2 + 94 + ClientConfig.HUD_OFFSET_X.get();
        if (player.getMainArm() == HumanoidArm.LEFT && !player.getOffhandItem().isEmpty()) {
            baseX += 29;
        }
        int bottomY = screenHeight - 2 + ClientConfig.HUD_OFFSET_Y.get();
        int stepX = Math.max(2, style.iconW() + style.spacing());
        int stepY = Math.max(2, style.iconH() + style.spacing());

        for (int i = 0; i < maxCharges; i++) {
            int col = i / MAX_ROWS_PER_COLUMN;
            int row = i % MAX_ROWS_PER_COLUMN;
            int drawX = baseX + col * stepX;
            int drawY = bottomY - style.iconH() - row * stepY;
            float fill = ClientStaminaData.getChargeFill(i, partialTick);
            drawCharge(guiGraphics, drawX, drawY, fill, true, style);
        }

        if (style.cooldownProgress() > 0.0F) {
            int visibleRows = Math.min(maxCharges, MAX_ROWS_PER_COLUMN);
            int totalH = style.iconH() + Math.max(0, visibleRows - 1) * stepY;
            int topY = bottomY - totalH;
            drawCooldownBarVertical(guiGraphics, baseX - 2, topY, totalH, style);
        }
    }

    private static void renderHorizontal(
            Minecraft mc,
            LocalPlayer player,
            GuiGraphics guiGraphics,
            ClientConfig.HudPosition position,
            int maxCharges,
            float partialTick,
            RenderStyle style
    ) {
        int screenWidth = guiGraphics.guiWidth();
        int screenHeight = guiGraphics.guiHeight();
        int stepX = Math.max(2, style.iconW() + style.spacing());
        int totalWidth = style.iconW() + Math.max(0, maxCharges - 1) * stepX;
        int offsetX = ClientConfig.HUD_OFFSET_X.get();
        int offsetY = ClientConfig.HUD_OFFSET_Y.get();
        boolean hasSurvivalBars = mc.gameMode != null && mc.gameMode.canHurtPlayer();
        boolean reserveStackSpace = Math.abs(offsetX) <= 20 && Math.abs(offsetY) <= 12;

        int startX;
        int baseY;
        switch (position) {
            case ABOVE_HEALTH -> {
                startX = screenWidth / 2 - 91 + offsetX;
                if (hasSurvivalBars) {
                    baseY = screenHeight - mc.gui.leftHeight + 9 - style.iconH() + offsetY;
                    if (reserveStackSpace) {
                        mc.gui.leftHeight += style.iconH() + 1;
                    }
                } else {
                    baseY = computeCreativeBottomY(player, screenHeight, style.iconH()) + offsetY;
                }
            }
            case BELOW_CROSSHAIR -> {
                startX = (screenWidth - totalWidth) / 2 + offsetX;
                baseY = screenHeight / 2 + 15 + offsetY;
            }
            default -> {
                startX = screenWidth / 2 + 91 - totalWidth + offsetX;
                if (hasSurvivalBars) {
                    baseY = screenHeight - mc.gui.rightHeight + 9 - style.iconH() + offsetY;
                    if (reserveStackSpace) {
                        mc.gui.rightHeight += style.iconH() + 1;
                    }
                } else {
                    baseY = computeCreativeBottomY(player, screenHeight, style.iconH()) + offsetY;
                }
            }
        }

        for (int i = 0; i < maxCharges; i++) {
            int drawX = startX + i * stepX;
            float fill = ClientStaminaData.getChargeFill(i, partialTick);
            drawCharge(guiGraphics, drawX, baseY, fill, false, style);
        }

        if (style.cooldownProgress() > 0.0F) {
            drawCooldownBarHorizontal(guiGraphics, startX, baseY - 2, totalWidth, style);
        }
    }

    private static int computeCreativeBottomY(LocalPlayer player, int screenHeight, int iconH) {
        int baseOffset = player.jumpableVehicle() != null ? 33 : 25;
        return screenHeight - baseOffset - iconH;
    }

    private static int resolveHeight(HudTextureRegistry.ResolvedIcon icon, boolean vertical) {
        if (icon == null) {
            return vertical ? FALLBACK_VERT_H : FALLBACK_HORIZ_H;
        }
        int configured = ClientConfig.ARROW_SIZE.get();
        if (configured > 0) {
            return configured;
        }
        int nativeH = icon.foreground().height();
        return nativeH <= 18 ? nativeH : 11;
    }

    private static int resolveWidth(HudTextureRegistry.ResolvedIcon icon, int drawH, boolean vertical) {
        if (icon == null) {
            return vertical ? FALLBACK_VERT_W : FALLBACK_HORIZ_W;
        }
        HudTextureRegistry.TextureEntry entry = icon.foreground();
        return Math.max(1, Math.round(drawH * (entry.width() / (float) entry.height())));
    }

    private static void drawCharge(
            GuiGraphics graphics,
            int x,
            int y,
            float fill,
            boolean verticalFill,
            RenderStyle style
    ) {
        HudTextureRegistry.ResolvedIcon icon = style.icon();
        if (icon == null) {
            drawFallbackBar(graphics, x, y, fill, verticalFill, style);
            return;
        }

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        if (icon.isLayered()) {
            drawLayeredTexture(graphics, icon.background(), icon.foreground(), x, y, fill, verticalFill, style);
        } else {
            drawSingleTexture(graphics, icon.foreground(), x, y, fill, verticalFill, style);
        }

        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    private static void drawLayeredTexture(
            GuiGraphics graphics,
            HudTextureRegistry.TextureEntry bg,
            HudTextureRegistry.TextureEntry fg,
            int x,
            int y,
            float fill,
            boolean verticalFill,
            RenderStyle style
    ) {
        int w = style.iconW();
        int h = style.iconH();
        float opacity = style.opacity();

        graphics.setColor(1.0F, 1.0F, 1.0F, opacity);
        graphics.blit(bg.id(), x, y, w, h, 0.0F, 0.0F, bg.width(), bg.height(), bg.width(), bg.height());

        if (fill >= 0.999F) {
            applyRgbColor(graphics, style.rgb(), opacity);
            graphics.blit(fg.id(), x, y, w, h, 0.0F, 0.0F, fg.width(), fg.height(), fg.width(), fg.height());
        } else if (fill > 0.0F) {
            enableClip(graphics, x, y, w, h, fill, verticalFill);
            applyRgbColor(graphics, style.rgb(), 0.80F * opacity);
            graphics.blit(fg.id(), x, y, w, h, 0.0F, 0.0F, fg.width(), fg.height(), fg.width(), fg.height());
            graphics.disableScissor();
        }
    }

    private static void drawSingleTexture(
            GuiGraphics graphics,
            HudTextureRegistry.TextureEntry tex,
            int x,
            int y,
            float fill,
            boolean verticalFill,
            RenderStyle style
    ) {
        int w = style.iconW();
        int h = style.iconH();
        float opacity = style.opacity();

        graphics.setColor(0.18F, 0.20F, 0.25F, 0.45F * opacity);
        graphics.blit(tex.id(), x, y, w, h, 0.0F, 0.0F, tex.width(), tex.height(), tex.width(), tex.height());

        if (fill >= 0.999F) {
            if (style.tintSingle() || style.flashProgress() > 0.0F) {
                applyRgbColor(graphics, style.rgb(), opacity);
            } else {
                graphics.setColor(1.0F, 1.0F, 1.0F, opacity);
            }
            graphics.blit(tex.id(), x, y, w, h, 0.0F, 0.0F, tex.width(), tex.height(), tex.width(), tex.height());
        } else if (fill > 0.0F) {
            enableClip(graphics, x, y, w, h, fill, verticalFill);
            if (style.tintSingle() || style.flashProgress() > 0.0F) {
                applyRgbColor(graphics, style.rgb(), 0.78F * opacity);
            } else {
                graphics.setColor(0.80F, 0.80F, 0.80F, 0.85F * opacity);
            }
            graphics.blit(tex.id(), x, y, w, h, 0.0F, 0.0F, tex.width(), tex.height(), tex.width(), tex.height());
            graphics.disableScissor();
        }
    }

    private static void drawFallbackBar(
            GuiGraphics graphics,
            int x,
            int y,
            float fill,
            boolean verticalFill,
            RenderStyle style
    ) {
        int w = style.iconW();
        int h = style.iconH();
        float opacity = style.opacity();

        int borderRgb = style.flashProgress() > 0.0F
                ? blendRgb(0x090C12, PERFECT_FLASH_RGB, style.flashProgress() * 0.60F)
                : 0x090C12;
        int borderAlpha = Math.clamp(Math.round(0xD8 * opacity), 0, 255);
        int borderColor = (borderAlpha << 24) | borderRgb;
        graphics.fill(x, y, x + w, y + 1, borderColor);
        graphics.fill(x, y + h - 1, x + w, y + h, borderColor);
        graphics.fill(x, y + 1, x + 1, y + h - 1, borderColor);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, borderColor);

        int innerX = x + 1;
        int innerY = y + 1;
        int innerW = Math.max(1, w - 2);
        int innerH = Math.max(1, h - 2);

        int bgAlpha = Math.clamp(Math.round(0x80 * opacity), 0, 255);
        int bgColor = (bgAlpha << 24) | 0x181C24;
        graphics.fill(innerX, innerY, innerX + innerW, innerY + innerH, bgColor);

        if (fill <= 0.0F) {
            return;
        }

        boolean full = fill >= 0.999F;
        int fillAlpha = Math.clamp(Math.round((full ? 0xF2 : 0xB8) * opacity), 0, 255);
        int fillColor = (fillAlpha << 24) | style.rgb();
        int highlightColor = (fillAlpha << 24) | blendRgb(style.rgb(), 0xFFFFFF, 0.28F);

        if (verticalFill) {
            int fillH = full ? innerH : Math.max(1, Math.round(fill * innerH));
            int fillTop = innerY + innerH - fillH;
            graphics.fill(innerX, fillTop, innerX + innerW, innerY + innerH, fillColor);
            if (full && innerW >= 2) {
                graphics.fill(innerX, fillTop, innerX + 1, innerY + innerH, highlightColor);
            }
        } else {
            int fillW = full ? innerW : Math.max(1, Math.round(fill * innerW));
            graphics.fill(innerX, innerY, innerX + fillW, innerY + innerH, fillColor);
            if (full && innerH >= 2) {
                graphics.fill(innerX, innerY, innerX + fillW, innerY + 1, highlightColor);
            }
        }
    }

    private static void drawCooldownBarHorizontal(
            GuiGraphics graphics,
            int x,
            int y,
            int totalWidth,
            RenderStyle style
    ) {
        if (totalWidth <= 0) {
            return;
        }
        int trackAlpha = Math.clamp(Math.round(0x88 * style.opacity()), 0, 255);
        graphics.fill(x, y, x + totalWidth, y + 1, (trackAlpha << 24) | 0x090C12);

        int barW = Math.max(1, Math.round(totalWidth * style.cooldownProgress()));
        int fillAlpha = Math.clamp(Math.round(0xCC * style.opacity()), 0, 255);
        int barRgb = blendRgb(style.rgb(), 0xFFFFFF, 0.35F);
        graphics.fill(x, y, x + barW, y + 1, (fillAlpha << 24) | barRgb);
    }

    private static void drawCooldownBarVertical(
            GuiGraphics graphics,
            int x,
            int topY,
            int totalHeight,
            RenderStyle style
    ) {
        if (totalHeight <= 0) {
            return;
        }
        int trackAlpha = Math.clamp(Math.round(0x88 * style.opacity()), 0, 255);
        graphics.fill(x, topY, x + 1, topY + totalHeight, (trackAlpha << 24) | 0x090C12);

        int barH = Math.max(1, Math.round(totalHeight * style.cooldownProgress()));
        int fillAlpha = Math.clamp(Math.round(0xCC * style.opacity()), 0, 255);
        int barRgb = blendRgb(style.rgb(), 0xFFFFFF, 0.35F);
        int barTop = topY + totalHeight - barH;
        graphics.fill(x, barTop, x + 1, topY + totalHeight, (fillAlpha << 24) | barRgb);
    }

    private static int blendRgb(int fromRgb, int toRgb, float factor) {
        float clamped = Mth.clamp(factor, 0.0F, 1.0F);
        int r1 = (fromRgb >> 16) & 0xFF;
        int g1 = (fromRgb >> 8) & 0xFF;
        int b1 = fromRgb & 0xFF;
        int r2 = (toRgb >> 16) & 0xFF;
        int g2 = (toRgb >> 8) & 0xFF;
        int b2 = toRgb & 0xFF;
        int r = Math.round(Mth.lerp(clamped, r1, r2));
        int g = Math.round(Mth.lerp(clamped, g1, g2));
        int b = Math.round(Mth.lerp(clamped, b1, b2));
        return (r << 16) | (g << 8) | b;
    }

    private static void enableClip(GuiGraphics graphics, int x, int y, int w, int h, float fill, boolean verticalFill) {
        if (verticalFill) {
            int clipH = Math.max(1, Math.round(fill * h));
            graphics.enableScissor(x, y + h - clipH, x + w, y + h);
        } else {
            int clipW = Math.max(1, Math.round(fill * w));
            graphics.enableScissor(x, y, x + clipW, y + h);
        }
    }

    private static void applyRgbColor(GuiGraphics graphics, int rgb, float alpha) {
        float r = ((rgb >> 16) & 0xFF) / 255.0F;
        float g = ((rgb >> 8) & 0xFF) / 255.0F;
        float b = (rgb & 0xFF) / 255.0F;
        graphics.setColor(r, g, b, alpha);
    }

    private record RenderStyle(
            HudTextureRegistry.ResolvedIcon icon,
            int iconW,
            int iconH,
            int spacing,
            int rgb,
            float opacity,
            boolean tintSingle,
            float cooldownProgress,
            float flashProgress
    ) {
    }
}