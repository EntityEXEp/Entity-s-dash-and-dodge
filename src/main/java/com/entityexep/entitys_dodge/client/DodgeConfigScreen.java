package com.entityexep.entitys_dodge.client;

import com.entityexep.entitys_dodge.Config;
import com.entityexep.entitys_dodge.DodgeEvents;
import com.entityexep.entitys_dodge.EntitysDodge;
import com.entityexep.entitys_dodge.ServerWorldConfig;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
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
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import org.lwjgl.glfw.GLFW;

public class DodgeConfigScreen extends Screen {
    private static final String CONFIG_KEY_PREFIX = EntitysDodge.MODID + ".configuration.";
    private static final String SCREEN_KEY_PREFIX = EntitysDodge.MODID + ".config_screen.";

    private static final int HEADER_HEIGHT = 56;
    private static final int FOOTER_HEIGHT = 44;
    private static final int ITEM_HEIGHT = 25;
    private static final int MAX_ROW_WIDTH = 356;
    private static final int MAX_CONTROL_WIDTH = 130;
    private static final int RESET_WIDTH = 20;
    private static final int SWATCH_SIZE = 16;
    private static final int SWATCH_RESERVE = SWATCH_SIZE + 4;

    private static final List<GameplaySection> GAMEPLAY_SECTIONS = createGameplaySections();

    private final Screen parent;
    private final HeaderAndFooterLayout layout = new HeaderAndFooterLayout(this, HEADER_HEIGHT, FOOTER_HEIGHT);
    private final Map<ModConfigSpec.ConfigValue<?>, Object> pendingCommonValues = new LinkedHashMap<>();
    private final Map<ModConfigSpec.ConfigValue<?>, Object> pendingWorldValues = new LinkedHashMap<>();
    private final Map<ModConfigSpec.ConfigValue<?>, Object> pendingClientValues = new LinkedHashMap<>();

    private Tab activeTab = Tab.GAMEPLAY;
    private boolean showTimeInTicks;
    private boolean pendingWorldOverride;
    private boolean worldDraftInitialized;
    private boolean hasInvalidHex;
    private String customHexDraft = "#38BDF8";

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
        pendingCommonValues.clear();
        pendingWorldValues.clear();
        pendingClientValues.clear();

        boolean editable = isGameplayEditable();
        boolean worldContext = hasWorldOverrideContext();
        this.pendingWorldOverride = worldContext && ServerWorldConfig.isOverrideEnabled();
        this.worldDraftInitialized = this.pendingWorldOverride;

        Config.Snapshot remoteSnapshot = ClientStaminaData.getServerConfig();
        for (GameplaySection section : GAMEPLAY_SECTIONS) {
            for (GameplayField field : section.fields()) {
                Object commonVal = editable
                        ? field.commonValue().get()
                        : field.snapshotGetter().apply(remoteSnapshot);
                pendingCommonValues.put(field.commonValue(), commonVal);

                Object worldVal = worldContext && ServerWorldConfig.SPEC.isLoaded()
                        ? field.worldValue().get()
                        : commonVal;
                pendingWorldValues.put(field.worldValue(), worldVal);
            }
        }

