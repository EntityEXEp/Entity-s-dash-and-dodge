package com.entityexep.entitys_dodge.client;

import com.entityexep.entitys_dodge.EntitysDodge;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;

public class StaminaHudOverlay {
    public static final ResourceLocation LAYER_ID =
            ResourceLocation.fromNamespaceAndPath(EntitysDodge.MODID, "stamina_arrows");

    private static final int ARROW_SIZE = 7;
    private static final int GAP_VERTICAL = 1;
    private static final int GAP_HORIZONTAL = 2;
    private static final int MAX_ROWS_PER_COLUMN = 3;

    private static final int OUTLINE_COLOR = 0xDD0B0F17;
    private static final int EMPTY_COLOR = 0x992D3442;

    public static void render(GuiGraphics guiGraphics, DeltaTracker deltaTracker) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null
                || mc.options.hideGui
                || mc.player.isSpectator()
                || !ClientConfig.SHOW_STAMINA_HUD.get()
                || !ClientStaminaData.isInitialized()) {
            return;
        }

        if (ClientConfig.HIDE_HUD_WHEN_FULL.get() && ClientStaminaData.isFull()) {
            return;
        }

        int maxCharges = ClientStaminaData.getMaxCharges();
        float partialTick = deltaTracker.getGameTimeDeltaPartialTick(false);
        ClientConfig.ArrowTheme theme = ClientConfig.ARROW_THEME.get();
        ClientConfig.HudPosition position = ClientConfig.HUD_POSITION.get();

        int screenWidth = guiGraphics.guiWidth();
        int screenHeight = guiGraphics.guiHeight();
        int offsetX = ClientConfig.HUD_OFFSET_X.get();
        int offsetY = ClientConfig.HUD_OFFSET_Y.get();

        if (position == ClientConfig.HudPosition.RIGHT_OF_HOTBAR) {
            int baseX = screenWidth / 2 + 96 + offsetX;
            if (mc.player.getMainArm() == HumanoidArm.LEFT && !mc.player.getOffhandItem().isEmpty()) {
                baseX += 29;
            }
            int bottomY = screenHeight - 1 + offsetY;

            for (int i = 0; i < maxCharges; i++) {
                int col = i / MAX_ROWS_PER_COLUMN;
                int row = i % MAX_ROWS_PER_COLUMN;
                int arrowX = baseX + col * (ARROW_SIZE + 2);
                int arrowY = bottomY - ARROW_SIZE - row * (ARROW_SIZE + GAP_VERTICAL);
                float fill = ClientStaminaData.getChargeFill(i, partialTick);
                drawUpArrow(guiGraphics, arrowX, arrowY, fill, theme);
            }
            return;
        }

        int totalWidth = maxCharges * ARROW_SIZE + (maxCharges - 1) * GAP_HORIZONTAL;
        int startX;
        int baseY;

        switch (position) {
            case ABOVE_HEALTH -> {
                startX = screenWidth / 2 - 91 + offsetX;
                baseY = screenHeight - 49 + offsetY;
                if (mc.player.getArmorValue() > 0) {
                    baseY -= 10;
                }
            }
            case BELOW_CROSSHAIR -> {
                startX = (screenWidth - totalWidth) / 2 + offsetX;
                baseY = screenHeight / 2 + 16 + offsetY;
            }
            case ABOVE_FOOD -> {
                startX = screenWidth / 2 + 91 - totalWidth + offsetX;
                baseY = screenHeight - 49 + offsetY;
                if (mc.player.isUnderWater() || mc.player.getAirSupply() < mc.player.getMaxAirSupply()) {
                    baseY -= 10;
                }
            }
            default -> {
                startX = screenWidth / 2 + 91 - totalWidth + offsetX;
                baseY = screenHeight - 49 + offsetY;
            }
        }

        for (int i = 0; i < maxCharges; i++) {
            int arrowX = startX + i * (ARROW_SIZE + GAP_HORIZONTAL);
            float fill = ClientStaminaData.getChargeFill(i, partialTick);
            drawRightArrow(guiGraphics, arrowX, baseY, fill, theme);
        }
    }

    private static void drawUpArrow(
            GuiGraphics graphics,
            int x,
            int y,
            float fill,
            ClientConfig.ArrowTheme theme
    ) {
        // Dark 7x7 upward chevron outline
        graphics.fill(x + 3, y, x + 4, y + 1, OUTLINE_COLOR);
        graphics.fill(x + 2, y + 1, x + 3, y + 2, OUTLINE_COLOR);
        graphics.fill(x + 4, y + 1, x + 5, y + 2, OUTLINE_COLOR);
        graphics.fill(x + 1, y + 2, x + 2, y + 3, OUTLINE_COLOR);
        graphics.fill(x + 5, y + 2, x + 6, y + 3, OUTLINE_COLOR);
        graphics.fill(x, y + 3, x + 1, y + 6, OUTLINE_COLOR);
        graphics.fill(x + 6, y + 3, x + 7, y + 6, OUTLINE_COLOR);
        graphics.fill(x + 3, y + 4, x + 4, y + 5, OUTLINE_COLOR);
        graphics.fill(x + 2, y + 5, x + 3, y + 6, OUTLINE_COLOR);
        graphics.fill(x + 4, y + 5, x + 5, y + 6, OUTLINE_COLOR);
        graphics.fill(x + 1, y + 6, x + 2, y + 7, OUTLINE_COLOR);
        graphics.fill(x + 5, y + 6, x + 6, y + 7, OUTLINE_COLOR);

        drawUpChevronCore(graphics, x, y, EMPTY_COLOR);

        if (fill <= 0.0F) {
            return;
        }

        if (fill >= 0.999F) {
            drawUpChevronCore(graphics, x, y, theme.fillColor);
            // Subtle top highlight for full upward arrow
            graphics.fill(x + 3, y + 1, x + 4, y + 2, theme.highlightColor);
            graphics.fill(x + 2, y + 2, x + 4, y + 3, theme.highlightColor);
        } else {
            int clipHeight = Math.max(1, Math.round(fill * ARROW_SIZE));
            graphics.enableScissor(x, y + ARROW_SIZE - clipHeight, x + ARROW_SIZE, y + ARROW_SIZE);
            drawUpChevronCore(graphics, x, y, theme.chargingColor);
            graphics.disableScissor();
        }
    }

    private static void drawUpChevronCore(GuiGraphics graphics, int x, int y, int color) {
        graphics.fill(x + 3, y + 1, x + 4, y + 2, color);
        graphics.fill(x + 2, y + 2, x + 5, y + 3, color);
        graphics.fill(x + 1, y + 3, x + 6, y + 4, color);
        graphics.fill(x + 1, y + 4, x + 3, y + 5, color);
        graphics.fill(x + 4, y + 4, x + 6, y + 5, color);
        graphics.fill(x + 1, y + 5, x + 2, y + 6, color);
        graphics.fill(x + 5, y + 5, x + 6, y + 6, color);
    }

    private static void drawRightArrow(
            GuiGraphics graphics,
            int x,
            int y,
            float fill,
            ClientConfig.ArrowTheme theme
    ) {
        // Dark 7x7 right-pointing chevron outline
        graphics.fill(x + 1, y, x + 4, y + 1, OUTLINE_COLOR);
        graphics.fill(x, y + 1, x + 1, y + 2, OUTLINE_COLOR);
        graphics.fill(x + 4, y + 1, x + 5, y + 2, OUTLINE_COLOR);
        graphics.fill(x + 1, y + 2, x + 2, y + 3, OUTLINE_COLOR);
        graphics.fill(x + 5, y + 2, x + 6, y + 3, OUTLINE_COLOR);
        graphics.fill(x + 2, y + 3, x + 3, y + 4, OUTLINE_COLOR);
        graphics.fill(x + 6, y + 3, x + 7, y + 4, OUTLINE_COLOR);
        graphics.fill(x + 1, y + 4, x + 2, y + 5, OUTLINE_COLOR);
        graphics.fill(x + 5, y + 4, x + 6, y + 5, OUTLINE_COLOR);
        graphics.fill(x, y + 5, x + 1, y + 6, OUTLINE_COLOR);
        graphics.fill(x + 4, y + 5, x + 5, y + 6, OUTLINE_COLOR);
        graphics.fill(x + 1, y + 6, x + 4, y + 7, OUTLINE_COLOR);

        drawRightChevronCore(graphics, x, y, EMPTY_COLOR);

        if (fill <= 0.0F) {
            return;
        }

        if (fill >= 0.999F) {
            drawRightChevronCore(graphics, x, y, theme.fillColor);
            // Subtle top highlight for full right-pointing arrow
            graphics.fill(x + 1, y + 1, x + 4, y + 2, theme.highlightColor);
            graphics.fill(x + 2, y + 2, x + 4, y + 3, theme.highlightColor);
        } else {
            int clipWidth = Math.max(1, Math.round(fill * ARROW_SIZE));
            graphics.enableScissor(x, y, x + clipWidth, y + ARROW_SIZE);
            drawRightChevronCore(graphics, x, y, theme.chargingColor);
            graphics.disableScissor();
        }
    }

    private static void drawRightChevronCore(GuiGraphics graphics, int x, int y, int color) {
        graphics.fill(x + 1, y + 1, x + 4, y + 2, color);
        graphics.fill(x + 2, y + 2, x + 5, y + 3, color);
        graphics.fill(x + 3, y + 3, x + 6, y + 4, color);
        graphics.fill(x + 2, y + 4, x + 5, y + 5, color);
        graphics.fill(x + 1, y + 5, x + 4, y + 6, color);
    }
}