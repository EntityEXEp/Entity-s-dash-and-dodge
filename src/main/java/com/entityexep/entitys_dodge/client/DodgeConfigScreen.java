package com.entityexep.entitys_dodge.client;

import com.entityexep.entitys_dodge.Config;
import com.entityexep.entitys_dodge.DodgeEvents;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.layouts.HeaderAndFooterLayout;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

public class DodgeConfigScreen extends Screen {
    private static final int HEADER_HEIGHT = 56;
    private static final int FOOTER_HEIGHT = 36;
    private static final int ITEM_HEIGHT = 25;
    private static final int ROW_WIDTH = 356;
    private static final int CONTROL_WIDTH = 130;
    private static final int RESET_WIDTH = 20;

    private final Screen parent;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, HEADER_HEIGHT, FOOTER_HEIGHT);
    private final Map<ModConfigSpec.ConfigValue<?>, Object> pendingValues = new LinkedHashMap<>();

    private Tab activeTab = Tab.GAMEPLAY;
    private boolean showTimeInTicks;

    private ConfigList list;
    private Button gameplayTabButton;
    private Button hudTabButton;
    private Button unitToggleButton;
    private Button resetTabButton;
    private Button cancelButton;
    private Button doneButton;

    public DodgeConfigScreen(Screen parent) {
        super(Component.translatable("entitys_dodge.configuration.title"));
        this.parent = parent;
        this.showTimeInTicks = ClientConfig.SHOW_TIME_IN_TICKS.getAsBoolean();
        loadCurrentValues();
    }

    private void loadCurrentValues() {
        pendingValues.clear();
        for (ModConfigSpec.ConfigValue<?> val : getGameplayConfigValues()) {
            pendingValues.put(val, val.get());
        }
        for (ModConfigSpec.ConfigValue<?> val : getHudConfigValues()) {
            pendingValues.put(val, val.get());
        }
    }

    @Override
    protected void init() {
        this.list = this.addRenderableWidget(new ConfigList(
                this.minecraft,
                this.width,
                this.layout.getContentHeight(),
                this.layout.getHeaderHeight(),
                ITEM_HEIGHT
        ));

        this.gameplayTabButton = this.addRenderableWidget(
                Button.builder(Component.translatable("entitys_dodge.config_screen.tab.gameplay"), btn -> switchTab(Tab.GAMEPLAY))
                        .bounds(0, 0, 118, 20)
                        .build()
        );
        this.hudTabButton = this.addRenderableWidget(
                Button.builder(Component.translatable("entitys_dodge.config_screen.tab.hud"), btn -> switchTab(Tab.HUD))
                        .bounds(0, 0, 104, 20)
                        .build()
        );
        this.unitToggleButton = this.addRenderableWidget(
                Button.builder(getUnitsButtonLabel(), btn -> toggleTimeUnits())
                        .bounds(0, 0, 96, 20)
                        .tooltip(Tooltip.create(Component.translatable("entitys_dodge.config_screen.units.tooltip")))
                        .build()
        );

        this.resetTabButton = this.addRenderableWidget(
                Button.builder(Component.translatable("entitys_dodge.config_screen.reset_tab"), btn -> resetActiveTab())
                        .bounds(0, 0, 96, 20)
                        .build()
        );
        this.cancelButton = this.addRenderableWidget(
                Button.builder(Component.translatable("entitys_dodge.config_screen.cancel"), btn -> onClose())
                        .bounds(0, 0, 96, 20)
                        .build()
        );
        this.doneButton = this.addRenderableWidget(
                Button.builder(Component.translatable("entitys_dodge.config_screen.save_done"), btn -> saveAndClose())
                        .bounds(0, 0, 106, 20)
                        .build()
        );

        updateHeaderState();
        rebuildEntries(false);
        repositionElements();
    }

    @Override
    protected void repositionElements() {
        this.layout.arrangeElements();
        if (this.list != null) {
            this.list.updateSize(this.width, this.layout);
        }

        int headerStartX = (this.width - 330) / 2;
        int headerY = 26;
        if (this.gameplayTabButton != null) {
            this.gameplayTabButton.setX(headerStartX);
            this.gameplayTabButton.setY(headerY);
        }
        if (this.hudTabButton != null) {
            this.hudTabButton.setX(headerStartX + 124);
            this.hudTabButton.setY(headerY);
        }
        if (this.unitToggleButton != null) {
            this.unitToggleButton.setX(headerStartX + 234);
            this.unitToggleButton.setY(headerY);
        }

        int footerStartX = (this.width - 314) / 2;
        int footerY = this.height - 28;
        if (this.resetTabButton != null) {
            this.resetTabButton.setX(footerStartX);
            this.resetTabButton.setY(footerY);
        }
        if (this.cancelButton != null) {
            this.cancelButton.setX(footerStartX + 104);
            this.cancelButton.setY(footerY);
        }
        if (this.doneButton != null) {
            this.doneButton.setX(footerStartX + 208);
            this.doneButton.setY(footerY);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 9, 0xFFFFFF);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) {
            this.minecraft.setScreen(this.parent);
        }
    }

    private void switchTab(Tab tab) {
        if (this.activeTab == tab) {
            return;
        }
        this.activeTab = tab;
        updateHeaderState();
        rebuildEntries(false);
    }

    private void toggleTimeUnits() {
        this.showTimeInTicks = !this.showTimeInTicks;
        updateHeaderState();
        rebuildEntries(true);
    }

    private void updateHeaderState() {
        if (this.gameplayTabButton != null) {
            this.gameplayTabButton.active = this.activeTab != Tab.GAMEPLAY;
        }
        if (this.hudTabButton != null) {
            this.hudTabButton.active = this.activeTab != Tab.HUD;
        }
        if (this.unitToggleButton != null) {
            this.unitToggleButton.visible = this.activeTab == Tab.GAMEPLAY;
            this.unitToggleButton.setMessage(getUnitsButtonLabel());
        }
        if (this.resetTabButton != null) {
            this.resetTabButton.active = this.activeTab == Tab.HUD || isGameplayEditable();
        }
    }

    private Component getUnitsButtonLabel() {
        return Component.translatable(this.showTimeInTicks
                ? "entitys_dodge.config_screen.units.ticks"
                : "entitys_dodge.config_screen.units.seconds");
    }

    private boolean isGameplayEditable() {
        Minecraft mc = this.minecraft != null ? this.minecraft : Minecraft.getInstance();
        return mc.level == null || ServerLifecycleHooks.getCurrentServer() != null;
    }

    private void resetActiveTab() {
        List<ModConfigSpec.ConfigValue<?>> targets = this.activeTab == Tab.GAMEPLAY
                ? getGameplayConfigValues()
                : getHudConfigValues();
        for (ModConfigSpec.ConfigValue<?> val : targets) {
            resetToDefault(val, pendingValues);
        }
        rebuildEntries(true);
    }

    private void saveAndClose() {
        ClientConfig.SHOW_TIME_IN_TICKS.set(this.showTimeInTicks);
        for (ModConfigSpec.ConfigValue<?> val : getHudConfigValues()) {
            setConfigValue(val, pendingValues.get(val));
        }
        ClientConfig.SPEC.save();

        if (isGameplayEditable()) {
            for (ModConfigSpec.ConfigValue<?> val : getGameplayConfigValues()) {
                setConfigValue(val, pendingValues.get(val));
            }
            Config.SPEC.save();

            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null && !server.isStopped()) {
                server.execute(() -> {
                    for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                        DodgeEvents.syncServerConfig(player);
                        DodgeEvents.syncStamina(player);
                    }
                });
            }
        }

        onClose();
    }

    private void rebuildEntries(boolean preserveScroll) {
        if (this.list == null) {
            return;
        }
        double previousScroll = preserveScroll ? this.list.getScrollAmount() : 0.0;
        this.list.clearAll();

        if (this.activeTab == Tab.GAMEPLAY) {
            buildGameplayEntries();
        } else {
            buildHudEntries();
        }

        if (preserveScroll) {
            this.list.setScrollAmount(previousScroll);
        } else {
            this.list.setScrollAmount(0.0);
        }
    }

    private void buildGameplayEntries() {
        boolean editable = isGameplayEditable();
        if (!editable) {
            this.list.addItem(new SectionEntry(
                    Component.translatable("entitys_dodge.config_screen.multiplayer_notice").withStyle(ChatFormatting.GOLD)
            ));
        }

        this.list.addItem(new SectionEntry(
                Component.translatable("entitys_dodge.configuration.dodge").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
        ));
        addDoubleOption("dodgePower", Config.DODGE_POWER, 0.2, 3.0, 0.05, editable);
        addDoubleOption("rollForwardMultiplier", Config.ROLL_FORWARD_MULTIPLIER, 0.5, 2.0, 0.05, editable);
        addDoubleOption("dodgeUpwardLift", Config.DODGE_UPWARD_LIFT, 0.0, 1.0, 0.02, editable);
        addTimeOption("cooldownSeconds", Config.COOLDOWN_SECONDS, 0.05, 10.0, editable);
        addBooleanOption("allowInAir", Config.ALLOW_IN_AIR, editable);
        addDoubleOption("airDodgeMultiplier", Config.AIR_DODGE_MULTIPLIER, 0.1, 2.0, 0.05, editable);
        addBooleanOption("allowInWater", Config.ALLOW_IN_WATER, editable);
        addDoubleOption("waterDodgeMultiplier", Config.WATER_DODGE_MULTIPLIER, 0.1, 2.0, 0.05, editable);
        addBooleanOption("backstepWhenStill", Config.BACKSTEP_WHEN_STILL, editable);

        this.list.addItem(new SectionEntry(
                Component.translatable("entitys_dodge.configuration.stamina").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
        ));
        addIntOption("maxStaminaCharges", Config.MAX_STAMINA_CHARGES, 1, 10, editable);
        addTimeOption("staminaRegenSeconds", Config.STAMINA_REGEN_SECONDS, 0.25, 15.0, editable);
        addTimeOption("staminaRegenDelaySeconds", Config.STAMINA_REGEN_DELAY_SECONDS, 0.0, 5.0, editable);
        addBooleanOption("resetRegenOnDodge", Config.RESET_REGEN_ON_DODGE, editable);
        addBooleanOption("infiniteStaminaInCreative", Config.INFINITE_STAMINA_IN_CREATIVE, editable);

        this.list.addItem(new SectionEntry(
                Component.translatable("entitys_dodge.configuration.survival").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
        ));
        addBooleanOption("enableHungerPenalty", Config.ENABLE_HUNGER_PENALTY, editable);
        addIntOption("weakDodgeHungerThreshold", Config.WEAK_DODGE_HUNGER_THRESHOLD, 0, 20, editable);
        addDoubleOption("weakDodgeMultiplier", Config.WEAK_DODGE_MULTIPLIER, 0.1, 1.0, 0.05, editable);
        addIntOption("blockDodgeHungerThreshold", Config.BLOCK_DODGE_HUNGER_THRESHOLD, 0, 20, editable);
        addBooleanOption("enableArmorWeight", Config.ENABLE_ARMOR_WEIGHT, editable);
        addDoubleOption("armorPowerPenaltyMax", Config.ARMOR_POWER_PENALTY_MAX, 0.0, 0.75, 0.01, editable);
        addDoubleOption("armorRegenPenaltyMax", Config.ARMOR_REGEN_PENALTY_MAX, 0.0, 2.0, 0.05, editable);

        this.list.addItem(new SectionEntry(
                Component.translatable("entitys_dodge.configuration.perfect_dodge").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
        ));
        addTimeOption("iFrameSeconds", Config.IFRAME_SECONDS, 0.0, 2.0, editable);
        addBooleanOption("enablePerfectDodge", Config.ENABLE_PERFECT_DODGE, editable);
        addIntOption("perfectDodgeStaminaRefund", Config.PERFECT_DODGE_STAMINA_REFUND, 0, 10, editable);
        addTimeOption("perfectDodgeSpeedSeconds", Config.PERFECT_DODGE_SPEED_SECONDS, 0.0, 10.0, editable);
    }

    private void buildHudEntries() {
        this.list.addItem(new SectionEntry(
                Component.translatable("entitys_dodge.configuration.hud").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
        ));
        addBooleanOption("showStaminaHud", ClientConfig.SHOW_STAMINA_HUD, true);
        addBooleanOption("hideHudWhenFull", ClientConfig.HIDE_HUD_WHEN_FULL, true);
        addEnumOption("hudPosition", ClientConfig.HUD_POSITION, ClientConfig.HudPosition.values(), true);
        addTextOption("textureName", ClientConfig.TEXTURE_NAME, 64, false);
        addBooleanOption("tintTexture", ClientConfig.TINT_TEXTURE, true);
        addEnumOption("arrowTheme", ClientConfig.ARROW_THEME, ClientConfig.ArrowTheme.values(), true);
        addTextOption("customColorHex", ClientConfig.CUSTOM_COLOR_HEX, 7, true);
        addIntOption("arrowSize", ClientConfig.ARROW_SIZE, 0, 32, true);
        addIntOption("arrowSpacing", ClientConfig.ARROW_SPACING, -8, 16, true);
        addDoubleOption("hudOpacity", ClientConfig.HUD_OPACITY, 0.2, 1.0, 0.05, true);
        addIntOption("hudOffsetX", ClientConfig.HUD_OFFSET_X, -300, 300, true);
        addIntOption("hudOffsetY", ClientConfig.HUD_OFFSET_Y, -300, 300, true);

        this.list.addItem(new SectionEntry(
                Component.translatable("entitys_dodge.configuration.camera").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
        ));
        addEnumOption("cameraMode", ClientConfig.CAMERA_MODE, ClientConfig.CameraMode.values(), true);
        addBooleanOption("cameraFirstPersonOnly", ClientConfig.CAMERA_FIRST_PERSON_ONLY, true);
    }

    private void addBooleanOption(String key, ModConfigSpec.BooleanValue configValue, boolean editable) {
        Component label = Component.translatable("entitys_dodge.configuration." + key);
        boolean current = getBoolean(configValue);
        boolean def = Boolean.TRUE.equals(configValue.getDefault());

        CycleButton<Boolean> button = CycleButton.onOffBuilder(current)
                .displayOnlyValue()
                .create(0, 0, CONTROL_WIDTH, 20, label, (btn, value) -> pendingValues.put(configValue, value));
        button.active = editable;

        this.list.addItem(new OptionEntry(
                label,
                buildTooltip(configValue, formatBoolean(def)),
                button,
                configValue,
                editable,
                () -> {
                    boolean val = getBoolean(configValue);
                    button.setValue(val);
                }
        ));
    }

    private <E extends Enum<E>> void addEnumOption(
            String key,
            ModConfigSpec.EnumValue<E> configValue,
            E[] values,
            boolean editable
    ) {
        Component label = Component.translatable("entitys_dodge.configuration." + key);
        E current = getEnum(configValue, values);
        E def = configValue.getDefault();

        CycleButton<E> button = CycleButton.<E>builder(DodgeConfigScreen::formatEnumComponent)
                .withValues(values)
                .withInitialValue(current)
                .displayOnlyValue()
                .create(0, 0, CONTROL_WIDTH, 20, label, (btn, value) -> pendingValues.put(configValue, value));
        button.active = editable;

        this.list.addItem(new OptionEntry(
                label,
                buildTooltip(configValue, formatEnumComponent(def).getString()),
                button,
                configValue,
                editable,
                () -> button.setValue(getEnum(configValue, values))
        ));
    }

    private void addIntOption(
            String key,
            ModConfigSpec.IntValue configValue,
            int min,
            int max,
            boolean editable
    ) {
        Component label = Component.translatable("entitys_dodge.configuration." + key);
        int def = configValue.getDefault();

        IntSlider slider = new IntSlider(configValue, min, max);
        slider.active = editable;

        this.list.addItem(new OptionEntry(
                label,
                buildTooltip(configValue, Integer.toString(def)),
                slider,
                configValue,
                editable,
                slider::syncFromDraft
        ));
    }

    private void addDoubleOption(
            String key,
            ModConfigSpec.DoubleValue configValue,
            double min,
            double max,
            double step,
            boolean editable
    ) {
        Component label = Component.translatable("entitys_dodge.configuration." + key);
        double def = configValue.getDefault();

        DoubleSlider slider = new DoubleSlider(configValue, min, max, step);
        slider.active = editable;

        this.list.addItem(new OptionEntry(
                label,
                buildTooltip(configValue, formatDouble(def)),
                slider,
                configValue,
                editable,
                slider::syncFromDraft
        ));
    }

    private void addTimeOption(
            String key,
            ModConfigSpec.DoubleValue configValue,
            double minSeconds,
            double maxSeconds,
            boolean editable
    ) {
        Component label = Component.translatable("entitys_dodge.configuration." + key);
        double defSeconds = configValue.getDefault();

        TimeSlider slider = new TimeSlider(configValue, minSeconds, maxSeconds);
        slider.active = editable;

        this.list.addItem(new OptionEntry(
                label,
                buildTooltip(configValue, formatTime(defSeconds)),
                slider,
                configValue,
                editable,
                slider::syncFromDraft
        ));
    }

    private void addTextOption(
            String key,
            ModConfigSpec.ConfigValue<String> configValue,
            int maxLength,
            boolean hexValidation
    ) {
        Component label = Component.translatable("entitys_dodge.configuration." + key);
        String current = getString(configValue);
        String def = Objects.toString(configValue.getDefault(), "");

        EditBox box = new EditBox(this.font, 0, 0, CONTROL_WIDTH, 20, label);
        box.setMaxLength(maxLength);
        box.setValue(current);
        box.setResponder(text -> {
            if (hexValidation) {
                boolean valid = ClientConfig.isValidHex(text);
                box.setTextColor(valid ? 0xE0E0E0 : 0xFF5555);
                if (valid) {
                    pendingValues.put(configValue, text);
                }
            } else {
                pendingValues.put(configValue, text.trim());
            }
        });

        this.list.addItem(new OptionEntry(
                label,
                buildTooltip(configValue, def),
                box,
                configValue,
                true,
                () -> {
                    String val = getString(configValue);
                    if (!box.getValue().equals(val)) {
                        box.setValue(val);
                    }
                    if (hexValidation) {
                        box.setTextColor(0xE0E0E0);
                    }
                }
        ));
    }

    private Component buildTooltip(ModConfigSpec.ConfigValue<?> configValue, String defaultText) {
        String comment = configValue.getSpec().getComment();
        Component defLine = Component.translatable("entitys_dodge.config_screen.default_line", defaultText)
                .withStyle(ChatFormatting.GRAY);
        if (comment == null || comment.isBlank()) {
            return defLine;
        }
        return Component.literal(comment).append("\n").append(defLine);
    }

    private boolean getBoolean(ModConfigSpec.BooleanValue configValue) {
        Object val = pendingValues.get(configValue);
        if (val instanceof Boolean b) {
            return b;
        }
        return configValue.getAsBoolean();
    }

    private int getInt(ModConfigSpec.IntValue configValue) {
        Object val = pendingValues.get(configValue);
        if (val instanceof Number n) {
            return n.intValue();
        }
        return configValue.get();
    }

    private double getDouble(ModConfigSpec.DoubleValue configValue) {
        Object val = pendingValues.get(configValue);
        if (val instanceof Number n) {
            return n.doubleValue();
        }
        return configValue.get();
    }

    private String getString(ModConfigSpec.ConfigValue<String> configValue) {
        Object val = pendingValues.get(configValue);
        if (val instanceof String s) {
            return s;
        }
        return configValue.get();
    }

    private <E extends Enum<E>> E getEnum(ModConfigSpec.EnumValue<E> configValue, E[] values) {
        Object val = pendingValues.get(configValue);
        if (val != null && values.length > 0 && values[0].getDeclaringClass().isInstance(val)) {
            return values[0].getDeclaringClass().cast(val);
        }
        return configValue.get();
    }

    private String formatTime(double seconds) {
        if (this.showTimeInTicks) {
            return Config.secondsToTicks(seconds) + " t";
        }
        return formatDouble(seconds) + " s";
    }

    private static String formatDouble(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String formatBoolean(boolean value) {
        return value ? "ON" : "OFF";
    }

    private static Component formatEnumComponent(Enum<?> value) {
        String enumName = value.getClass().getSimpleName().toLowerCase(Locale.ROOT);
        String key = "entitys_dodge.enum." + enumName + "." + value.name().toLowerCase(Locale.ROOT);
        return Component.translatable(key);
    }

    @SuppressWarnings("unchecked")
    private static <T> void setConfigValue(ModConfigSpec.ConfigValue<T> configValue, Object value) {
        if (value != null) {
            configValue.set((T) value);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> void resetToDefault(
            ModConfigSpec.ConfigValue<T> configValue,
            Map<ModConfigSpec.ConfigValue<?>, Object> draft
    ) {
        draft.put(configValue, configValue.getDefault());
    }

    private static List<ModConfigSpec.ConfigValue<?>> getGameplayConfigValues() {
        return List.of(
                Config.DODGE_POWER,
                Config.ROLL_FORWARD_MULTIPLIER,
                Config.DODGE_UPWARD_LIFT,
                Config.COOLDOWN_SECONDS,
                Config.ALLOW_IN_AIR,
                Config.AIR_DODGE_MULTIPLIER,
                Config.ALLOW_IN_WATER,
                Config.WATER_DODGE_MULTIPLIER,
                Config.BACKSTEP_WHEN_STILL,
                Config.MAX_STAMINA_CHARGES,
                Config.STAMINA_REGEN_SECONDS,
                Config.STAMINA_REGEN_DELAY_SECONDS,
                Config.RESET_REGEN_ON_DODGE,
                Config.INFINITE_STAMINA_IN_CREATIVE,
                Config.ENABLE_HUNGER_PENALTY,
                Config.WEAK_DODGE_HUNGER_THRESHOLD,
                Config.WEAK_DODGE_MULTIPLIER,
                Config.BLOCK_DODGE_HUNGER_THRESHOLD,
                Config.ENABLE_ARMOR_WEIGHT,
                Config.ARMOR_POWER_PENALTY_MAX,
                Config.ARMOR_REGEN_PENALTY_MAX,
                Config.IFRAME_SECONDS,
                Config.ENABLE_PERFECT_DODGE,
                Config.PERFECT_DODGE_STAMINA_REFUND,
                Config.PERFECT_DODGE_SPEED_SECONDS
        );
    }

    private static List<ModConfigSpec.ConfigValue<?>> getHudConfigValues() {
        return List.of(
                ClientConfig.SHOW_STAMINA_HUD,
                ClientConfig.HIDE_HUD_WHEN_FULL,
                ClientConfig.HUD_POSITION,
                ClientConfig.TEXTURE_NAME,
                ClientConfig.TINT_TEXTURE,
                ClientConfig.ARROW_THEME,
                ClientConfig.CUSTOM_COLOR_HEX,
                ClientConfig.ARROW_SIZE,
                ClientConfig.ARROW_SPACING,
                ClientConfig.HUD_OPACITY,
                ClientConfig.HUD_OFFSET_X,
                ClientConfig.HUD_OFFSET_Y,
                ClientConfig.CAMERA_MODE,
                ClientConfig.CAMERA_FIRST_PERSON_ONLY
        );
    }

    private enum Tab {
        GAMEPLAY,
        HUD
    }

    private static class ConfigList extends ContainerObjectSelectionList<ConfigEntry> {
        ConfigList(Minecraft mc, int width, int height, int y, int itemHeight) {
            super(mc, width, height, y, itemHeight);
        }

        void addItem(ConfigEntry entry) {
            this.addEntry(entry);
        }

        void clearAll() {
            this.clearEntries();
        }

        @Override
        public int getRowWidth() {
            return ROW_WIDTH;
        }

        @Override
        protected int getScrollbarPosition() {
            return this.getRowRight() + 6;
        }
    }

    private abstract static class ConfigEntry extends ContainerObjectSelectionList.Entry<ConfigEntry> {
    }

    private class SectionEntry extends ConfigEntry {
        private final Component text;

        SectionEntry(Component text) {
            this.text = text;
        }

        @Override
        public void render(
                GuiGraphics graphics,
                int index,
                int top,
                int left,
                int width,
                int height,
                int mouseX,
                int mouseY,
                boolean hovering,
                float partialTick
        ) {
            graphics.drawCenteredString(DodgeConfigScreen.this.font, this.text, left + width / 2, top + (height - 8) / 2, 0xFFFFFF);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return List.of();
        }
    }

    private class OptionEntry extends ConfigEntry {
        private final Component label;
        private final Component tooltip;
        private final AbstractWidget control;
        private final Button resetButton;
        private final ModConfigSpec.ConfigValue<?> configValue;
        private final boolean editable;
        private final List<AbstractWidget> widgets = new ArrayList<>(2);

        OptionEntry(
                Component label,
                Component tooltip,
                AbstractWidget control,
                ModConfigSpec.ConfigValue<?> configValue,
                boolean editable,
                Runnable onResetUi
        ) {
            this.label = label;
            this.tooltip = tooltip;
            this.control = control;
            this.configValue = configValue;
            this.editable = editable;

            control.setTooltip(Tooltip.create(tooltip));

            this.resetButton = Button.builder(Component.literal("R"), btn -> {
                        resetToDefault(configValue, pendingValues);
                        onResetUi.run();
                    })
                    .bounds(0, 0, RESET_WIDTH, 20)
                    .tooltip(Tooltip.create(Component.translatable(
                            "entitys_dodge.config_screen.reset_tooltip",
                            formatDefaultForTooltip(configValue)
                    )))
                    .build();

            this.widgets.add(control);
            this.widgets.add(this.resetButton);
        }

        private String formatDefaultForTooltip(ModConfigSpec.ConfigValue<?> value) {
            Object def = value.getDefault();
            if (def instanceof Boolean b) {
                return formatBoolean(b);
            }
            if (def instanceof Enum<?> e) {
                return formatEnumComponent(e).getString();
            }
            if (def instanceof Double d) {
                if (value == Config.COOLDOWN_SECONDS
                        || value == Config.STAMINA_REGEN_SECONDS
                        || value == Config.STAMINA_REGEN_DELAY_SECONDS
                        || value == Config.IFRAME_SECONDS
                        || value == Config.PERFECT_DODGE_SPEED_SECONDS) {
                    return formatTime(d);
                }
                return formatDouble(d);
            }
            return Objects.toString(def, "");
        }

        @Override
        public void render(
                GuiGraphics graphics,
                int index,
                int top,
                int left,
                int width,
                int height,
                int mouseX,
                int mouseY,
                boolean hovering,
                float partialTick
        ) {
            int labelWidth = width - (CONTROL_WIDTH + RESET_WIDTH + 10);
            int labelColor = this.editable ? 0xFFFFFF : 0x909090;
            int textY = top + (height - 8) / 2;

            if (DodgeConfigScreen.this.font.width(this.label) <= labelWidth) {
                graphics.drawString(DodgeConfigScreen.this.font, this.label, left + 2, textY, labelColor);
            } else {
                AbstractWidget.renderScrollingString(
                        graphics,
                        DodgeConfigScreen.this.font,
                        this.label,
                        left + 2,
                        top + 2,
                        left + labelWidth,
                        top + height - 2,
                        labelColor
                );
            }

            if (mouseX >= left && mouseX <= left + labelWidth && mouseY >= top && mouseY <= top + height) {
                DodgeConfigScreen.this.setTooltipForNextRenderPass(this.tooltip);
            }

            int controlX = left + width - (CONTROL_WIDTH + RESET_WIDTH + 4);
            int widgetY = top + (height - 20) / 2;
            this.control.setX(controlX);
            this.control.setY(widgetY);
            this.control.setWidth(CONTROL_WIDTH);
            this.control.render(graphics, mouseX, mouseY, partialTick);

            this.resetButton.setX(left + width - RESET_WIDTH);
            this.resetButton.setY(widgetY);
            this.resetButton.active = this.editable && !Objects.equals(pendingValues.get(this.configValue), this.configValue.getDefault());
            this.resetButton.render(graphics, mouseX, mouseY, partialTick);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return this.widgets;
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            return this.widgets;
        }
    }

    private class IntSlider extends AbstractSliderButton {
        private final ModConfigSpec.IntValue specValue;
        private final int min;
        private final int max;

        IntSlider(ModConfigSpec.IntValue specValue, int min, int max) {
            super(0, 0, CONTROL_WIDTH, 20, Component.empty(), 0.0);
            this.specValue = specValue;
            this.min = min;
            this.max = max;
            syncFromDraft();
        }

        void syncFromDraft() {
            int val = Math.clamp(getInt(this.specValue), this.min, this.max);
            this.value = this.max > this.min ? Mth.clamp((val - this.min) / (double) (this.max - this.min), 0.0, 1.0) : 0.0;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(Integer.toString(getInt(this.specValue))));
        }

        @Override
        protected void applyValue() {
            int val = Math.clamp((int) Math.round(this.min + this.value * (this.max - this.min)), this.min, this.max);
            pendingValues.put(this.specValue, val);
            updateMessage();
        }
    }

    private class DoubleSlider extends AbstractSliderButton {
        private final ModConfigSpec.DoubleValue specValue;
        private final double min;
        private final double max;
        private final double step;

        DoubleSlider(ModConfigSpec.DoubleValue specValue, double min, double max, double step) {
            super(0, 0, CONTROL_WIDTH, 20, Component.empty(), 0.0);
            this.specValue = specValue;
            this.min = min;
            this.max = max;
            this.step = step;
            syncFromDraft();
        }

        void syncFromDraft() {
            double val = Mth.clamp(getDouble(this.specValue), this.min, this.max);
            this.value = this.max > this.min ? Mth.clamp((val - this.min) / (this.max - this.min), 0.0, 1.0) : 0.0;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(formatDouble(getDouble(this.specValue))));
        }

        @Override
        protected void applyValue() {
            double raw = this.min + this.value * (this.max - this.min);
            long steps = Math.round((raw - this.min) / this.step);
            double snapped = Mth.clamp(this.min + steps * this.step, this.min, this.max);
            snapped = Math.round(snapped * 10000.0) / 10000.0;
            pendingValues.put(this.specValue, snapped);
            updateMessage();
        }
    }

    private class TimeSlider extends AbstractSliderButton {
        private final ModConfigSpec.DoubleValue specValue;
        private final double minSeconds;
        private final double maxSeconds;

        TimeSlider(ModConfigSpec.DoubleValue specValue, double minSeconds, double maxSeconds) {
            super(0, 0, CONTROL_WIDTH, 20, Component.empty(), 0.0);
            this.specValue = specValue;
            this.minSeconds = minSeconds;
            this.maxSeconds = maxSeconds;
            syncFromDraft();
        }

        void syncFromDraft() {
            double val = Mth.clamp(getDouble(this.specValue), this.minSeconds, this.maxSeconds);
            this.value = this.maxSeconds > this.minSeconds
                    ? Mth.clamp((val - this.minSeconds) / (this.maxSeconds - this.minSeconds), 0.0, 1.0)
                    : 0.0;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(formatTime(getDouble(this.specValue))));
        }

        @Override
        protected void applyValue() {
            if (DodgeConfigScreen.this.showTimeInTicks) {
                int minTicks = Config.secondsToTicks(this.minSeconds);
                int maxTicks = Config.secondsToTicks(this.maxSeconds);
                int ticks = Math.clamp((int) Math.round(minTicks + this.value * (maxTicks - minTicks)), minTicks, maxTicks);
                pendingValues.put(this.specValue, ticks / 20.0);
            } else {
                double raw = this.minSeconds + this.value * (this.maxSeconds - this.minSeconds);
                long steps = Math.round((raw - this.minSeconds) / 0.05);
                double snapped = Mth.clamp(this.minSeconds + steps * 0.05, this.minSeconds, this.maxSeconds);
                snapped = Math.round(snapped * 100.0) / 100.0;
                pendingValues.put(this.specValue, snapped);
            }
            updateMessage();
        }
    }
}