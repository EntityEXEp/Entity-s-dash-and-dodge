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
    private static final int MAX_HORIZ_SIDE_COLS = 6;
    private static final int MAX_HORIZ_CENTER_COLS = 10;
    private static final int FALLBACK_VERT_W = 6;
    private static final int FALLBACK_VERT_H = 8;
    private static final int FALLBACK_HORIZ_W = 13;
    private static final int FALLBACK_HORIZ_H = 5;
    private static final int PERFECT_FLASH_RGB = 0xFFF7D6;
    private static final int EMPTY_FLASH_RGB = 0xEF4444;
    private static final int EMPTY_FLASH_BG_RGB = 0x7F1D1D;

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

        boolean showCooldown = ClientConfig.SHOW_COOLDOWN_INDICATOR.getAsBoolean();
        boolean showPerfectFlash = ClientConfig.SHOW_PERFECT_DODGE_FLASH.getAsBoolean();
        boolean showEmptyFlash = ClientConfig.SHOW_EMPTY_STAMINA_FLASH.getAsBoolean();

        if (ClientConfig.HIDE_HUD_WHEN_FULL.getAsBoolean()
                && ClientStaminaData.isFull(showCooldown, showPerfectFlash, showEmptyFlash)) {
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

        float cooldownProgress = showCooldown
                ? ClientStaminaData.getCooldownProgress(partialTick)
                : 0.0F;
        float flashProgress = showPerfectFlash
                ? ClientStaminaData.getPerfectFlashProgress(partialTick)
                : 0.0F;
        float emptyFlashProgress = showEmptyFlash
                ? ClientStaminaData.getEmptyFlashProgress(partialTick)
                : 0.0F;

        float baseOpacity = ClientConfig.HUD_OPACITY.get().floatValue();
        float cooldownFactor = cooldownProgress > 0.0F ? (0.68F + 0.32F * (1.0F - cooldownProgress)) : 1.0F;
        float effectiveOpacity = Mth.clamp(
                baseOpacity * cooldownFactor + Math.max(flashProgress, emptyFlashProgress) * 0.20F,
                0.2F,
                1.0F
        );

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
                showCooldown,
                cooldownProgress,
                flashProgress,
                emptyFlashProgress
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

        int rowsPerCol = resolveVerticalRowsPerColumn(screenWidth, screenHeight, baseX, stepX, stepY, maxCharges);
        for (int i = 0; i < maxCharges; i++) {
            int col = i / rowsPerCol;
            int row = i % rowsPerCol;
            int drawX = baseX + col * stepX;
            int drawY = bottomY - style.iconH() - row * stepY;
            float fill = ClientStaminaData.getChargeFill(i, partialTick);
            drawCharge(guiGraphics, drawX, drawY, fill, true, style);
        }

        if (style.cooldownProgress() > 0.0F) {
            int visibleRows = Math.min(maxCharges, rowsPerCol);
            int totalH = style.iconH() + Math.max(0, visibleRows - 1) * stepY;
            int topY = bottomY - totalH;
            drawCooldownBarVertical(guiGraphics, baseX - 2, topY, totalH, style);
        }
    }

    private static int resolveVerticalRowsPerColumn(
            int screenWidth,
            int screenHeight,
            int baseX,
            int stepX,
            int stepY,
            int maxCharges
    ) {
        int neededCols = (maxCharges + MAX_ROWS_PER_COLUMN - 1) / MAX_ROWS_PER_COLUMN;
        int maxColsFit = Math.max(1, (screenWidth - 4 - baseX) / stepX);
        if (neededCols <= maxColsFit) {
            return MAX_ROWS_PER_COLUMN;
        }
        int maxRowsFit = Math.max(MAX_ROWS_PER_COLUMN, (screenHeight - 40) / stepY);
        int wrappedRows = (maxCharges + maxColsFit - 1) / maxColsFit;
        return Math.clamp(wrappedRows, MAX_ROWS_PER_COLUMN, maxRowsFit);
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
        boolean centered = position == ClientConfig.HudPosition.BELOW_CROSSHAIR;
        int maxPerRow = centered ? MAX_HORIZ_CENTER_COLS : MAX_HORIZ_SIDE_COLS;
        int rows = (maxCharges + maxPerRow - 1) / maxPerRow;
        int maxCols = Math.min(maxCharges, maxPerRow);

        int stepX = Math.max(2, style.iconW() + style.spacing());
        int rowGap = Math.max(1, style.spacing());
        int rowStepY = Math.max(2, style.iconH() + rowGap);
        int maxRowWidth = style.iconW() + Math.max(0, maxCols - 1) * stepX;
        int blockH = rows * style.iconH() + Math.max(0, rows - 1) * rowGap;

        HorizontalLayout layout = resolveHorizontalLayout(
                mc,
                player,
                guiGraphics,
                position,
                style.iconH(),
                blockH,
                style.showCooldown()
        );

        for (int i = 0; i < maxCharges; i++) {
            int row = i / maxPerRow;
            int col = i % maxPerRow;
            int itemsInRow = Math.min(maxPerRow, maxCharges - row * maxPerRow);
            int rowWidth = style.iconW() + Math.max(0, itemsInRow - 1) * stepX;

            int drawX = resolveRowStartX(position, layout.anchorX(), rowWidth) + col * stepX;
            int drawY = centered
                    ? layout.anchorY() + row * rowStepY
                    : layout.anchorY() - row * rowStepY;
            float fill = ClientStaminaData.getChargeFill(i, partialTick);
            drawCharge(guiGraphics, drawX, drawY, fill, false, style);
        }

        if (style.cooldownProgress() > 0.0F) {
            int topRowY = centered
                    ? layout.anchorY()
                    : layout.anchorY() - (rows - 1) * rowStepY;
            int barX = resolveRowStartX(position, layout.anchorX(), maxRowWidth);
            drawCooldownBarHorizontal(guiGraphics, barX, topRowY - 2, maxRowWidth, style);
        }
    }

    private static int resolveRowStartX(ClientConfig.HudPosition position, int anchorX, int rowWidth) {
        if (position == ClientConfig.HudPosition.BELOW_CROSSHAIR) {
            return anchorX - rowWidth / 2;
        }
        if (position == ClientConfig.HudPosition.ABOVE_FOOD) {
            return anchorX - rowWidth;
        }
        return anchorX;
    }

    private static HorizontalLayout resolveHorizontalLayout(
            Minecraft mc,
            LocalPlayer player,
            GuiGraphics guiGraphics,
            ClientConfig.HudPosition position,
            int singleRowH,
            int blockH,
            boolean showCooldown
    ) {
        int screenWidth = guiGraphics.guiWidth();
        int screenHeight = guiGraphics.guiHeight();
        int offsetX = ClientConfig.HUD_OFFSET_X.get();
        int offsetY = ClientConfig.HUD_OFFSET_Y.get();
        boolean hasSurvivalBars = mc.gameMode != null && mc.gameMode.canHurtPlayer();
        boolean reserveStackSpace = Math.abs(offsetX) <= 20 && Math.abs(offsetY) <= 12;

        if (position == ClientConfig.HudPosition.BELOW_CROSSHAIR) {
            return new HorizontalLayout(screenWidth / 2 + offsetX, screenHeight / 2 + 15 + offsetY);
        }

        // Reserve space consistently based on showCooldown so adjacent HUD bars never jitter on dodge
        int reserveHeight = blockH + 1 + (showCooldown ? 2 : 0);
        boolean leftSide = position == ClientConfig.HudPosition.ABOVE_HEALTH;
        StackContext stackCtx = new StackContext(
                screenHeight,
                singleRowH,
                reserveHeight,
                hasSurvivalBars,
                leftSide,
                reserveStackSpace
        );
        int anchorX = leftSide
                ? screenWidth / 2 - 91 + offsetX
                : screenWidth / 2 + 91 + offsetX;
        int bottomRowY = computeStackedBottomRowY(mc, player, stackCtx) + offsetY;
        return new HorizontalLayout(anchorX, bottomRowY);
    }

    private static int computeStackedBottomRowY(
            Minecraft mc,
            LocalPlayer player,
            StackContext ctx
    ) {
        if (!ctx.hasSurvivalBars()) {
            int baseOffset = player.jumpableVehicle() != null ? 33 : 25;
            return ctx.screenHeight() - baseOffset - ctx.singleRowH();
        }
        if (ctx.leftSide()) {
            int baseY = ctx.screenHeight() - mc.gui.leftHeight + 9 - ctx.singleRowH();
            if (ctx.reserveSpace() && ctx.reserveHeight() > 0) {
                mc.gui.leftHeight += ctx.reserveHeight();
            }
            return baseY;
        }
        int baseY = ctx.screenHeight() - mc.gui.rightHeight + 9 - ctx.singleRowH();
        if (ctx.reserveSpace() && ctx.reserveHeight() > 0) {
            mc.gui.rightHeight += ctx.reserveHeight();
        }
        return baseY;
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
            drawLayeredTexture(graphics, x, y, fill, verticalFill, style);
        } else {
            drawSingleTexture(graphics, x, y, fill, verticalFill, style);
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
            RenderStyle style
    ) {
        HudTextureRegistry.TextureEntry bg = style.icon().background();
        HudTextureRegistry.TextureEntry fg = style.icon().foreground();
        int w = style.iconW();
        int h = style.iconH();
        float opacity = style.opacity();

        int bgRgb = applyEmptyFlashTint(0xFFFFFF, style.emptyFlashProgress(), 0.85F);
        if (bgRgb != 0xFFFFFF) {
            applyRgbColor(graphics, bgRgb, opacity);
        } else {
            graphics.setColor(1.0F, 1.0F, 1.0F, opacity);
        }
        graphics.blit(bg.id(), x, y, w, h, 0.0F, 0.0F, bg.width(), bg.height(), bg.width(), bg.height());

        if (fill >= 0.999F) {
            int fgRgb = applyEmptyFlashTint(style.rgb(), style.emptyFlashProgress(), 0.70F);
            applyRgbColor(graphics, fgRgb, opacity);
            graphics.blit(fg.id(), x, y, w, h, 0.0F, 0.0F, fg.width(), fg.height(), fg.width(), fg.height());
        } else if (fill > 0.0F) {
            enableClip(graphics, x, y, w, h, fill, verticalFill);
            int fgRgb = applyEmptyFlashTint(style.rgb(), style.emptyFlashProgress(), 0.70F);
            applyRgbColor(graphics, fgRgb, 0.80F * opacity);
            graphics.blit(fg.id(), x, y, w, h, 0.0F, 0.0F, fg.width(), fg.height(), fg.width(), fg.height());
            graphics.disableScissor();
        }
    }

    private static void drawSingleTexture(
            GuiGraphics graphics,
            int x,
            int y,
            float fill,
            boolean verticalFill,
            RenderStyle style
    ) {
        HudTextureRegistry.TextureEntry tex = style.icon().foreground();
        int w = style.iconW();
        int h = style.iconH();
        float opacity = style.opacity();

        if (style.emptyFlashProgress() > 0.0F) {
            int flashRgb = blendRgb(0x2E3340, EMPTY_FLASH_RGB, style.emptyFlashProgress() * 0.90F);
            applyRgbColor(graphics, flashRgb, Mth.clamp((0.45F + 0.45F * style.emptyFlashProgress()) * opacity, 0.2F, 1.0F));
        } else {
            graphics.setColor(0.18F, 0.20F, 0.25F, 0.45F * opacity);
        }
        graphics.blit(tex.id(), x, y, w, h, 0.0F, 0.0F, tex.width(), tex.height(), tex.width(), tex.height());

        boolean tintedOrFlashing = style.tintSingle() || style.flashProgress() > 0.0F;
        if (fill >= 0.999F) {
            int fgBaseRgb = tintedOrFlashing ? style.rgb() : 0xFFFFFF;
            int fgRgb = applyEmptyFlashTint(fgBaseRgb, style.emptyFlashProgress(), 0.70F);
            if (fgRgb != 0xFFFFFF) {
                applyRgbColor(graphics, fgRgb, opacity);
            } else {
                graphics.setColor(1.0F, 1.0F, 1.0F, opacity);
            }
            graphics.blit(tex.id(), x, y, w, h, 0.0F, 0.0F, tex.width(), tex.height(), tex.width(), tex.height());
        } else if (fill > 0.0F) {
            enableClip(graphics, x, y, w, h, fill, verticalFill);
            int fgBaseRgb = tintedOrFlashing ? style.rgb() : 0xCCCCCC;
            int fgRgb = applyEmptyFlashTint(fgBaseRgb, style.emptyFlashProgress(), 0.70F);
            float fgAlpha = (tintedOrFlashing ? 0.78F : 0.85F) * opacity;
            applyRgbColor(graphics, fgRgb, fgAlpha);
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
        if (style.iconW() <= 2 || style.iconH() <= 2) {
            int baseRgb = fill > 0.0F ? style.rgb() : 0x181C24;
            int rgb = applyEmptyFlashTint(baseRgb, style.emptyFlashProgress(), 0.85F);
            int alpha = Math.clamp(Math.round((fill >= 0.999F ? 0xF2 : 0xA0) * style.opacity()), 0, 255);
            graphics.fill(x, y, x + style.iconW(), y + style.iconH(), (alpha << 24) | rgb);
            return;
        }
        drawFallbackBorder(graphics, x, y, style);
        drawFallbackBackground(graphics, x, y, style);
        if (fill > 0.0F) {
            drawFallbackFill(graphics, x, y, fill, verticalFill, style);
        }
    }

    private static void drawFallbackBorder(GuiGraphics graphics, int x, int y, RenderStyle style) {
        int w = style.iconW();
        int h = style.iconH();
        int borderRgb = 0x090C12;
        if (style.emptyFlashProgress() > 0.0F) {
            borderRgb = blendRgb(borderRgb, EMPTY_FLASH_RGB, style.emptyFlashProgress() * 0.95F);
        } else if (style.flashProgress() > 0.0F) {
            borderRgb = blendRgb(borderRgb, PERFECT_FLASH_RGB, style.flashProgress() * 0.60F);
        }

        int borderAlpha = Math.clamp(Math.round(0xD8 * style.opacity()), 0, 255);
        int borderColor = (borderAlpha << 24) | borderRgb;
        graphics.fill(x, y, x + w, y + 1, borderColor);
        graphics.fill(x, y + h - 1, x + w, y + h, borderColor);
        graphics.fill(x, y + 1, x + 1, y + h - 1, borderColor);
        graphics.fill(x + w - 1, y + 1, x + w, y + h - 1, borderColor);
    }

    private static void drawFallbackBackground(GuiGraphics graphics, int x, int y, RenderStyle style) {
        int innerW = Math.max(1, style.iconW() - 2);
        int innerH = Math.max(1, style.iconH() - 2);
        int bgRgb = style.emptyFlashProgress() > 0.0F
                ? blendRgb(0x181C24, EMPTY_FLASH_BG_RGB, style.emptyFlashProgress() * 0.90F)
                : 0x181C24;
        float bgAlphaScalar = 128.0F + Math.round(80.0F * style.emptyFlashProgress());
        int bgAlpha = Math.clamp(Math.round(bgAlphaScalar * style.opacity()), 0, 255);
        graphics.fill(x + 1, y + 1, x + 1 + innerW, y + 1 + innerH, (bgAlpha << 24) | bgRgb);
    }

    private static void drawFallbackFill(
            GuiGraphics graphics,
            int x,
            int y,
            float fill,
            boolean verticalFill,
            RenderStyle style
    ) {
        int innerX = x + 1;
        int innerY = y + 1;
        int innerW = Math.max(1, style.iconW() - 2);
        int innerH = Math.max(1, style.iconH() - 2);

        boolean full = fill >= 0.999F;
        int fillAlpha = Math.clamp(Math.round((full ? 0xF2 : 0xB8) * style.opacity()), 0, 255);
        int fillColor = (fillAlpha << 24) | style.rgb();
        int highlightColor = (fillAlpha << 24) | blendRgb(style.rgb(), 0xFFFFFF, 0.28F);

        if (verticalFill) {
            int fillH = full ? innerH : Math.max(1, Math.round(fill * innerH));
            int fillTop = innerY + innerH - fillH;
            graphics.fill(innerX, fillTop, innerX + innerW, innerY + innerH, fillColor);
            if (full && innerW >= 2) {
                graphics.fill(innerX, fillTop, innerX + 1, innerY + innerH, highlightColor);
            }
            return;
        }

        int fillW = full ? innerW : Math.max(1, Math.round(fill * innerW));
        graphics.fill(innerX, innerY, innerX + fillW, innerY + innerH, fillColor);
        if (full && innerH >= 2) {
            graphics.fill(innerX, innerY, innerX + fillW, innerY + 1, highlightColor);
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

    private static int applyEmptyFlashTint(int baseRgb, float emptyFlashProgress, float maxBlend) {
        if (emptyFlashProgress <= 0.0F) {
            return baseRgb;
        }
        return blendRgb(baseRgb, EMPTY_FLASH_RGB, emptyFlashProgress * maxBlend);
    }

    private static int blendRgb(int fromRgb, int toRgb, float factor) {
        float clamped = Mth.clamp(factor, 0.0F, 1.0F);
        int r1 = (fromRgb >> 16) & 0xFF;
        int g1 = (fromRgb >> 8) & 0xFF;
        int b1 = fromRgb & 0xFF;
        int r2 = (toRgb >> 16) & 0xFF;
        int g2 = (toRgb >> 8) & 0xFF;
        int b2 = toRgb & 0xFF;
        int r = Math.round(Mth.lerp(clamped, (float) r1, (float) r2));
        int g = Math.round(Mth.lerp(clamped, (float) g1, (float) g2));
        int b = Math.round(Mth.lerp(clamped, (float) b1, (float) b2));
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

    private record HorizontalLayout(int anchorX, int anchorY) {
    }

    private record StackContext(
            int screenHeight,
            int singleRowH,
            int reserveHeight,
            boolean hasSurvivalBars,
            boolean leftSide,
            boolean reserveSpace
    ) {
    }

    private record RenderStyle(
            HudTextureRegistry.ResolvedIcon icon,
            int iconW,
            int iconH,
            int spacing,
            int rgb,
            float opacity,
            boolean tintSingle,
            boolean showCooldown,
            float cooldownProgress,
            float flashProgress,
            float emptyFlashProgress
    ) {
    }
}