        for (ModConfigSpec.ConfigValue<?> val : getClientConfigValues()) {
            pendingClientValues.put(val, val.get());
        }
        this.customHexDraft = readString(this.pendingClientValues, ClientConfig.CUSTOM_COLOR_HEX);
        this.hasInvalidHex = false;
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
                Button.builder(Component.translatable(SCREEN_KEY_PREFIX + "tab.gameplay"), btn -> switchTab(Tab.GAMEPLAY))
                        .bounds(0, 0, 118, 20)
                        .build()
        );
        this.hudTabButton = this.addRenderableWidget(
                Button.builder(Component.translatable(SCREEN_KEY_PREFIX + "tab.hud"), btn -> switchTab(Tab.HUD))
                        .bounds(0, 0, 104, 20)
                        .build()
        );
        this.unitToggleButton = this.addRenderableWidget(
                Button.builder(getUnitsButtonLabel(), btn -> toggleTimeUnits())
                        .bounds(0, 0, 96, 20)
                        .tooltip(Tooltip.create(Component.translatable(SCREEN_KEY_PREFIX + "units.tooltip")))
                        .build()
        );

        this.resetTabButton = this.addRenderableWidget(
                Button.builder(Component.translatable(SCREEN_KEY_PREFIX + "reset_tab"), btn -> resetActiveTab())
                        .bounds(0, 0, 96, 20)
                        .build()
        );
        this.cancelButton = this.addRenderableWidget(
                Button.builder(Component.translatable(SCREEN_KEY_PREFIX + "cancel"), btn -> onClose())
                        .bounds(0, 0, 96, 20)
                        .build()
        );
        this.doneButton = this.addRenderableWidget(
                Button.builder(Component.translatable(SCREEN_KEY_PREFIX + "save_done"), btn -> saveAndClose())
                        .bounds(0, 0, 106, 20)
                        .build()
        );

        updateHeaderState();
        updateDoneButtonState();
        rebuildEntries(false);
        repositionElements();
    }

    @Override
    protected void repositionElements() {
        this.layout.arrangeElements();
        if (this.list != null) {
            this.list.updateSize(this.width, this.layout);
        }

        layoutThreeButtonRow(26, 6, new int[]{118, 104, 96},
                this.gameplayTabButton, this.hudTabButton, this.unitToggleButton);
        layoutThreeButtonRow(this.height - 28, 8, new int[]{96, 96, 106},
                this.resetTabButton, this.cancelButton, this.doneButton);
    }

    private void layoutThreeButtonRow(int y, int gap, int[] preferredWidths, Button b1, Button b2, Button b3) {
        if (b1 == null || b2 == null || b3 == null) {
            return;
        }
        int preferredSum = preferredWidths[0] + preferredWidths[1] + preferredWidths[2];
        int availableForButtons = Math.max(150, this.width - 16 - gap * 2);
        int w1 = preferredWidths[0];
        int w2 = preferredWidths[1];
        int w3 = preferredWidths[2];
        if (preferredSum > availableForButtons) {
            double scale = availableForButtons / (double) preferredSum;
            w1 = Math.max(48, (int) Math.floor(preferredWidths[0] * scale));
            w2 = Math.max(48, (int) Math.floor(preferredWidths[1] * scale));
            w3 = Math.max(48, availableForButtons - w1 - w2);
        }
        int totalWidth = w1 + w2 + w3 + gap * 2;
        int startX = (this.width - totalWidth) / 2;

        b1.setX(startX);
        b1.setY(y);
        b1.setWidth(w1);

        b2.setX(startX + w1 + gap);
        b2.setY(y);
        b2.setWidth(w2);

        b3.setX(startX + w1 + w2 + gap * 2);
        b3.setY(y);
        b3.setWidth(w3);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(this.font, this.title, this.width / 2, 9, 0xFFFFFF);
        if (this.hasInvalidHex) {
            Component warning = Component.translatable(SCREEN_KEY_PREFIX + "invalid_hex").withStyle(ChatFormatting.RED);
            graphics.drawCenteredString(this.font, warning, this.width / 2, this.height - 41, 0xFFFFFF);
        }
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

    private void updateDoneButtonState() {
        if (this.doneButton != null) {
            this.doneButton.active = !this.hasInvalidHex;
        }
    }

    private Component getUnitsButtonLabel() {
        return Component.translatable(this.showTimeInTicks
                ? SCREEN_KEY_PREFIX + "units.ticks"
                : SCREEN_KEY_PREFIX + "units.seconds");
    }

    private boolean isGameplayEditable() {
        Minecraft mc = this.minecraft != null ? this.minecraft : Minecraft.getInstance();
        return mc.level == null || ServerLifecycleHooks.getCurrentServer() != null;
    }

    private boolean hasWorldOverrideContext() {
        Minecraft mc = this.minecraft != null ? this.minecraft : Minecraft.getInstance();
        return mc.level != null
                && ServerLifecycleHooks.getCurrentServer() != null
                && ServerWorldConfig.SPEC.isLoaded();
    }

    private Map<ModConfigSpec.ConfigValue<?>, Object> activeGameplayDraft() {
        return (hasWorldOverrideContext() && this.pendingWorldOverride)
                ? this.pendingWorldValues
                : this.pendingCommonValues;
    }

    private ModConfigSpec.ConfigValue<?> activeGameplaySpecValue(GameplayField field) {
        return (hasWorldOverrideContext() && this.pendingWorldOverride)
                ? field.worldValue()
                : field.commonValue();
    }

    private void toggleWorldOverride(boolean enabled) {
        if (this.pendingWorldOverride == enabled) {
            return;
        }
        if (enabled && !this.worldDraftInitialized) {
            for (GameplaySection section : GAMEPLAY_SECTIONS) {
                for (GameplayField field : section.fields()) {
                    Object commonVal = this.pendingCommonValues.get(field.commonValue());
                    if (commonVal != null) {
                        this.pendingWorldValues.put(field.worldValue(), commonVal);
                    }
                }
            }
            this.worldDraftInitialized = true;
        }
        this.pendingWorldOverride = enabled;
        rebuildEntries(true);
    }

    private void resetActiveTab() {
        if (this.activeTab == Tab.GAMEPLAY) {
            if (!isGameplayEditable()) {
                return;
            }
            Map<ModConfigSpec.ConfigValue<?>, Object> draft = activeGameplayDraft();
            for (GameplaySection section : GAMEPLAY_SECTIONS) {
                for (GameplayField field : section.fields()) {
                    ModConfigSpec.ConfigValue<?> target = activeGameplaySpecValue(field);
                    draft.put(target, target.getDefault());
                }
            }
        } else {
            for (ModConfigSpec.ConfigValue<?> val : getClientConfigValues()) {
                this.pendingClientValues.put(val, val.getDefault());
            }
            this.customHexDraft = readString(this.pendingClientValues, ClientConfig.CUSTOM_COLOR_HEX);
            this.hasInvalidHex = false;
        }
        rebuildEntries(true);
    }

    private void saveAndClose() {
        if (this.hasInvalidHex) {
            return;
        }

        ClientConfig.SHOW_TIME_IN_TICKS.set(this.showTimeInTicks);
        for (ModConfigSpec.ConfigValue<?> val : getClientConfigValues()) {
            applyConfigValue(val, this.pendingClientValues.get(val));
        }
        ClientConfig.SPEC.save();

        if (isGameplayEditable()) {
            saveGameplayConfigs();
        }

        onClose();
    }

    private void saveGameplayConfigs() {
        if (!hasWorldOverrideContext()) {
            saveCommonFields(this.pendingCommonValues);
            return;
        }

        boolean worldOverride = this.pendingWorldOverride;
        Map<ModConfigSpec.ConfigValue<?>, Object> commonCopy = new LinkedHashMap<>(this.pendingCommonValues);
        Map<ModConfigSpec.ConfigValue<?>, Object> worldCopy = new LinkedHashMap<>(this.pendingWorldValues);

        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || server.isStopped()) {
            return;
        }
        // Apply and persist on the integrated server thread to avoid torn reads across fields
        server.execute(() -> {
            boolean overrideChanged = ServerWorldConfig.OVERRIDE_COMMON_CONFIG.getAsBoolean() != worldOverride;
            if (overrideChanged) {
                ServerWorldConfig.OVERRIDE_COMMON_CONFIG.set(worldOverride);
            }
            if (worldOverride) {
                saveWorldFields(worldCopy);
                ServerWorldConfig.SPEC.save();
            } else {
                saveCommonFields(commonCopy);
                if (overrideChanged) {
                    ServerWorldConfig.SPEC.save();
                }
            }
            syncPlayersOnServerThread(server);
        });
    }

    private static void saveWorldFields(Map<ModConfigSpec.ConfigValue<?>, Object> worldValues) {
        for (GameplaySection section : GAMEPLAY_SECTIONS) {
            for (GameplayField field : section.fields()) {
                applyConfigValue(field.worldValue(), worldValues.get(field.worldValue()));
            }
        }
    }

    private static void saveCommonFields(Map<ModConfigSpec.ConfigValue<?>, Object> commonValues) {
        for (GameplaySection section : GAMEPLAY_SECTIONS) {
            for (GameplayField field : section.fields()) {
                applyConfigValue(field.commonValue(), commonValues.get(field.commonValue()));
            }
        }
        Config.SPEC.save();
    }

    private static void syncPlayersOnServerThread(MinecraftServer server) {
        if (server.isStopped()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            DodgeEvents.syncServerConfig(player);
            DodgeEvents.syncStamina(player);
        }
    }

    private void rebuildEntries(boolean preserveScroll) {
        if (this.list == null) {
            return;
        }
        double previousScroll = preserveScroll ? this.list.getScrollAmount() : 0.0;
        // Preserve user HEX draft across rebuilds (tab switch, resize, unit toggle) and re-validate
        recomputeHexValidity();
        this.list.clearAll();

        if (this.activeTab == Tab.GAMEPLAY) {
            buildGameplayEntries();
        } else {
            buildHudEntries();
        }

        updateDoneButtonState();
        this.list.setScrollAmount(preserveScroll ? previousScroll : 0.0);
    }

    private void buildGameplayEntries() {
        boolean editable = isGameplayEditable();
        if (!editable) {
            String noticeKey = ClientStaminaData.isWorldOverrideActive()
                    ? SCREEN_KEY_PREFIX + "multiplayer_world_notice"
                    : SCREEN_KEY_PREFIX + "multiplayer_notice";
            this.list.addItem(new SectionEntry(
                    Component.translatable(noticeKey).withStyle(ChatFormatting.GOLD)
            ));
        } else if (hasWorldOverrideContext()) {
            addWorldOverrideToggle();
        }

        Map<ModConfigSpec.ConfigValue<?>, Object> draft = activeGameplayDraft();
        for (GameplaySection section : GAMEPLAY_SECTIONS) {
            this.list.addItem(new SectionEntry(
                    Component.translatable(CONFIG_KEY_PREFIX + section.key())
                            .withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
            ));
            for (GameplayField field : section.fields()) {
                addGameplayFieldEntry(field, activeGameplaySpecValue(field), draft, editable);
            }
        }
    }

    private void addWorldOverrideToggle() {
        Component label = Component.translatable(SCREEN_KEY_PREFIX + "world_override.label");
        Component tooltip = Component.translatable(SCREEN_KEY_PREFIX + "world_override.tooltip");

        CycleButton<Boolean> button = CycleButton.onOffBuilder(this.pendingWorldOverride)
                .displayOnlyValue()
                .create(0, 0, MAX_CONTROL_WIDTH, 20, label, (btn, value) -> toggleWorldOverride(value));

        this.list.addItem(new OptionEntry(
                new OptionDescriptor(
                        label,
                        tooltip,
                        button,
                        ServerWorldConfig.OVERRIDE_COMMON_CONFIG,
                        formatBooleanComponent(false).getString(),
                        true,
                        false,
                        () -> toggleWorldOverride(false)
                ),
                () -> this.pendingWorldOverride
        ));
    }

    private void addGameplayFieldEntry(
            GameplayField field,
            ModConfigSpec.ConfigValue<?> specValue,
            Map<ModConfigSpec.ConfigValue<?>, Object> draft,
            boolean editable
    ) {
        switch (field.kind()) {
            case BOOLEAN -> addBooleanOption(field.key(), specValue, draft, editable);
            case INT -> addIntOption(field.key(), specValue, draft, editable);
            case DOUBLE -> addDoubleOption(field.key(), specValue, field.step(), draft, editable);
            case TIME -> addTimeOption(field.key(), specValue, draft, editable);
        }
    }

    private void buildHudEntries() {
        this.list.addItem(new SectionEntry(
                Component.translatable(CONFIG_KEY_PREFIX + "hud").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
        ));
        addBooleanOption("showStaminaHud", ClientConfig.SHOW_STAMINA_HUD, this.pendingClientValues, true);
        addBooleanOption("hideHudWhenFull", ClientConfig.HIDE_HUD_WHEN_FULL, this.pendingClientValues, true);
        addBooleanOption("showCooldownIndicator", ClientConfig.SHOW_COOLDOWN_INDICATOR, this.pendingClientValues, true);
        addBooleanOption("showPerfectDodgeFlash", ClientConfig.SHOW_PERFECT_DODGE_FLASH, this.pendingClientValues, true);
        addBooleanOption("showEmptyStaminaFlash", ClientConfig.SHOW_EMPTY_STAMINA_FLASH, this.pendingClientValues, true);
        addEnumOption("hudPosition", ClientConfig.HUD_POSITION, ClientConfig.HudPosition.values(), false);
        addTextOption("textureName", ClientConfig.TEXTURE_NAME, 64, false);
        addBooleanOption("tintTexture", ClientConfig.TINT_TEXTURE, this.pendingClientValues, true);
        addEnumOption("arrowTheme", ClientConfig.ARROW_THEME, ClientConfig.ArrowTheme.values(), true);
        addTextOption("customColorHex", ClientConfig.CUSTOM_COLOR_HEX, 7, true);
        addIntOption("arrowSize", ClientConfig.ARROW_SIZE, this.pendingClientValues, true);
        addIntOption("arrowSpacing", ClientConfig.ARROW_SPACING, this.pendingClientValues, true);
        addDoubleOption("hudOpacity", ClientConfig.HUD_OPACITY, 0.05, this.pendingClientValues, true);
        addIntOption("hudOffsetX", ClientConfig.HUD_OFFSET_X, this.pendingClientValues, true);
        addIntOption("hudOffsetY", ClientConfig.HUD_OFFSET_Y, this.pendingClientValues, true);

        this.list.addItem(new SectionEntry(
                Component.translatable(CONFIG_KEY_PREFIX + "camera").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
        ));
        addEnumOption("cameraMode", ClientConfig.CAMERA_MODE, ClientConfig.CameraMode.values(), false);
        addBooleanOption("cameraFirstPersonOnly", ClientConfig.CAMERA_FIRST_PERSON_ONLY, this.pendingClientValues, true);
        addEnumOption("firstPersonAnim", ClientConfig.FIRST_PERSON_ANIM, ClientConfig.FirstPersonAnim.values(), false);

        this.list.addItem(new SectionEntry(
                Component.translatable(CONFIG_KEY_PREFIX + "controls").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
        ));
        addBooleanOption("enableDoubleTapDodge", ClientConfig.ENABLE_DOUBLE_TAP_DODGE, this.pendingClientValues, true);
        addIntOption("doubleTapWindowTicks", ClientConfig.DOUBLE_TAP_WINDOW_TICKS, this.pendingClientValues, true);
        addIntOption("inputBufferTicks", ClientConfig.INPUT_BUFFER_TICKS, this.pendingClientValues, true);
    }

    private void addBooleanOption(
            String key,
            ModConfigSpec.ConfigValue<?> configValue,
            Map<ModConfigSpec.ConfigValue<?>, Object> draft,
            boolean editable
    ) {
        Component label = Component.translatable(CONFIG_KEY_PREFIX + key);
        boolean current = readBoolean(draft, configValue);
        boolean def = Boolean.TRUE.equals(configValue.getDefault());
        String defText = formatBooleanComponent(def).getString();

        CycleButton<Boolean> button = CycleButton.onOffBuilder(current)
                .displayOnlyValue()
                .create(0, 0, MAX_CONTROL_WIDTH, 20, label, (btn, value) -> draft.put(configValue, value));
        button.active = editable;

        this.list.addItem(new OptionEntry(
                new OptionDescriptor(
                        label,
                        buildTooltip(key, configValue, defText),
                        button,
                        configValue,
                        defText,
                        editable,
                        false,
                        () -> button.setValue(readBoolean(draft, configValue))
                ),
                () -> draft.get(configValue)
        ));
    }

    private <E extends Enum<E>> void addEnumOption(
            String key,
            ModConfigSpec.EnumValue<E> configValue,
            E[] values,
            boolean rebuildOnChange
    ) {
        Component label = Component.translatable(CONFIG_KEY_PREFIX + key);
        E current = readEnum(this.pendingClientValues, configValue, values);
        E def = configValue.getDefault();

        CycleButton<E> button = CycleButton.<E>builder(DodgeConfigScreen::formatEnumComponent)
                .withValues(values)
                .withInitialValue(current)
                .displayOnlyValue()
                .create(0, 0, MAX_CONTROL_WIDTH, 20, label, (btn, value) -> {
                    this.pendingClientValues.put(configValue, value);
                    if (rebuildOnChange) {
                        rebuildEntries(true);
                    }
                });

        String defText = formatEnumComponent(def).getString();
        this.list.addItem(new OptionEntry(
                new OptionDescriptor(
                        label,
                        buildTooltip(key, configValue, defText),
                        button,
                        configValue,
                        defText,
                        true,
                        false,
                        () -> {
                            button.setValue(readEnum(this.pendingClientValues, configValue, values));
                            if (rebuildOnChange) {
                                rebuildEntries(true);
                            }
                        }
                ),
                () -> this.pendingClientValues.get(configValue)
        ));
    }

    private void addIntOption(
            String key,
            ModConfigSpec.ConfigValue<?> configValue,
            Map<ModConfigSpec.ConfigValue<?>, Object> draft,
            boolean editable
    ) {
        Component label = Component.translatable(CONFIG_KEY_PREFIX + key);
        int min = getMinInt(configValue, 0);
        int max = getMaxInt(configValue, 100);
        int def = configValue.getDefault() instanceof Number n ? n.intValue() : min;

        IntSlider slider = new IntSlider(configValue, draft, min, max);
        slider.active = editable;

        this.list.addItem(new OptionEntry(
                new OptionDescriptor(
                        label,
                        buildTooltip(key, configValue, Integer.toString(def)),
                        slider,
                        configValue,
                        Integer.toString(def),
                        editable,
                        false,
                        slider::syncFromDraft
                ),
                () -> draft.get(configValue)
        ));
    }

    private void addDoubleOption(
            String key,
            ModConfigSpec.ConfigValue<?> configValue,
            double step,
            Map<ModConfigSpec.ConfigValue<?>, Object> draft,
            boolean editable
    ) {
        Component label = Component.translatable(CONFIG_KEY_PREFIX + key);
        double min = getMinDouble(configValue, 0.0);
        double max = getMaxDouble(configValue, 10.0);
        double def = configValue.getDefault() instanceof Number n ? n.doubleValue() : min;

        DoubleSlider slider = new DoubleSlider(configValue, draft, min, max, step);
        slider.active = editable;

        String defText = formatDouble(def);
        this.list.addItem(new OptionEntry(
                new OptionDescriptor(
                        label,
                        buildTooltip(key, configValue, defText),
                        slider,
                        configValue,
                        defText,
                        editable,
                        false,
                        slider::syncFromDraft
                ),
                () -> draft.get(configValue)
        ));
    }

    private void addTimeOption(
            String key,
            ModConfigSpec.ConfigValue<?> configValue,
            Map<ModConfigSpec.ConfigValue<?>, Object> draft,
            boolean editable
    ) {
        Component label = Component.translatable(CONFIG_KEY_PREFIX + key);
        double minSeconds = getMinDouble(configValue, 0.0);
        double maxSeconds = getMaxDouble(configValue, 10.0);
        double defSeconds = configValue.getDefault() instanceof Number n ? n.doubleValue() : minSeconds;

        TimeSlider slider = new TimeSlider(configValue, draft, minSeconds, maxSeconds);
        slider.active = editable;

        String defText = formatTime(defSeconds);
        this.list.addItem(new OptionEntry(
                new OptionDescriptor(
                        label,
                        buildTooltip(key, configValue, defText),
                        slider,
                        configValue,
                        defText,
                        editable,
                        false,
                        slider::syncFromDraft
                ),
                () -> draft.get(configValue)
        ));
    }

    private void addTextOption(
            String key,
            ModConfigSpec.ConfigValue<String> configValue,
            int maxLength,
            boolean hexValidation
    ) {
        Component label = Component.translatable(CONFIG_KEY_PREFIX + key);
        String current = readString(this.pendingClientValues, configValue);
        String def = Objects.toString(configValue.getDefault(), "");

        EditBox box = new EditBox(this.font, 0, 0, MAX_CONTROL_WIDTH, 20, label);
        box.setMaxLength(maxLength);
        String displayValue = hexValidation ? this.customHexDraft : current;
        box.setValue(displayValue);
        if (hexValidation) {
            boolean customActive = getPendingArrowTheme() == ClientConfig.ArrowTheme.CUSTOM;
            box.setEditable(customActive);
            box.active = customActive;
            box.setTextColor(ClientConfig.isValidHex(displayValue) ? 0xE0E0E0 : 0xFF5555);
        }
        box.setResponder(text -> handleTextChange(configValue, box, text, hexValidation));

        this.list.addItem(new OptionEntry(
                new OptionDescriptor(
                        label,
                        buildTooltip(key, configValue, def),
                        box,
                        configValue,
                        def,
                        true,
                        hexValidation,
                        () -> resetTextBox(configValue, box, def, hexValidation)
                ),
                () -> this.pendingClientValues.get(configValue)
        ));
    }

    private void handleTextChange(
            ModConfigSpec.ConfigValue<String> configValue,
            EditBox box,
            String text,
            boolean hexValidation
    ) {
        if (!hexValidation) {
            this.pendingClientValues.put(configValue, text.trim());
            return;
        }
        this.customHexDraft = text;
        boolean isCustom = getPendingArrowTheme() == ClientConfig.ArrowTheme.CUSTOM;
        boolean valid = ClientConfig.isValidHex(text);
        box.setTextColor(valid ? 0xE0E0E0 : 0xFF5555);
        this.hasInvalidHex = isCustom && !valid;
        updateDoneButtonState();
        if (valid) {
            this.pendingClientValues.put(configValue, text);
        }
    }

    private void resetTextBox(
            ModConfigSpec.ConfigValue<String> configValue,
            EditBox box,
            String def,
            boolean hexValidation
    ) {
        String val = readString(this.pendingClientValues, configValue);
        if (val.isEmpty()) {
            val = def;
        }
        if (!box.getValue().equals(val)) {
            box.setValue(val);
        }
        if (hexValidation) {
            this.customHexDraft = val;
            box.setTextColor(0xE0E0E0);
            this.hasInvalidHex = false;
            updateDoneButtonState();
        }
    }

    private void recomputeHexValidity() {
        boolean isCustom = getPendingArrowTheme() == ClientConfig.ArrowTheme.CUSTOM;
        this.hasInvalidHex = isCustom && !ClientConfig.isValidHex(this.customHexDraft);
    }

    private static int resolveArrowDelta(int keyCode) {
        if (keyCode == GLFW.GLFW_KEY_LEFT) {
            return -1;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT) {
            return 1;
        }
        return 0;
    }

    private ClientConfig.ArrowTheme getPendingArrowTheme() {
        return readEnum(this.pendingClientValues, ClientConfig.ARROW_THEME, ClientConfig.ArrowTheme.values());
    }

    private Component buildTooltip(String key, ModConfigSpec.ConfigValue<?> configValue, String defaultText) {
        String tooltipKey = CONFIG_KEY_PREFIX + key + ".tooltip";
        Component defLine = Component.translatable(SCREEN_KEY_PREFIX + "default_line", defaultText)
                .withStyle(ChatFormatting.GRAY);

        if (Language.getInstance().has(tooltipKey)) {
            return Component.translatable(tooltipKey).append("\n").append(defLine);
        }
        String comment = configValue.getSpec().getComment();
        if (comment == null || comment.isBlank()) {
            return defLine;
        }
        return Component.literal(comment).append("\n").append(defLine);
    }

    private static boolean valuesEqual(Object a, Object b) {
        if (a instanceof Double da && b instanceof Double db) {
            return Double.compare(da, db) == 0;
        }
        return Objects.equals(a, b);
    }

    private static String readString(Map<ModConfigSpec.ConfigValue<?>, Object> draft, ModConfigSpec.ConfigValue<String> val) {
        Object raw = draft.get(val);
        if (raw instanceof String s) {
            return s;
        }
        return val.get();
    }

    private static boolean readBoolean(Map<ModConfigSpec.ConfigValue<?>, Object> draft, ModConfigSpec.ConfigValue<?> val) {
        Object raw = draft.get(val);
        if (raw instanceof Boolean b) {
            return b;
        }
        return Boolean.TRUE.equals(val.getDefault());
    }

    private static int readInt(Map<ModConfigSpec.ConfigValue<?>, Object> draft, ModConfigSpec.ConfigValue<?> val) {
        Object raw = draft.get(val);
        if (raw instanceof Number n) {
            return n.intValue();
        }
        return val.getDefault() instanceof Number n ? n.intValue() : 0;
    }

    private static double readDouble(Map<ModConfigSpec.ConfigValue<?>, Object> draft, ModConfigSpec.ConfigValue<?> val) {
        Object raw = draft.get(val);
        if (raw instanceof Number n) {
            return n.doubleValue();
        }
        return val.getDefault() instanceof Number n ? n.doubleValue() : 0.0;
    }

    private static <E extends Enum<E>> E readEnum(
            Map<ModConfigSpec.ConfigValue<?>, Object> draft,
            ModConfigSpec.EnumValue<E> val,
            E[] values
    ) {
        Object raw = draft.get(val);
        if (raw != null && values.length > 0 && values[0].getDeclaringClass().isInstance(raw)) {
            return values[0].getDeclaringClass().cast(raw);
        }
        return val.get();
    }

    private static int getMinInt(ModConfigSpec.ConfigValue<?> value, int fallback) {
        ModConfigSpec.Range<?> range = value.getSpec().getRange();
        return range != null && range.getMin() instanceof Number n ? n.intValue() : fallback;
    }

    private static int getMaxInt(ModConfigSpec.ConfigValue<?> value, int fallback) {
        ModConfigSpec.Range<?> range = value.getSpec().getRange();
        return range != null && range.getMax() instanceof Number n ? n.intValue() : fallback;
    }

    private static double getMinDouble(ModConfigSpec.ConfigValue<?> value, double fallback) {
        ModConfigSpec.Range<?> range = value.getSpec().getRange();
        return range != null && range.getMin() instanceof Number n ? n.doubleValue() : fallback;
    }

    private static double getMaxDouble(ModConfigSpec.ConfigValue<?> value, double fallback) {
        ModConfigSpec.Range<?> range = value.getSpec().getRange();
        return range != null && range.getMax() instanceof Number n ? n.doubleValue() : fallback;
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

    private static Component formatBooleanComponent(boolean value) {
        return value ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
    }

    private static Component formatEnumComponent(Enum<?> value) {
        String enumName = value.getClass().getSimpleName().toLowerCase(Locale.ROOT);
        String key = EntitysDodge.MODID + ".enum." + enumName + "." + value.name().toLowerCase(Locale.ROOT);
        return Component.translatable(key);
    }

    private static void applyConfigValue(ModConfigSpec.ConfigValue<?> configValue, Object value) {
        if (value == null) {
            return;
        }
        if (configValue instanceof ModConfigSpec.BooleanValue bv && value instanceof Boolean b) {
            bv.set(b);
            return;
        }
        if (configValue instanceof ModConfigSpec.IntValue iv && value instanceof Number n) {
            iv.set(n.intValue());
            return;
        }
        if (configValue instanceof ModConfigSpec.DoubleValue dv && value instanceof Number n) {
            dv.set(n.doubleValue());
            return;
        }
        applyClientSpecialValue(configValue, value);
    }

    private static void applyClientSpecialValue(ModConfigSpec.ConfigValue<?> configValue, Object value) {
        if (configValue == ClientConfig.HUD_POSITION && value instanceof ClientConfig.HudPosition pos) {
            ClientConfig.HUD_POSITION.set(pos);
        } else if (configValue == ClientConfig.ARROW_THEME && value instanceof ClientConfig.ArrowTheme theme) {
            ClientConfig.ARROW_THEME.set(theme);
        } else if (configValue == ClientConfig.CAMERA_MODE && value instanceof ClientConfig.CameraMode mode) {
            ClientConfig.CAMERA_MODE.set(mode);
        } else if (configValue == ClientConfig.FIRST_PERSON_ANIM && value instanceof ClientConfig.FirstPersonAnim anim) {
            ClientConfig.FIRST_PERSON_ANIM.set(anim);
        } else if (configValue == ClientConfig.TEXTURE_NAME && value instanceof String s) {
            ClientConfig.TEXTURE_NAME.set(s);
        } else if (configValue == ClientConfig.CUSTOM_COLOR_HEX && value instanceof String s) {
            ClientConfig.CUSTOM_COLOR_HEX.set(s);
        }
    }

    private static List<ModConfigSpec.ConfigValue<?>> getClientConfigValues() {
        return List.of(
                ClientConfig.SHOW_STAMINA_HUD,
                ClientConfig.HIDE_HUD_WHEN_FULL,
                ClientConfig.SHOW_COOLDOWN_INDICATOR,
                ClientConfig.SHOW_PERFECT_DODGE_FLASH,
                ClientConfig.SHOW_EMPTY_STAMINA_FLASH,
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
                ClientConfig.CAMERA_FIRST_PERSON_ONLY,
                ClientConfig.FIRST_PERSON_ANIM,
                ClientConfig.ENABLE_DOUBLE_TAP_DODGE,
                ClientConfig.DOUBLE_TAP_WINDOW_TICKS,
                ClientConfig.INPUT_BUFFER_TICKS
        );
    }

    private static List<GameplaySection> createGameplaySections() {
        return List.of(
                new GameplaySection("dodge", List.of(
                        GameplayField.dbl("dodgePower", Config.DODGE_POWER, ServerWorldConfig.DODGE_POWER, Config.Snapshot::dodgePower, 0.05),
                        GameplayField.dbl("rollForwardMultiplier", Config.ROLL_FORWARD_MULTIPLIER, ServerWorldConfig.ROLL_FORWARD_MULTIPLIER, Config.Snapshot::rollForwardMultiplier, 0.05),
                        GameplayField.dbl("dodgeUpwardLift", Config.DODGE_UPWARD_LIFT, ServerWorldConfig.DODGE_UPWARD_LIFT, Config.Snapshot::dodgeUpwardLift, 0.02),
                        GameplayField.time("cooldownSeconds", Config.COOLDOWN_SECONDS, ServerWorldConfig.COOLDOWN_SECONDS, Config.Snapshot::cooldownSeconds),
                        GameplayField.bool("allowInAir", Config.ALLOW_IN_AIR, ServerWorldConfig.ALLOW_IN_AIR, Config.Snapshot::allowInAir),
                        GameplayField.dbl("airDodgeMultiplier", Config.AIR_DODGE_MULTIPLIER, ServerWorldConfig.AIR_DODGE_MULTIPLIER, Config.Snapshot::airDodgeMultiplier, 0.05),
                        GameplayField.dbl("airDodgeFallDampening", Config.AIR_DODGE_FALL_DAMPENING, ServerWorldConfig.AIR_DODGE_FALL_DAMPENING, Config.Snapshot::airDodgeFallDampening, 0.05),
                        GameplayField.dbl("airDodgeFallDistanceReduction", Config.AIR_DODGE_FALL_DISTANCE_REDUCTION, ServerWorldConfig.AIR_DODGE_FALL_DISTANCE_REDUCTION, Config.Snapshot::airDodgeFallDistanceReduction, 0.5),
                        GameplayField.bool("allowInWater", Config.ALLOW_IN_WATER, ServerWorldConfig.ALLOW_IN_WATER, Config.Snapshot::allowInWater),
                        GameplayField.dbl("waterDodgeMultiplier", Config.WATER_DODGE_MULTIPLIER, ServerWorldConfig.WATER_DODGE_MULTIPLIER, Config.Snapshot::waterDodgeMultiplier, 0.05),
                        GameplayField.time("swimLeapPoseSeconds", Config.SWIM_LEAP_POSE_SECONDS, ServerWorldConfig.SWIM_LEAP_POSE_SECONDS, Config.Snapshot::swimLeapPoseSeconds),
                        GameplayField.dbl("swimLeapGravityScale", Config.SWIM_LEAP_GRAVITY_SCALE, ServerWorldConfig.SWIM_LEAP_GRAVITY_SCALE, Config.Snapshot::swimLeapGravityScale, 0.02),
                        GameplayField.bool("backstepWhenStill", Config.BACKSTEP_WHEN_STILL, ServerWorldConfig.BACKSTEP_WHEN_STILL, Config.Snapshot::backstepWhenStill),
                        GameplayField.bool("allowWhileUsingItem", Config.ALLOW_WHILE_USING_ITEM, ServerWorldConfig.ALLOW_WHILE_USING_ITEM, Config.Snapshot::allowWhileUsingItem),
                        GameplayField.bool("stopUsingItemOnDodge", Config.STOP_USING_ITEM_ON_DODGE, ServerWorldConfig.STOP_USING_ITEM_ON_DODGE, Config.Snapshot::stopUsingItemOnDodge),
                        GameplayField.bool("allowWhileSneaking", Config.ALLOW_WHILE_SNEAKING, ServerWorldConfig.ALLOW_WHILE_SNEAKING, Config.Snapshot::allowWhileSneaking),
                        GameplayField.bool("allowHybridPrediction", Config.ALLOW_HYBRID_PREDICTION, ServerWorldConfig.ALLOW_HYBRID_PREDICTION, Config.Snapshot::allowHybridPrediction)
                )),
                new GameplaySection("stamina", List.of(
                        GameplayField.integer("maxStaminaCharges", Config.MAX_STAMINA_CHARGES, ServerWorldConfig.MAX_STAMINA_CHARGES, Config.Snapshot::maxStaminaCharges),
                        GameplayField.time("staminaRegenSeconds", Config.STAMINA_REGEN_SECONDS, ServerWorldConfig.STAMINA_REGEN_SECONDS, Config.Snapshot::staminaRegenSeconds),
                        GameplayField.time("staminaRegenDelaySeconds", Config.STAMINA_REGEN_DELAY_SECONDS, ServerWorldConfig.STAMINA_REGEN_DELAY_SECONDS, Config.Snapshot::staminaRegenDelaySeconds),
                        GameplayField.time("depletedRegenDelaySeconds", Config.DEPLETED_REGEN_DELAY_SECONDS, ServerWorldConfig.DEPLETED_REGEN_DELAY_SECONDS, Config.Snapshot::depletedRegenDelaySeconds),
                        GameplayField.bool("resetRegenOnDodge", Config.RESET_REGEN_ON_DODGE, ServerWorldConfig.RESET_REGEN_ON_DODGE, Config.Snapshot::resetRegenOnDodge),
                        GameplayField.bool("infiniteStaminaInCreative", Config.INFINITE_STAMINA_IN_CREATIVE, ServerWorldConfig.INFINITE_STAMINA_IN_CREATIVE, Config.Snapshot::infiniteStaminaInCreative)
                )),
                new GameplaySection("survival", List.of(
                        GameplayField.bool("enableHungerPenalty", Config.ENABLE_HUNGER_PENALTY, ServerWorldConfig.ENABLE_HUNGER_PENALTY, Config.Snapshot::enableHungerPenalty),
                        GameplayField.integer("weakDodgeHungerThreshold", Config.WEAK_DODGE_HUNGER_THRESHOLD, ServerWorldConfig.WEAK_DODGE_HUNGER_THRESHOLD, Config.Snapshot::weakDodgeHungerThreshold),
                        GameplayField.dbl("weakDodgeMultiplier", Config.WEAK_DODGE_MULTIPLIER, ServerWorldConfig.WEAK_DODGE_MULTIPLIER, Config.Snapshot::weakDodgeMultiplier, 0.05),
                        GameplayField.dbl("weakDodgeRegenPenalty", Config.WEAK_DODGE_REGEN_PENALTY, ServerWorldConfig.WEAK_DODGE_REGEN_PENALTY, Config.Snapshot::weakDodgeRegenPenalty, 0.05),
                        GameplayField.integer("blockDodgeHungerThreshold", Config.BLOCK_DODGE_HUNGER_THRESHOLD, ServerWorldConfig.BLOCK_DODGE_HUNGER_THRESHOLD, Config.Snapshot::blockDodgeHungerThreshold),
                        GameplayField.dbl("dodgeExhaustion", Config.DODGE_EXHAUSTION, ServerWorldConfig.DODGE_EXHAUSTION, Config.Snapshot::dodgeExhaustion, 0.05),
                        GameplayField.bool("enableArmorWeight", Config.ENABLE_ARMOR_WEIGHT, ServerWorldConfig.ENABLE_ARMOR_WEIGHT, Config.Snapshot::enableArmorWeight),
                        GameplayField.dbl("armorToughnessWeight", Config.ARMOR_TOUGHNESS_WEIGHT, ServerWorldConfig.ARMOR_TOUGHNESS_WEIGHT, Config.Snapshot::armorToughnessWeight, 0.05),
                        GameplayField.dbl("armorPowerPenaltyMax", Config.ARMOR_POWER_PENALTY_MAX, ServerWorldConfig.ARMOR_POWER_PENALTY_MAX, Config.Snapshot::armorPowerPenaltyMax, 0.01),
                        GameplayField.dbl("armorRegenPenaltyMax", Config.ARMOR_REGEN_PENALTY_MAX, ServerWorldConfig.ARMOR_REGEN_PENALTY_MAX, Config.Snapshot::armorRegenPenaltyMax, 0.05)
                )),
                new GameplaySection("perfect_dodge", List.of(
                        GameplayField.time("iFrameSeconds", Config.IFRAME_SECONDS, ServerWorldConfig.IFRAME_SECONDS, Config.Snapshot::iFrameSeconds),
                        GameplayField.bool("enablePerfectDodge", Config.ENABLE_PERFECT_DODGE, ServerWorldConfig.ENABLE_PERFECT_DODGE, Config.Snapshot::enablePerfectDodge),
                        GameplayField.integer("perfectDodgeStaminaRefund", Config.PERFECT_DODGE_STAMINA_REFUND, ServerWorldConfig.PERFECT_DODGE_STAMINA_REFUND, Config.Snapshot::perfectDodgeStaminaRefund),
                        GameplayField.time("perfectDodgeSpeedSeconds", Config.PERFECT_DODGE_SPEED_SECONDS, ServerWorldConfig.PERFECT_DODGE_SPEED_SECONDS, Config.Snapshot::perfectDodgeSpeedSeconds),
                        GameplayField.bool("perfectDodgeParticles", Config.PERFECT_DODGE_PARTICLES, ServerWorldConfig.PERFECT_DODGE_PARTICLES, Config.Snapshot::perfectDodgeParticles),
                        GameplayField.bool("perfectDodgeSound", Config.PERFECT_DODGE_SOUND, ServerWorldConfig.PERFECT_DODGE_SOUND, Config.Snapshot::perfectDodgeSound)
                ))
        );
    }

    private enum Tab {
        GAMEPLAY,
        HUD
    }

    private enum ControlKind {
        BOOLEAN,
        INT,
        DOUBLE,
        TIME
    }

    private record GameplaySection(String key, List<GameplayField> fields) {
    }

    private record GameplayField(
            String key,
            ModConfigSpec.ConfigValue<?> commonValue,
            ModConfigSpec.ConfigValue<?> worldValue,
            Function<Config.Snapshot, Object> snapshotGetter,
            ControlKind kind,
            double step
    ) {
        static GameplayField bool(
                String key,
                ModConfigSpec.BooleanValue common,
                ModConfigSpec.BooleanValue world,
                Function<Config.Snapshot, Object> getter
        ) {
            return new GameplayField(key, common, world, getter, ControlKind.BOOLEAN, 0.0);
        }

        static GameplayField integer(
                String key,
                ModConfigSpec.IntValue common,
                ModConfigSpec.IntValue world,
                Function<Config.Snapshot, Object> getter
        ) {
            return new GameplayField(key, common, world, getter, ControlKind.INT, 1.0);
        }

        static GameplayField dbl(
                String key,
                ModConfigSpec.DoubleValue common,
                ModConfigSpec.DoubleValue world,
                Function<Config.Snapshot, Object> getter,
                double step
        ) {
            return new GameplayField(key, common, world, getter, ControlKind.DOUBLE, step);
        }

        static GameplayField time(
                String key,
                ModConfigSpec.DoubleValue common,
                ModConfigSpec.DoubleValue world,
                Function<Config.Snapshot, Object> getter
        ) {
            return new GameplayField(key, common, world, getter, ControlKind.TIME, 0.05);
        }
    }

    private record OptionDescriptor(
            Component label,
            Component tooltip,
            AbstractWidget control,
            ModConfigSpec.ConfigValue<?> configValue,
            String defaultText,
            boolean editable,
            boolean showColorSwatch,
            Runnable onResetUi
    ) {
    }

    private record RowBounds(int left, int top, int width, int height) {
    }

    @FunctionalInterface
    private interface ValueSupplier {
        Object get();
    }

    private class ConfigList extends ContainerObjectSelectionList<ConfigEntry> {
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
            int available = Math.max(200, this.width - 28);
            return Math.min(MAX_ROW_WIDTH, available);
        }

        @Override
        protected int getScrollbarPosition() {
            return Math.min(this.width - 6, this.getRowRight() + 6);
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
            graphics.drawCenteredString(
                    DodgeConfigScreen.this.font,
                    this.text,
                    left + width / 2,
                    top + (height - 8) / 2,
                    0xFFFFFF
            );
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
        private final boolean showColorSwatch;
        private final ValueSupplier currentSupplier;
        private final List<AbstractWidget> widgets = new ArrayList<>(2);

        OptionEntry(OptionDescriptor desc, ValueSupplier currentSupplier) {
            this.label = desc.label();
            this.tooltip = desc.tooltip();
            this.control = desc.control();
            this.configValue = desc.configValue();
            this.editable = desc.editable();
            this.showColorSwatch = desc.showColorSwatch();
            this.currentSupplier = currentSupplier;

            this.control.setTooltip(Tooltip.create(this.tooltip));

            String defText = desc.defaultText() != null
                    ? desc.defaultText()
                    : formatBooleanComponent(Boolean.TRUE.equals(this.configValue.getDefault())).getString();

            this.resetButton = Button.builder(Component.literal("R"), btn -> {
                        if (this.configValue == ServerWorldConfig.OVERRIDE_COMMON_CONFIG) {
                            desc.onResetUi().run();
                            return;
                        }
                        if (DodgeConfigScreen.this.activeTab == Tab.GAMEPLAY) {
                            activeGameplayDraft().put(this.configValue, this.configValue.getDefault());
                        } else {
                            pendingClientValues.put(this.configValue, this.configValue.getDefault());
                        }
                        desc.onResetUi().run();
                    })
                    .bounds(0, 0, RESET_WIDTH, 20)
                    .tooltip(Tooltip.create(Component.translatable(
                            SCREEN_KEY_PREFIX + "reset_tooltip",
                            defText
                    )))
                    .build();

            this.widgets.add(this.control);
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
            RowBounds bounds = new RowBounds(left, top, width, height);
            int controlWidth = computeControlWidth(width);
            int labelWidth = Math.max(40, width - (controlWidth + RESET_WIDTH + 10));
            renderLabel(graphics, bounds, labelWidth);

            if (isLabelHovered(bounds, labelWidth, mouseX, mouseY)) {
                DodgeConfigScreen.this.setTooltipForNextRenderPass(this.tooltip);
            }

            renderControls(graphics, bounds, controlWidth, mouseX, mouseY, partialTick);
        }

        private void renderLabel(GuiGraphics graphics, RowBounds bounds, int labelWidth) {
            int labelColor = this.editable ? 0xFFFFFF : 0x909090;
            if (DodgeConfigScreen.this.font.width(this.label) <= labelWidth) {
                graphics.drawString(
                        DodgeConfigScreen.this.font,
                        this.label,
                        bounds.left() + 2,
                        bounds.top() + (bounds.height() - 8) / 2,
                        labelColor
                );
                return;
            }
            AbstractWidget.renderScrollingString(
                    graphics,
                    DodgeConfigScreen.this.font,
                    this.label,
                    bounds.left() + 2,
                    bounds.top() + 2,
                    bounds.left() + labelWidth,
                    bounds.top() + bounds.height() - 2,
                    labelColor
            );
        }

        private boolean isLabelHovered(RowBounds bounds, int labelWidth, int mouseX, int mouseY) {
            return DodgeConfigScreen.this.list.isMouseOver(mouseX, mouseY)
                    && mouseX >= bounds.left()
                    && mouseX <= bounds.left() + labelWidth
                    && mouseY >= bounds.top()
                    && mouseY <= bounds.top() + bounds.height();
        }

        private void renderControls(
                GuiGraphics graphics,
                RowBounds bounds,
                int controlWidth,
                int mouseX,
                int mouseY,
                float partialTick
        ) {
            int controlX = bounds.left() + bounds.width() - (controlWidth + RESET_WIDTH + 4);
            int widgetY = bounds.top() + (bounds.height() - 20) / 2;
            int actualControlW = this.showColorSwatch ? Math.max(40, controlWidth - SWATCH_RESERVE) : controlWidth;

            this.control.setX(controlX);
            this.control.setY(widgetY);
            this.control.setWidth(actualControlW);
            this.control.render(graphics, mouseX, mouseY, partialTick);

            if (this.showColorSwatch) {
                int swatchX = controlX + actualControlW + 4;
                int swatchY = widgetY + (20 - SWATCH_SIZE) / 2;
                renderColorSwatch(graphics, swatchX, swatchY);
            }

            this.resetButton.setX(bounds.left() + bounds.width() - RESET_WIDTH);
            this.resetButton.setY(widgetY);
            boolean invalidHexDraft = this.showColorSwatch
                    && DodgeConfigScreen.this.getPendingArrowTheme() == ClientConfig.ArrowTheme.CUSTOM
                    && !ClientConfig.isValidHex(DodgeConfigScreen.this.customHexDraft);
            this.resetButton.active = this.editable
                    && (invalidHexDraft || !valuesEqual(this.currentSupplier.get(), this.configValue.getDefault()));
            this.resetButton.render(graphics, mouseX, mouseY, partialTick);
        }

        private static int computeControlWidth(int rowWidth) {
            if (rowWidth < 280) {
                return 94;
            }
            if (rowWidth < 330) {
                return 112;
            }
            return MAX_CONTROL_WIDTH;
        }

        private void renderColorSwatch(GuiGraphics graphics, int x, int y) {
            ClientConfig.ArrowTheme theme = DodgeConfigScreen.this.getPendingArrowTheme();
            boolean isCustom = theme == ClientConfig.ArrowTheme.CUSTOM;
            boolean valid = !isCustom || ClientConfig.isValidHex(DodgeConfigScreen.this.customHexDraft);

            int borderColor;
            int fillColor;
            if (!isCustom) {
                borderColor = 0xFF707070;
                fillColor = 0xFF000000 | theme.rgb;
            } else if (valid) {
                borderColor = 0xFFE0E0E0;
                fillColor = 0xFF000000 | ClientConfig.parseHexOrDefault(
                        DodgeConfigScreen.this.customHexDraft,
                        ClientConfig.ArrowTheme.CYAN.rgb
                );
            } else {
                borderColor = 0xFFFF5555;
                fillColor = 0xFF3A0E0E;
            }

            graphics.fill(x, y, x + SWATCH_SIZE, y + SWATCH_SIZE, borderColor);
            graphics.fill(x + 1, y + 1, x + SWATCH_SIZE - 1, y + SWATCH_SIZE - 1, fillColor);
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
        private final ModConfigSpec.ConfigValue<?> specValue;
        private final Map<ModConfigSpec.ConfigValue<?>, Object> draft;
        private final int min;
        private final int max;

        IntSlider(
                ModConfigSpec.ConfigValue<?> specValue,
                Map<ModConfigSpec.ConfigValue<?>, Object> draft,
                int min,
                int max
        ) {
            super(0, 0, MAX_CONTROL_WIDTH, 20, Component.empty(), 0.0);
            this.specValue = specValue;
            this.draft = draft;
            this.min = min;
            this.max = max;
            syncFromDraft();
        }

        void syncFromDraft() {
            int val = Math.clamp(readInt(this.draft, this.specValue), this.min, this.max);
            this.value = this.max > this.min
                    ? Mth.clamp((val - this.min) / (double) (this.max - this.min), 0.0, 1.0)
                    : 0.0;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(Integer.toString(readInt(this.draft, this.specValue))));
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (this.active && this.visible && this.max > this.min) {
                int delta = resolveArrowDelta(keyCode);
                if (delta != 0) {
                    int next = Math.clamp((long) readInt(this.draft, this.specValue) + delta, this.min, this.max);
                    this.draft.put(this.specValue, next);
                    syncFromDraft();
                    return true;
                }
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }

        @Override
        protected void applyValue() {
            int val = Math.clamp(
                    Math.round(this.min + (float) (this.value * (this.max - this.min))),
                    this.min,
                    this.max
            );
            this.draft.put(this.specValue, val);
            updateMessage();
        }
    }

    private class DoubleSlider extends AbstractSliderButton {
        private final ModConfigSpec.ConfigValue<?> specValue;
        private final Map<ModConfigSpec.ConfigValue<?>, Object> draft;
        private final double min;
        private final double max;
        private final double step;

        DoubleSlider(
                ModConfigSpec.ConfigValue<?> specValue,
                Map<ModConfigSpec.ConfigValue<?>, Object> draft,
                double min,
                double max,
                double step
        ) {
            super(0, 0, MAX_CONTROL_WIDTH, 20, Component.empty(), 0.0);
            this.specValue = specValue;
            this.draft = draft;
            this.min = min;
            this.max = max;
            this.step = step;
            syncFromDraft();
        }

        void syncFromDraft() {
            double val = Mth.clamp(readDouble(this.draft, this.specValue), this.min, this.max);
            this.value = this.max > this.min
                    ? Mth.clamp((val - this.min) / (this.max - this.min), 0.0, 1.0)
                    : 0.0;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(formatDouble(readDouble(this.draft, this.specValue))));
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (this.active && this.visible && this.max > this.min && this.step > 0.0) {
                int delta = resolveArrowDelta(keyCode);
                if (delta != 0) {
                    double current = readDouble(this.draft, this.specValue);
                    long steps = Math.round((current - this.min) / this.step) + delta;
                    double snapped = Mth.clamp(this.min + steps * this.step, this.min, this.max);
                    snapped = Math.round(snapped * 10000.0) / 10000.0;
                    this.draft.put(this.specValue, snapped);
                    syncFromDraft();
                    return true;
                }
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }

        @Override
        protected void applyValue() {
            double raw = this.min + this.value * (this.max - this.min);
            long steps = Math.round((raw - this.min) / this.step);
            double snapped = Mth.clamp(this.min + steps * this.step, this.min, this.max);
            snapped = Math.round(snapped * 10000.0) / 10000.0;
            this.draft.put(this.specValue, snapped);
            updateMessage();
        }
    }

    private class TimeSlider extends AbstractSliderButton {
        private final ModConfigSpec.ConfigValue<?> specValue;
        private final Map<ModConfigSpec.ConfigValue<?>, Object> draft;
        private final double minSeconds;
        private final double maxSeconds;

        TimeSlider(
                ModConfigSpec.ConfigValue<?> specValue,
                Map<ModConfigSpec.ConfigValue<?>, Object> draft,
                double minSeconds,
                double maxSeconds
        ) {
            super(0, 0, MAX_CONTROL_WIDTH, 20, Component.empty(), 0.0);
            this.specValue = specValue;
            this.draft = draft;
            this.minSeconds = minSeconds;
            this.maxSeconds = maxSeconds;
            syncFromDraft();
        }

        void syncFromDraft() {
            double val = Mth.clamp(readDouble(this.draft, this.specValue), this.minSeconds, this.maxSeconds);
            this.value = this.maxSeconds > this.minSeconds
                    ? Mth.clamp((val - this.minSeconds) / (this.maxSeconds - this.minSeconds), 0.0, 1.0)
                    : 0.0;
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal(formatTime(readDouble(this.draft, this.specValue))));
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            if (this.active && this.visible && this.maxSeconds > this.minSeconds) {
                int delta = resolveArrowDelta(keyCode);
                if (delta != 0) {
                    double current = readDouble(this.draft, this.specValue);
                    if (DodgeConfigScreen.this.showTimeInTicks) {
                        int minTicks = Config.secondsToTicks(this.minSeconds);
                        int maxTicks = Config.secondsToTicks(this.maxSeconds);
                        int nextTicks = Math.clamp((long) Config.secondsToTicks(current) + delta, minTicks, maxTicks);
                        this.draft.put(this.specValue, nextTicks / 20.0);
                    } else {
                        long steps = Math.round((current - this.minSeconds) / 0.05) + delta;
                        double snapped = Mth.clamp(this.minSeconds + steps * 0.05, this.minSeconds, this.maxSeconds);
                        snapped = Math.round(snapped * 100.0) / 100.0;
                        this.draft.put(this.specValue, snapped);
                    }
                    syncFromDraft();
                    return true;
                }
            }
            return super.keyPressed(keyCode, scanCode, modifiers);
        }

        @Override
        protected void applyValue() {
            if (DodgeConfigScreen.this.showTimeInTicks) {
                int minTicks = Config.secondsToTicks(this.minSeconds);
                int maxTicks = Config.secondsToTicks(this.maxSeconds);
                int ticks = Math.clamp(
                        Math.round(minTicks + (float) (this.value * (maxTicks - minTicks))),
                        minTicks,
                        maxTicks
                );
                this.draft.put(this.specValue, ticks / 20.0);
            } else {
                double raw = this.minSeconds + this.value * (this.maxSeconds - this.minSeconds);
                long steps = Math.round((raw - this.minSeconds) / 0.05);
                double snapped = Mth.clamp(this.minSeconds + steps * 0.05, this.minSeconds, this.maxSeconds);
                snapped = Math.round(snapped * 100.0) / 100.0;
                this.draft.put(this.specValue, snapped);
            }
            updateMessage();
        }
    }
}