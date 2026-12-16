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

    private static final int HOTBAR_HALF_WIDTH = 91;
    private static final int HOTBAR_SIDE_X_OFFSET = 94;
    private static final int OFFHAND_SLOT_OFFSET = 29;
    private static final int HOTBAR_BOTTOM_MARGIN = 2;
    private static final int CREATIVE_BAR_TOP_OFFSET = 25;
    private static final int SURVIVAL_BAR_TOP_OFFSET = 39;
    private static final int STATUS_BAR_ROW_HEIGHT = 10;
    private static final int CROSSHAIR_Y_OFFSET = 15;
    private static final int HEARTS_PER_ROW = 10;
    private static final int MAX_MOUNT_HEART_ROWS = 3;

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

        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        float deniedAlpha = ClientStaminaData.getDeniedFlashAlpha(partialTick);
        boolean infiniteVisual = player.isCreative() && ClientStaminaData.isInfiniteStaminaInCreative();
        boolean fullVisual = infiniteVisual || ClientStaminaData.isFull();

        if (ClientConfig.HIDE_HUD_WHEN_FULL.getAsBoolean() && fullVisual && deniedAlpha <= 0.0F) {
            return;
        }

        ClientConfig.HudPosition position = ClientConfig.HUD_POSITION.get();
        boolean vertical = position == ClientConfig.HudPosition.RIGHT_OF_HOTBAR;
        HudTextureRegistry.ResolvedIcon icon = HudTextureRegistry.resolve(ClientConfig.TEXTURE_NAME.get(), vertical);
        int iconH = resolveHeight(icon, vertical);
        int iconW = resolveWidth(icon, iconH, vertical);

        RenderParams params = new RenderParams(
                icon,
                iconW,
                iconH,
                ClientConfig.ARROW_SPACING.get(),
                ClientStaminaData.getMaxCharges(),
                partialTick,
                ClientConfig.getActiveColorRgb(),
                ClientConfig.HUD_OPACITY.get().floatValue(),
                ClientConfig.TINT_TEXTURE.getAsBoolean(),
                infiniteVisual,
                deniedAlpha
        );

        if (vertical) {
            renderVerticalBesideHotbar(player, guiGraphics, params);
        } else {
            renderHorizontal(mc, player, guiGraphics, position, params);
        }
    }

    private static void renderVerticalBesideHotbar(LocalPlayer player, GuiGraphics guiGraphics, RenderParams params) {
        int screenWidth = guiGraphics.guiWidth();
        int screenHeight = guiGraphics.guiHeight();
        int baseX = screenWidth / 2 + HOTBAR_SIDE_X_OFFSET + ClientConfig.HUD_OFFSET_X.get();
        if (player.getMainArm() == HumanoidArm.LEFT && !player.getOffhandItem().isEmpty()) {
            baseX += OFFHAND_SLOT_OFFSET;
        }
        int bottomY = screenHeight - HOTBAR_BOTTOM_MARGIN + ClientConfig.HUD_OFFSET_Y.get();
        int stepX = Math.max(2, params.iconW() + params.spacing());
        int stepY = Math.max(2, params.iconH() + params.spacing());

        for (int i = 0; i < params.maxCharges(); i++) {
            int col = i / MAX_ROWS_PER_COLUMN;
            int row = i % MAX_ROWS_PER_COLUMN;
            int drawX = baseX + col * stepX;
            int drawY = bottomY - params.iconH() - row * stepY;
            float fill = params.infiniteVisual() ? 1.0F : ClientStaminaData.getChargeFill(i, params.partialTick());
            drawCharge(guiGraphics, drawX, drawY, fill, true, params);
        }
    }

    private static void renderHorizontal(
            Minecraft mc,
            LocalPlayer player,
            GuiGraphics guiGraphics,
            ClientConfig.HudPosition position,
            RenderParams params
    ) {
        int screenWidth = guiGraphics.guiWidth();
        int screenHeight = guiGraphics.guiHeight();
        int stepX = Math.max(2, params.iconW() + params.spacing());
        int totalWidth = params.iconW() + Math.max(0, params.maxCharges() - 1) * stepX;
        int offsetX = ClientConfig.HUD_OFFSET_X.get();
        int offsetY = ClientConfig.HUD_OFFSET_Y.get();
        boolean hasSurvivalBars = mc.gameMode != null && mc.gameMode.canHurtPlayer();

        int startX;
        int baseY;
        switch (position) {
            case ABOVE_HEALTH -> {
                startX = screenWidth / 2 - HOTBAR_HALF_WIDTH + offsetX;
                baseY = computeHealthBarTop(player, screenHeight, params.iconH(), hasSurvivalBars) + offsetY;
            }
            case BELOW_CROSSHAIR -> {
                startX = (screenWidth - totalWidth) / 2 + offsetX;
                baseY = screenHeight / 2 + CROSSHAIR_Y_OFFSET + offsetY;
            }
            default -> {
                startX = screenWidth / 2 + HOTBAR_HALF_WIDTH - totalWidth + offsetX;
                baseY = computeFoodBarTop(player, screenHeight, params.iconH(), hasSurvivalBars) + offsetY;
            }
        }

        for (int i = 0; i < params.maxCharges(); i++) {
            int drawX = startX + i * stepX;
            float fill = params.infiniteVisual() ? 1.0F : ClientStaminaData.getChargeFill(i, params.partialTick());
            drawCharge(guiGraphics, drawX, baseY, fill, false, params);
        }
    }

    private static int computeHealthBarTop(LocalPlayer player, int screenHeight, int iconH, boolean hasSurvivalBars) {
        if (!hasSurvivalBars) {
            return screenHeight - CREATIVE_BAR_TOP_OFFSET - iconH;
        }
        float maxHealth = Math.max(player.getMaxHealth(), (float) Mth.ceil(player.getHealth()));
        int absorb = Mth.ceil(player.getAbsorptionAmount());
        int totalHearts = Math.max(1, Mth.ceil((maxHealth + absorb) / 2.0F));
        int rows = Mth.ceil(totalHearts / (float) HEARTS_PER_ROW);
        int rowHeight = Math.max(STATUS_BAR_ROW_HEIGHT - (rows - 2), 3);

        int topBarY = screenHeight - SURVIVAL_BAR_TOP_OFFSET - (rows - 1) * rowHeight;
        if (player.getArmorValue() > 0) {
            topBarY -= STATUS_BAR_ROW_HEIGHT;
        }
        return topBarY - 1 - iconH;
    }

    private static int computeFoodBarTop(LocalPlayer player, int screenHeight, int iconH, boolean hasSurvivalBars) {
        if (!hasSurvivalBars) {
            return screenHeight - CREATIVE_BAR_TOP_OFFSET - iconH;
        }
        int rows = 1;
        if (player.getVehicle() instanceof LivingEntity mount && mount.showVehicleHealth()) {
            int mountHearts = Mth.ceil(mount.getMaxHealth() / 2.0F);
            rows = Mth.clamp(Mth.ceil(mountHearts / (float) HEARTS_PER_ROW), 1, MAX_MOUNT_HEART_ROWS);
        }
        if (player.isUnderWater() || player.getAirSupply() < player.getMaxAirSupply()) {
            rows += 1;
        }
        int topBarY = screenHeight - SURVIVAL_BAR_TOP_OFFSET - (rows - 1) * STATUS_BAR_ROW_HEIGHT;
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
            int x,
            int y,
            float fill,
            boolean verticalFill,
            RenderParams params
    ) {
        if (params.icon() == null) {
            drawFallbackBar(graphics, x, y, fill, verticalFill, params);
            return;
        }

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();

        if (params.icon().isLayered()) {
            drawLayeredTexture(graphics, x, y, fill, verticalFill, params);
        } else {
            drawSingleTexture(graphics, params.icon().foreground(), x, y, fill, verticalFill, params);
        }

        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.disableBlend();
    }

    private static void drawLayeredTexture(
            GuiGraphics graphics,
            int x,
            int y,
            float fill,
            boolean verticalFill,
            RenderParams params
    ) {
        HudTextureRegistry.TextureEntry bg = params.icon().background();
        HudTextureRegistry.TextureEntry fg = params.icon().foreground();
        float flash = params.deniedAlpha();
        float gbTint = 1.0F - 0.65F * flash;
        graphics.setColor(1.0F, gbTint, gbTint, params.opacity());
        graphics.blit(bg.id(), x, y, params.iconW(), params.iconH(), 0.0F, 0.0F, bg.width(), bg.height(), bg.width(), bg.height());

        if (fill >= 0.999F) {
            applyRgbColor(graphics, params.rgb(), params.opacity());
            graphics.blit(fg.id(), x, y, params.iconW(), params.iconH(), 0.0F, 0.0F, fg.width(), fg.height(), fg.width(), fg.height());
        } else if (fill > 0.0F) {
            enableClip(graphics, x, y, params.iconW(), params.iconH(), fill, verticalFill);
            applyRgbColor(graphics, params.rgb(), 0.80F * params.opacity());
            graphics.blit(fg.id(), x, y, params.iconW(), params.iconH(), 0.0F, 0.0F, fg.width(), fg.height(), fg.width(), fg.height());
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
            RenderParams params
    ) {
        float flash = params.deniedAlpha();
        float bgR = Mth.lerp(flash, 0.18F, 0.88F);
        float bgG = Mth.lerp(flash, 0.20F, 0.16F);
        float bgB = Mth.lerp(flash, 0.25F, 0.16F);
        float bgA = Mth.lerp(flash, 0.45F, 0.85F) * params.opacity();
        graphics.setColor(bgR, bgG, bgB, bgA);
        graphics.blit(tex.id(), x, y, params.iconW(), params.iconH(), 0.0F, 0.0F, tex.width(), tex.height(), tex.width(), tex.height());

        if (fill >= 0.999F) {
            if (params.tintSingle()) {
                applyRgbColor(graphics, params.rgb(), params.opacity());
            } else {
                graphics.setColor(1.0F, 1.0F, 1.0F, params.opacity());
            }
            graphics.blit(tex.id(), x, y, params.iconW(), params.iconH(), 0.0F, 0.0F, tex.width(), tex.height(), tex.width(), tex.height());
        } else if (fill > 0.0F) {
            enableClip(graphics, x, y, params.iconW(), params.iconH(), fill, verticalFill);
            if (params.tintSingle()) {
                applyRgbColor(graphics, params.rgb(), 0.78F * params.opacity());
            } else {
                graphics.setColor(0.80F, 0.80F, 0.80F, 0.85F * params.opacity());
            }
            graphics.blit(tex.id(), x, y, params.iconW(), params.iconH(), 0.0F, 0.0F, tex.width(), tex.height(), tex.width(), tex.height());
            graphics.disableScissor();
        }
    }

    private static void drawFallbackBar(
            GuiGraphics graphics,
            int x,
            int y,
            float fill,
            boolean verticalFill,
            RenderParams params
    ) {
        int w = params.iconW();
        int h = params.iconH();
        float opacity = params.opacity();
        float flash = params.deniedAlpha();

        int borderAlpha = Math.clamp(Math.round(Mth.lerp(flash, 0xD8, 0xFF) * opacity), 0, 255);
        int borderRgb = lerpRgb(0x090C12, 0xEF4444, flash);
        int borderColor = (borderAlpha << 24) | borderRgb;
        graphics.fill(x, y, x + w, y + 1, borderColor);
        graphics.fill(x, y + h - 1, x + w, y + h, borderColor);
        graphics.fill(x, y + 1, x + 1, y + h - 1, borderColor);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, borderColor);

        int innerX = x + 1;
        int innerY = y + 1;
        int innerW = Math.max(1, w - 2);
        int innerH = Math.max(1, h - 2);

        int bgAlpha = Math.clamp(Math.round(Mth.lerp(flash, 0x80, 0xC8) * opacity), 0, 255);
        int bgRgb = lerpRgb(0x181C24, 0x7F1D1D, flash);
        int bgColor = (bgAlpha << 24) | bgRgb;
        graphics.fill(innerX, innerY, innerX + innerW, innerY + innerH, bgColor);

        if (fill <= 0.0F) {
            return;
        }

        boolean full = fill >= 0.999F;
        int fillAlpha = Math.clamp(Math.round((full ? 0xF2 : 0xB8) * opacity), 0, 255);
        int fillRgb = lerpRgb(params.rgb(), 0xEF4444, flash * 0.5F);
        int fillColor = (fillAlpha << 24) | fillRgb;
        int highlightColor = (fillAlpha << 24) | lightenRgb(fillRgb, 0.28F);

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

    private static int lerpRgb(int fromRgb, int toRgb, float t) {
        if (t <= 0.0F) {
            return fromRgb;
        }
        if (t >= 1.0F) {
            return toRgb;
        }
        int r = Math.round(Mth.lerp(t, (float) ((fromRgb >> 16) & 0xFF), (float) ((toRgb >> 16) & 0xFF)));
        int g = Math.round(Mth.lerp(t, (float) ((fromRgb >> 8) & 0xFF), (float) ((toRgb >> 8) & 0xFF)));
        int b = Math.round(Mth.lerp(t, (float) (fromRgb & 0xFF), (float) (toRgb & 0xFF)));
        return (r << 16) | (g << 8) | b;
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

    private record RenderParams(
            HudTextureRegistry.ResolvedIcon icon,
            int iconW,
            int iconH,
            int spacing,
            int maxCharges,
            float partialTick,
            int rgb,
            float opacity,
            boolean tintSingle,
            boolean infiniteVisual,
            float deniedAlpha
    ) {
    }
}