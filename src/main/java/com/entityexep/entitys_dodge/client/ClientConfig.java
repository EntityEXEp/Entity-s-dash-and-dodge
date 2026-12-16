package com.entityexep.entitys_dodge.client;

import net.neoforged.neoforge.common.ModConfigSpec;

public class ClientConfig {
    private ClientConfig() {
    }

    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue SHOW_STAMINA_HUD;
    public static final ModConfigSpec.BooleanValue HIDE_HUD_WHEN_FULL;
    public static final ModConfigSpec.BooleanValue DENIED_FEEDBACK_SOUND;
    public static final ModConfigSpec.EnumValue<HudPosition> HUD_POSITION;
    public static final ModConfigSpec.ConfigValue<String> TEXTURE_NAME;
    public static final ModConfigSpec.BooleanValue TINT_TEXTURE;
    public static final ModConfigSpec.EnumValue<ArrowTheme> ARROW_THEME;
    public static final ModConfigSpec.ConfigValue<String> CUSTOM_COLOR_HEX;
    public static final ModConfigSpec.IntValue ARROW_SIZE;
    public static final ModConfigSpec.IntValue ARROW_SPACING;
    public static final ModConfigSpec.DoubleValue HUD_OPACITY;
    public static final ModConfigSpec.IntValue HUD_OFFSET_X;
    public static final ModConfigSpec.IntValue HUD_OFFSET_Y;

    public static final ModConfigSpec.EnumValue<CameraMode> CAMERA_MODE;
    public static final ModConfigSpec.BooleanValue CAMERA_FIRST_PERSON_ONLY;

    public static final ModConfigSpec.BooleanValue SHOW_TIME_IN_TICKS;

    static {
        BUILDER.push("hud");
        SHOW_STAMINA_HUD = BUILDER
                .comment("Show the dodge stamina indicator on the screen.")
                .define("showStaminaHud", true);
        HIDE_HUD_WHEN_FULL = BUILDER
                .comment("Hide stamina HUD when all charges are full.")
                .define("hideHudWhenFull", false);
        DENIED_FEEDBACK_SOUND = BUILDER
                .comment("Play a subtle sound when pressing Dash & Dodge without enough stamina or while blocked.")
                .define("deniedFeedbackSound", true);
        HUD_POSITION = BUILDER
                .comment("HUD placement: vertical beside the hotbar, or horizontal above food/health/below crosshair.")
                .defineEnum("hudPosition", HudPosition.RIGHT_OF_HOTBAR);
        TEXTURE_NAME = BUILDER
                .comment("Texture name inside assets/entitys_dodge/textures/gui/ (without .png), or 'auto' to pick automatically.")
                .define("textureName", "auto");
        TINT_TEXTURE = BUILDER
                .comment("Apply the selected color theme to single-file PNG textures (paired _bg/_fill textures always tint _fill).")
                .define("tintTexture", false);
        ARROW_THEME = BUILDER
                .comment("Color theme for fallback HUD or tinted textures. Choose CUSTOM to use customColorHex.")
                .defineEnum("arrowTheme", ArrowTheme.CYAN);
        CUSTOM_COLOR_HEX = BUILDER
                .comment("Custom hex color (#RRGGBB) used when arrowTheme is set to CUSTOM.")
                .define("customColorHex", "#38BDF8", ClientConfig::isValidHex);
        ARROW_SIZE = BUILDER
                .comment("Icon height in GUI pixels (0 = automatic size from your PNG file).")
                .defineInRange("arrowSize", 0, 0, 32);
        ARROW_SPACING = BUILDER
                .comment("Gap in GUI pixels between stamina icons.")
                .defineInRange("arrowSpacing", 2, -8, 16);
        HUD_OPACITY = BUILDER
                .comment("Overall opacity of the stamina HUD (0.2 to 1.0).")
                .defineInRange("hudOpacity", 1.0, 0.2, 1.0);
        HUD_OFFSET_X = BUILDER
                .comment("Fine horizontal pixel offset for the stamina HUD.")
                .defineInRange("hudOffsetX", 0, -300, 300);
        HUD_OFFSET_Y = BUILDER
                .comment("Fine vertical pixel offset for the stamina HUD.")
                .defineInRange("hudOffsetY", 0, -300, 300);
        BUILDER.pop();

        BUILDER.push("camera");
        CAMERA_MODE = BUILDER
                .comment("Camera behavior during a dodge: STABLE (none), SUBTLE (gentle tilt), or FULL_ROLL (360-degree front flip on forward roll).")
                .defineEnum("cameraMode", CameraMode.SUBTLE);
        CAMERA_FIRST_PERSON_ONLY = BUILDER
                .comment("Apply dodge camera motion only in first-person view.")
                .define("cameraFirstPersonOnly", true);
        BUILDER.pop();

        BUILDER.push("ui");
        SHOW_TIME_IN_TICKS = BUILDER
                .comment("Display time durations in ticks (1 s = 20 ticks) instead of seconds in the config screen.")
                .define("showTimeInTicks", false);
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    public static boolean isValidHex(Object obj) {
        if (!(obj instanceof String raw)) {
            return false;
        }
        String hex = raw.startsWith("#") ? raw.substring(1) : raw;
        if (hex.length() != 6) {
            return false;
        }
        for (int i = 0; i < 6; i++) {
            if (Character.digit(hex.charAt(i), 16) == -1) {
                return false;
            }
        }
        return true;
    }

    public static int getActiveColorRgb() {
        ArrowTheme theme = ARROW_THEME.get();
        if (theme != ArrowTheme.CUSTOM) {
            return theme.rgb;
        }
        String raw = CUSTOM_COLOR_HEX.get();
        String hex = raw.startsWith("#") ? raw.substring(1) : raw;
        try {
            return Integer.parseInt(hex, 16) & 0xFFFFFF;
        } catch (NumberFormatException ex) {
            return ArrowTheme.CYAN.rgb;
        }
    }

    public enum HudPosition {
        RIGHT_OF_HOTBAR,
        ABOVE_FOOD,
        ABOVE_HEALTH,
        BELOW_CROSSHAIR
    }

    public enum ArrowTheme {
        CYAN(0x38BDF8),
        GOLD(0xFBBF24),
        EMERALD(0x34D399),
        CRIMSON(0xF87171),
        AMETHYST(0xC084FC),
        COPPER(0xFB923C),
        ICE(0xBAE6FD),
        WHITE(0xFFFFFF),
        CUSTOM(0x38BDF8);

        public final int rgb;

        ArrowTheme(int rgb) {
            this.rgb = rgb;
        }
    }

    public enum CameraMode {
        STABLE,
        SUBTLE,
        FULL_ROLL
    }
}