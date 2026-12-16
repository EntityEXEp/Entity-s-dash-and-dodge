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
import net.minecraft.world.entity.LivingEntity;

public class StaminaHudOverlay {
    public static final ResourceLocation LAYER_ID =
            ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "stamina_arrows");

    private static final int MAX_ROWS_PER_COLUMN = 3;
    private static final int FALLBACK_VERT_W = 6;
    private static final int FALLBACK_VERT_H = 8;
    private static final int FALLBACK_HORIZ_W = 13;
    private static final int FALLBACK_HORIZ_H = 5;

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
        float opacity = ClientConfig.HUD_OPACITY.get().floatValue();
        int rgb = ClientConfig.getActiveColorRgb();
        boolean tintSingle = ClientConfig.TINT_TEXTURE.getAsBoolean();

        if (vertical) {
            renderVerticalBesideHotbar(player, guiGraphics, icon, iconW, iconH, spacing, maxCharges, partialTick, rgb, opacity, tintSingle);
        } else {
            renderHorizontal(mc, player, guiGraphics, position, icon, iconW, iconH, spacing, maxCharges, partialTick, rgb, opacity, tintSingle);
        }
    }

    private static void renderVerticalBesideHotbar(
            LocalPlayer player,
            GuiGraphics guiGraphics,
            HudTextureRegistry.ResolvedIcon icon,
            int iconW,
            int iconH,
            int spacing,
            int maxCharges,
            float partialTick,
            int rgb,
            float opacity,
            boolean tintSingle
    ) {
        int screenWidth = guiGraphics.guiWidth();
        int screenHeight = guiGraphics.guiHeight();
        int baseX = screenWidth / 2 + 94 + ClientConfig.HUD_OFFSET_X.get();
        if (player.getMainArm() == HumanoidArm.LEFT && !player.getOffhandItem().isEmpty()) {
            baseX += 29;
        }
        int bottomY = screenHeight - 2 + ClientConfig.HUD_OFFSET_Y.get();
        int stepX = Math.max(2, iconW + spacing);
        int stepY = Math.max(2, iconH + spacing);

        for (int i = 0; i < maxCharges; i++) {
            int col = i / MAX_ROWS_PER_COLUMN;
            int row = i % MAX_ROWS_PER_COLUMN;
            int drawX = baseX + col * stepX;
            int drawY = bottomY - iconH - row * stepY;
            float fill = ClientStaminaData.getChargeFill(i, partialTick);
            drawCharge(guiGraphics, icon, drawX, drawY, iconW, iconH, fill, true, rgb, opacity, tintSingle);
        }
    }

    private static void renderHorizontal(
            Minecraft mc,
            LocalPlayer player,
            GuiGraphics guiGraphics,
            ClientConfig.HudPosition position,
            HudTextureRegistry.ResolvedIcon icon,
            int iconW,
            int iconH,
            int spacing,
            int maxCharges,
            float partialTick,
            int rgb,
            float opacity,
            boolean tintSingle
    ) {
        int screenWidth = guiGraphics.guiWidth();
        int screenHeight = guiGraphics.guiHeight();
        int stepX = Math.max(2, iconW + spacing);
        int totalWidth = iconW + Math.max(0, maxCharges - 1) * stepX;
        int offsetX = ClientConfig.HUD_OFFSET_X.get();
        int offsetY = ClientConfig.HUD_OFFSET_Y.get();
        boolean hasSurvivalBars = mc.gameMode != null && mc.gameMode.canHurtPlayer();

        int startX;
        int baseY;
        switch (position) {
            case ABOVE_HEALTH -> {
                startX = screenWidth / 2 - 91 + offsetX;
                baseY = computeHealthBarTop(player, screenHeight, iconH, hasSurvivalBars) + offsetY;
            }
            case BELOW_CROSSHAIR -> {
                startX = (screenWidth - totalWidth) / 2 + offsetX;
                baseY = screenHeight / 2 + 15 + offsetY;
            }
            default -> {
                startX = screenWidth / 2 + 91 - totalWidth + offsetX;
                baseY = computeFoodBarTop(player, screenHeight, iconH, hasSurvivalBars) + offsetY;
            }
        }

        for (int i = 0; i < maxCharges; i++) {
            int drawX = startX + i * stepX;
            float fill = ClientStaminaData.getChargeFill(i, partialTick);
            drawCharge(guiGraphics, icon, drawX, baseY, iconW, iconH, fill, false, rgb, opacity, tintSingle);
        }
    }

    private static int computeHealthBarTop(LocalPlayer player, int screenHeight, int iconH, boolean hasSurvivalBars) {
        if (!hasSurvivalBars) {
            return screenHeight - 25 - iconH;
        }
        float maxHealth = Math.max(player.getMaxHealth(), (float) Mth.ceil(player.getHealth()));
        int absorb = Mth.ceil(player.getAbsorptionAmount());
        int totalHearts = Math.max(1, Mth.ceil((maxHealth + absorb) / 2.0F));
        int rows = Mth.ceil(totalHearts / 10.0F);
        int rowHeight = Math.max(10 - (rows - 2), 3);

        int topBarY = screenHeight - 39 - (rows - 1) * rowHeight;
        if (player.getArmorValue() > 0) {
            topBarY -= 10;
        }
        return topBarY - 1 - iconH;
    }

    private static int computeFoodBarTop(LocalPlayer player, int screenHeight, int iconH, boolean hasSurvivalBars) {
        if (!hasSurvivalBars) {
            return screenHeight - 25 - iconH;
        }
        int rows = 1;
        if (player.getVehicle() instanceof LivingEntity mount && mount.showVehicleHealth()) {
            int mountHearts = Mth.ceil(mount.getMaxHealth() / 2.0F);
            rows = Mth.clamp(Mth.ceil(mountHearts / 10.0F), 1, 3);
        }
        if (player.isUnderWater() || player.getAirSupply() < player.getMaxAirSupply()) {
            rows += 1;
        }
        int topBarY = screenHeight - 39 - (rows - 1) * 10;
        return topBarY - 1 - iconH;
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
            HudTextureRegistry.ResolvedIcon icon,
            int x,
            int y,
            int w,
            int h,
            float fill,
            boolean verticalFill,
            int rgb,
            float opacity,
            boolean tintSingle
    ) {
        if (icon == null) {
            drawFallbackBar(graphics, x, y, w, h, fill, verticalFill, rgb, opacity);
            return;
        }

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        if (icon.isLayered()) {
            drawLayeredTexture(graphics, icon.background(), icon.foreground(), x, y, w, h, fill, verticalFill, rgb, opacity);
        } else {
            drawSingleTexture(graphics, icon.foreground(), x, y, w, h, fill, verticalFill, rgb, opacity, tintSingle);
        }

        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
    }

    private static void drawLayeredTexture(
            GuiGraphics graphics,
            HudTextureRegistry.TextureEntry bg,
            HudTextureRegistry.TextureEntry fg,
            int x,
            int y,
            int w,
            int h,
            float fill,
            boolean verticalFill,
            int rgb,
            float opacity
    ) {
        graphics.setColor(1.0F, 1.0F, 1.0F, opacity);
        graphics.blit(bg.id(), x, y, w, h, 0.0F, 0.0F, bg.width(), bg.height(), bg.width(), bg.height());

        if (fill >= 0.999F) {
            applyRgbColor(graphics, rgb, opacity);
            graphics.blit(fg.id(), x, y, w, h, 0.0F, 0.0F, fg.width(), fg.height(), fg.width(), fg.height());
        } else if (fill > 0.0F) {
            enableClip(graphics, x, y, w, h, fill, verticalFill);
            applyRgbColor(graphics, rgb, 0.80F * opacity);
            graphics.blit(fg.id(), x, y, w, h, 0.0F, 0.0F, fg.width(), fg.height(), fg.width(), fg.height());
            graphics.disableScissor();
        }
    }

    private static void drawSingleTexture(
            GuiGraphics graphics,
            HudTextureRegistry.TextureEntry tex,
            int x,
            int y,
            int w,
            int h,
            float fill,
            boolean verticalFill,
            int rgb,
            float opacity,
            boolean tintSingle
    ) {
        graphics.setColor(0.18F, 0.20F, 0.25F, 0.45F * opacity);
        graphics.blit(tex.id(), x, y, w, h, 0.0F, 0.0F, tex.width(), tex.height(), tex.width(), tex.height());

        if (fill >= 0.999F) {
            if (tintSingle) {
                applyRgbColor(graphics, rgb, opacity);
            } else {
                graphics.setColor(1.0F, 1.0F, 1.0F, opacity);
            }
            graphics.blit(tex.id(), x, y, w, h, 0.0F, 0.0F, tex.width(), tex.height(), tex.width(), tex.height());
        } else if (fill > 0.0F) {
            enableClip(graphics, x, y, w, h, fill, verticalFill);
            if (tintSingle) {
                applyRgbColor(graphics, rgb, 0.78F * opacity);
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
            int w,
            int h,
            float fill,
            boolean verticalFill,
            int rgb,
            float opacity
    ) {
        // 1px dark Minecraft-style pixel border
        int borderAlpha = Math.clamp(Math.round(0xD8 * opacity), 0, 255);
        int borderColor = (borderAlpha << 24) | 0x090C12;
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
        int fillColor = (fillAlpha << 24) | rgb;
        int highlightColor = (fillAlpha << 24) | lightenRgb(rgb, 0.28F);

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

    private static int lightenRgb(int rgb, float factor) {
        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        r = Math.min(255, Math.round(r + (255 - r) * factor));
        g = Math.min(255, Math.round(g + (255 - g) * factor));
        b = Math.min(255, Math.round(b + (255 - b) * factor));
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
}