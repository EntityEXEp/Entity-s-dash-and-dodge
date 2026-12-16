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
import net.minecraft.util.Mth;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

public class DodgeConfigScreen extends Screen {
    private static final String CONFIG_KEY_PREFIX = "entitys_dodge.configuration.";
    private static final int HEADER_HEIGHT = 56;
    private static final int FOOTER_HEIGHT = 36;
    private static final int ITEM_HEIGHT = 25;
    private static final int ROW_WIDTH = 356;
    private static final int CONTROL_WIDTH = 130;
    private static final int RESET_WIDTH = 20;

    private final Screen parent;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, HEADER_HEIGHT, FOOTER_HEIGHT);
    private final Map<ModConfigSpec.ConfigValue<?>, Object> pendingValues = new LinkedHashMap<>();
    private final List<EntrySpec> gameplaySpecs = createGameplaySpecs();
    private final List<EntrySpec> hudSpecs = createHudSpecs();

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
        super(Component.translatable(CONFIG_KEY_PREFIX + "title"));
        this.parent = parent;
        this.showTimeInTicks = ClientConfig.SHOW_TIME_IN_TICKS.getAsBoolean();
        loadCurrentValues();
    }

    private void loadCurrentValues() {
        pendingValues.clear();
        loadSpecs(gameplaySpecs);
        loadSpecs(hudSpecs);
    }

    private void loadSpecs(List<EntrySpec> specs) {
        for (EntrySpec spec : specs) {
            if (spec instanceof OptionSpec optionSpec) {
                pendingValues.put(optionSpec.configValue(), optionSpec.configValue().get());
            }
        }
    }

    private static List<EntrySpec> createGameplaySpecs() {
        return List.of(
                new SectionSpec(CONFIG_KEY_PREFIX + "dodge"),
                new DoubleSpec("dodgePower", Config.DODGE_POWER, 0.2, 3.0, 0.05),
                new DoubleSpec("rollForwardMultiplier", Config.ROLL_FORWARD_MULTIPLIER, 0.5, 2.0, 0.05),
                new DoubleSpec("dodgeUpwardLift", Config.DODGE_UPWARD_LIFT, 0.0, 1.0, 0.02),
                new TimeSpec("cooldownSeconds", Config.COOLDOWN_SECONDS, 0.05, 10.0),
                new BoolSpec("allowInAir", Config.ALLOW_IN_AIR),
                new DoubleSpec("airDodgeMultiplier", Config.AIR_DODGE_MULTIPLIER, 0.1, 2.0, 0.05),
                new BoolSpec("allowInWater", Config.ALLOW_IN_WATER),
                new DoubleSpec("waterDodgeMultiplier", Config.WATER_DODGE_MULTIPLIER, 0.1, 2.0, 0.05),
                new BoolSpec("backstepWhenStill", Config.BACKSTEP_WHEN_STILL),
                new BoolSpec("allowWhileUsingItem", Config.ALLOW_WHILE_USING_ITEM),

                new SectionSpec(CONFIG_KEY_PREFIX + "stamina"),
                new IntSpec("maxStaminaCharges", Config.MAX_STAMINA_CHARGES, 1, 10),
                new TimeSpec("staminaRegenSeconds", Config.STAMINA_REGEN_SECONDS, 0.25, 15.0),
                new TimeSpec("staminaRegenDelaySeconds", Config.STAMINA_REGEN_DELAY_SECONDS, 0.0, 5.0),
                new TimeSpec("exhaustedRegenDelaySeconds", Config.EXHAUSTED_REGEN_DELAY_SECONDS, 0.0, 10.0),
                new BoolSpec("resetRegenOnDodge", Config.RESET_REGEN_ON_DODGE),
                new BoolSpec("infiniteStaminaInCreative", Config.INFINITE_STAMINA_IN_CREATIVE),

                new SectionSpec(CONFIG_KEY_PREFIX + "survival"),
                new BoolSpec("enableHungerPenalty", Config.ENABLE_HUNGER_PENALTY),
                new IntSpec("weakDodgeHungerThreshold", Config.WEAK_DODGE_HUNGER_THRESHOLD, 0, 20),
                new DoubleSpec("weakDodgeMultiplier", Config.WEAK_DODGE_MULTIPLIER, 0.1, 1.0, 0.05),
                new DoubleSpec("weakDodgeRegenMultiplier", Config.WEAK_DODGE_REGEN_MULTIPLIER, 1.0, 4.0, 0.05),
                new IntSpec("blockDodgeHungerThreshold", Config.BLOCK_DODGE_HUNGER_THRESHOLD, 0, 20),
                new BoolSpec("enableArmorWeight", Config.ENABLE_ARMOR_WEIGHT),
                new DoubleSpec("armorPowerPenaltyMax", Config.ARMOR_POWER_PENALTY_MAX, 0.0, 0.75, 0.01),
                new DoubleSpec("armorRegenPenaltyMax", Config.ARMOR_REGEN_PENALTY_MAX, 0.0, 2.0, 0.05),

                new SectionSpec(CONFIG_KEY_PREFIX + "perfect_dodge"),
                new TimeSpec("iFrameSeconds", Config.IFRAME_SECONDS, 0.0, 2.0),
                new BoolSpec("enablePerfectDodge", Config.ENABLE_PERFECT_DODGE),
                new IntSpec("perfectDodgeStaminaRefund", Config.PERFECT_DODGE_STAMINA_REFUND, 0, 10),
                new TimeSpec("perfectDodgeSpeedSeconds", Config.PERFECT_DODGE_SPEED_SECONDS, 0.0, 10.0)
        );
    }

    private static List<EntrySpec> createHudSpecs() {
        return List.of(
                new SectionSpec(CONFIG_KEY_PREFIX + "hud"),
                new BoolSpec("showStaminaHud", ClientConfig.SHOW_STAMINA_HUD),
                new BoolSpec("hideHudWhenFull", ClientConfig.HIDE_HUD_WHEN_FULL),
                new BoolSpec("deniedFeedbackSound", ClientConfig.DENIED_FEEDBACK_SOUND),
                new EnumSpec<>("hudPosition", ClientConfig.HUD_POSITION, ClientConfig.HudPosition.values()),
                new TextSpec("textureName", ClientConfig.TEXTURE_NAME, 64, false),
                new BoolSpec("tintTexture", ClientConfig.TINT_TEXTURE),
                new EnumSpec<>("arrowTheme", ClientConfig.ARROW_THEME, ClientConfig.ArrowTheme.values()),
                new TextSpec("customColorHex", ClientConfig.CUSTOM_COLOR_HEX, 7, true),
                new IntSpec("arrowSize", ClientConfig.ARROW_SIZE, 0, 32),
                new IntSpec("arrowSpacing", ClientConfig.ARROW_SPACING, -8, 16),
                new DoubleSpec("hudOpacity", ClientConfig.HUD_OPACITY, 0.2, 1.0, 0.05),
                new IntSpec("hudOffsetX", ClientConfig.HUD_OFFSET_X, -300, 300),
                new IntSpec("hudOffsetY", ClientConfig.HUD_OFFSET_Y, -300, 300),

                new SectionSpec(CONFIG_KEY_PREFIX + "camera"),
                new EnumSpec<>("cameraMode", ClientConfig.CAMERA_MODE, ClientConfig.CameraMode.values()),
                new BoolSpec("cameraFirstPersonOnly", ClientConfig.CAMERA_FIRST_PERSON_ONLY)
        );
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
        List<EntrySpec> targets = this.activeTab == Tab.GAMEPLAY ? gameplaySpecs : hudSpecs;
        for (EntrySpec spec : targets) {
            if (spec instanceof OptionSpec optionSpec) {
                resetToDefault(optionSpec.configValue(), pendingValues);
            }
        }
        rebuildEntries(true);
    }

    private void saveAndClose() {
        ClientConfig.SHOW_TIME_IN_TICKS.set(this.showTimeInTicks);
        saveSpecs(hudSpecs);
        ClientConfig.SPEC.save();

        if (isGameplayEditable()) {
            saveSpecs(gameplaySpecs);
            Config.SPEC.save();

            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null && !server.isStopped()) {
                server.execute(() -> DodgeEvents.syncAllPlayers(server));
            }
        }

        onClose();
    }

    private void saveSpecs(List<EntrySpec> specs) {
        for (EntrySpec spec : specs) {
            if (spec instanceof OptionSpec optionSpec) {
                ModConfigSpec.ConfigValue<?> value = optionSpec.configValue();
                setConfigValue(value, pendingValues.get(value));
            }
        }
    }

    private void rebuildEntries(boolean preserveScroll) {
        if (this.list == null) {
            return;
        }
        double previousScroll = preserveScroll ? this.list.getScrollAmount() : 0.0;
        this.list.clearAll();

        if (this.activeTab == Tab.GAMEPLAY) {
            boolean editable = isGameplayEditable();
            if (!editable) {
                this.list.addItem(new SectionEntry(
                        Component.translatable("entitys_dodge.config_screen.multiplayer_notice").withStyle(ChatFormatting.GOLD)
                ));
            }
            buildEntries(gameplaySpecs, editable);
        } else {
            buildEntries(hudSpecs, true);
        }

        this.list.setScrollAmount(preserveScroll ? previousScroll : 0.0);
    }

    private void buildEntries(List<EntrySpec> specs, boolean editable) {
        for (EntrySpec spec : specs) {
            switch (spec) {
                case SectionSpec(String translationKey) -> this.list.addItem(new SectionEntry(
                        Component.translatable(translationKey).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
                ));
                case BoolSpec b -> addBooleanOption(b, editable);
                case EnumSpec<?> e -> addEnumOption(e, editable);
                case IntSpec i -> addIntOption(i, editable);
                case DoubleSpec d -> addDoubleOption(d, editable);
                case TimeSpec t -> addTimeOption(t, editable);
                case TextSpec tx -> addTextOption(tx, editable);
            }
        }
    }

    private void addBooleanOption(BoolSpec spec, boolean editable) {
        Component label = Component.translatable(CONFIG_KEY_PREFIX + spec.key());
        boolean current = getBoolean(spec.configValue());
        String defText = formatDefaultText(spec);

        CycleButton<Boolean> button = CycleButton.onOffBuilder(current)
                .displayOnlyValue()
                .create(0, 0, CONTROL_WIDTH, 20, label, (btn, value) -> pendingValues.put(spec.configValue(), value));
        button.active = editable;

        this.list.addItem(new OptionEntry(
                label,
                buildTooltip(spec.configValue(), defText),
                defText,
                button,
                spec.configValue(),
                editable,
                () -> button.setValue(getBoolean(spec.configValue()))
        ));
    }

    private <E extends Enum<E>> void addEnumOption(EnumSpec<E> spec, boolean editable) {
        Component label = Component.translatable(CONFIG_KEY_PREFIX + spec.key());
        E current = getEnum(spec.configValue(), spec.values());
        String defText = formatDefaultText(spec);

        CycleButton<E> button = CycleButton.<E>builder(DodgeConfigScreen::formatEnumComponent)
                .withValues(spec.values())
                .withInitialValue(current)
                .displayOnlyValue()
                .create(0, 0, CONTROL_WIDTH, 20, label, (btn, value) -> pendingValues.put(spec.configValue(), value));
        button.active = editable;

        this.list.addItem(new OptionEntry(
                label,
                buildTooltip(spec.configValue(), defText),
                defText,
                button,
                spec.configValue(),
                editable,
                () -> button.setValue(getEnum(spec.configValue(), spec.values()))
        ));
    }

    private void addIntOption(IntSpec spec, boolean editable) {
        Component label = Component.translatable(CONFIG_KEY_PREFIX + spec.key());
        String defText = formatDefaultText(spec);

        IntSlider slider = new IntSlider(spec.configValue(), spec.min(), spec.max());
        slider.active = editable;

        this.list.addItem(new OptionEntry(
                label,
                buildTooltip(spec.configValue(), defText),
                defText,
                slider,
                spec.configValue(),
                editable,
                slider::syncFromDraft
        ));
    }

    private void addDoubleOption(DoubleSpec spec, boolean editable) {
        Component label = Component.translatable(CONFIG_KEY_PREFIX + spec.key());
        String defText = formatDefaultText(spec);

        DoubleSlider slider = new DoubleSlider(spec.configValue(), spec.min(), spec.max(), spec.step());
        slider.active = editable;

        this.list.addItem(new OptionEntry(
                label,
                buildTooltip(spec.configValue(), defText),
                defText,
                slider,
                spec.configValue(),
                editable,
                slider::syncFromDraft
        ));
    }

    private void addTimeOption(TimeSpec spec, boolean editable) {
        Component label = Component.translatable(CONFIG_KEY_PREFIX + spec.key());
        String defText = formatDefaultText(spec);

        TimeSlider slider = new TimeSlider(spec.configValue(), spec.minSeconds(), spec.maxSeconds());
        slider.active = editable;

        this.list.addItem(new OptionEntry(
                label,
                buildTooltip(spec.configValue(), defText),
                defText,
                slider,
                spec.configValue(),
                editable,
                slider::syncFromDraft
        ));
    }

    private void addTextOption(TextSpec spec, boolean editable) {
        Component label = Component.translatable(CONFIG_KEY_PREFIX + spec.key());
        String current = getString(spec.configValue());
        String defText = formatDefaultText(spec);

        EditBox box = new EditBox(this.font, 0, 0, CONTROL_WIDTH, 20, label);
        box.setMaxLength(spec.maxLength());
        box.setValue(current);
        box.setEditable(editable);
        box.setResponder(text -> {
            if (spec.hexValidation()) {
                boolean valid = ClientConfig.isValidHex(text);
                box.setTextColor(valid ? 0xE0E0E0 : 0xFF5555);
                if (valid) {
                    pendingValues.put(spec.configValue(), text);
                }
            } else {
                pendingValues.put(spec.configValue(), text.trim());
            }
        });

        this.list.addItem(new OptionEntry(
                label,
                buildTooltip(spec.configValue(), defText),
                defText,
                box,
                spec.configValue(),
                editable,
                () -> {
                    String val = getString(spec.configValue());
                    if (!box.getValue().equals(val)) {
                        box.setValue(val);
                    }
                    if (spec.hexValidation()) {
                        box.setTextColor(0xE0E0E0);
                    }
                }
        ));
    }

    private String formatDefaultText(OptionSpec spec) {
        return switch (spec) {
            case BoolSpec b -> formatBoolean(Boolean.TRUE.equals(b.configValue().getDefault()));
            case EnumSpec<?> e -> formatEnumComponent(e.configValue().getDefault()).getString();
            case IntSpec i -> Integer.toString(i.configValue().getDefault());
            case DoubleSpec d -> formatDouble(d.configValue().getDefault());
            case TimeSpec t -> formatTime(t.configValue().getDefault());
            case TextSpec tx -> Objects.toString(tx.configValue().getDefault(), "");
        };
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
        return val instanceof Boolean b ? b : configValue.getAsBoolean();
    }

    private double getDouble(ModConfigSpec.DoubleValue configValue) {
        Object val = pendingValues.get(configValue);
        return val instanceof Number n ? n.doubleValue() : configValue.get();
    }

    private String getString(ModConfigSpec.ConfigValue<String> configValue) {
        Object val = pendingValues.get(configValue);
        return val instanceof String s ? s : configValue.get();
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

    private static void resetToDefault(
            ModConfigSpec.ConfigValue<?> configValue,
            Map<ModConfigSpec.ConfigValue<?>, Object> draft
    ) {
        draft.put(configValue, configValue.getDefault());
    }

    private enum Tab {
        GAMEPLAY,
        HUD
    }

    private sealed interface EntrySpec permits SectionSpec, OptionSpec {
    }

    private sealed interface OptionSpec extends EntrySpec permits BoolSpec, EnumSpec, IntSpec, DoubleSpec, TimeSpec, TextSpec {
        ModConfigSpec.ConfigValue<?> configValue();
    }

    private record SectionSpec(String translationKey) implements EntrySpec {
    }

    private record BoolSpec(String key, ModConfigSpec.BooleanValue configValue) implements OptionSpec {
    }

    private record EnumSpec<E extends Enum<E>>(
            String key,
            ModConfigSpec.EnumValue<E> configValue,
            E[] values
    ) implements OptionSpec {
    }

    private record IntSpec(String key, ModConfigSpec.IntValue configValue, int min, int max) implements OptionSpec {
    }

    private record DoubleSpec(
            String key,
            ModConfigSpec.DoubleValue configValue,
            double min,
            double max,
            double step
    ) implements OptionSpec {
    }

    private record TimeSpec(
            String key,
            ModConfigSpec.DoubleValue configValue,
            double minSeconds,
            double maxSeconds
    ) implements OptionSpec {
    }

    private record TextSpec(
            String key,
            ModConfigSpec.ConfigValue<String> configValue,
            int maxLength,
            boolean hexValidation
    ) implements OptionSpec {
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
        private final Tooltip controlTooltip;
        private final Tooltip resetTooltip;
        private final AbstractWidget control;
        private final Button resetButton;
        private final ModConfigSpec.ConfigValue<?> configValue;
        private final boolean editable;
        private final List<AbstractWidget> widgets = new ArrayList<>(2);

        OptionEntry(
                Component label,
                Component tooltip,
                String defaultText,
                AbstractWidget control,
                ModConfigSpec.ConfigValue<?> configValue,
                boolean editable,
                Runnable onResetUi
        ) {
            this.label = label;
            this.tooltip = tooltip;
            this.controlTooltip = Tooltip.create(tooltip);
            this.resetTooltip = Tooltip.create(Component.translatable(
                    "entitys_dodge.config_screen.reset_tooltip",
                    defaultText
            ));
            this.control = control;
            this.configValue = configValue;
            this.editable = editable;

            this.resetButton = Button.builder(Component.literal("R"), btn -> {
                        resetToDefault(configValue, pendingValues);
                        onResetUi.run();
                    })
                    .bounds(0, 0, RESET_WIDTH, 20)
                    .build();

            this.widgets.add(control);
            this.widgets.add(this.resetButton);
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

            boolean rowHovered = hovering
                    && DodgeConfigScreen.this.list != null
                    && DodgeConfigScreen.this.list.isMouseOver(mouseX, mouseY);

            if (rowHovered && mouseX >= left && mouseX <= left + labelWidth) {
                DodgeConfigScreen.this.setTooltipForNextRenderPass(this.tooltip);
            }

            int controlX = left + width - (CONTROL_WIDTH + RESET_WIDTH + 4);
            int widgetY = top + (height - 20) / 2;
            this.control.setX(controlX);
            this.control.setY(widgetY);
            this.control.setWidth(CONTROL_WIDTH);
            this.control.setTooltip(rowHovered ? this.controlTooltip : null);
            this.control.render(graphics, mouseX, mouseY, partialTick);

            this.resetButton.setX(left + width - RESET_WIDTH);
            this.resetButton.setY(widgetY);
            this.resetButton.active = this.editable && !Objects.equals(pendingValues.get(this.configValue), this.configValue.getDefault());
            this.resetButton.setTooltip(rowHovered ? this.resetTooltip : null);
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

        private int readDraftInt() {
            Object val = pendingValues.get(this.specValue);
            return val instanceof Number n ? n.intValue() : this.specValue.get();
        }

        void syncFromDraft() {
            int val = Math.clamp(readDraftInt(), this.min, this.max);
            this.value = this.max > this.min ? Mth.clamp((val - this.min) / (double) (this.max - this.min), 0.0, 1.0) : 0.0;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(Integer.toString(readDraftInt())));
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