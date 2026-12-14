package com.entityexep.entitys_dodge.client;

import net.neoforged.neoforge.common.ModConfigSpec;

public class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue SHOW_STAMINA_HUD;
    public static final ModConfigSpec.BooleanValue HIDE_HUD_WHEN_FULL;
    public static final ModConfigSpec.EnumValue<HudPosition> HUD_POSITION;
    public static final ModConfigSpec.EnumValue<ArrowTheme> ARROW_THEME;
    public static final ModConfigSpec.IntValue HUD_OFFSET_X;
    public static final ModConfigSpec.IntValue HUD_OFFSET_Y;

    static {
        BUILDER.push("hud");
        SHOW_STAMINA_HUD = BUILDER
                .comment("Show the dodge stamina arrows on the screen.")
                .define("showStaminaHud", true);
        HIDE_HUD_WHEN_FULL = BUILDER
                .comment("Hide stamina arrows when all charges are full.")
                .define("hideHudWhenFull", false);
        HUD_POSITION = BUILDER
                .comment("Where to place the stamina arrows: vertical beside the hotbar, or horizontal above food/health/below crosshair.")
                .defineEnum("hudPosition", HudPosition.RIGHT_OF_HOTBAR);
        ARROW_THEME = BUILDER
                .comment("Color theme for the stamina arrows.")
                .defineEnum("arrowTheme", ArrowTheme.CYAN);
        HUD_OFFSET_X = BUILDER
                .comment("Fine horizontal pixel offset for the stamina HUD.")
                .defineInRange("hudOffsetX", 0, -300, 300);
        HUD_OFFSET_Y = BUILDER
                .comment("Fine vertical pixel offset for the stamina HUD.")
                .defineInRange("hudOffsetY", 0, -300, 300);
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    public enum HudPosition {
        RIGHT_OF_HOTBAR,
        ABOVE_FOOD,
        ABOVE_HEALTH,
        BELOW_CROSSHAIR
    }

    public enum ArrowTheme {
        CYAN(0xFF38BDF8, 0xFFBAE6FD, 0xCC0EA5E9),
        GOLD(0xFFFBBF24, 0xFFFEF08A, 0xCCD97706),
        EMERALD(0xFF34D399, 0xFFA7F3D0, 0xCC059669),
        CRIMSON(0xFFF87171, 0xFFFECACA, 0xCCDC2626),
        WHITE(0xFFE5E7EB, 0xFFFFFFFF, 0xCC9CA3AF);

        public final int fillColor;
        public final int highlightColor;
        public final int chargingColor;

        ArrowTheme(int fillColor, int highlightColor, int chargingColor) {
            this.fillColor = fillColor;
            this.highlightColor = highlightColor;
            this.chargingColor = chargingColor;
        }
    }
}