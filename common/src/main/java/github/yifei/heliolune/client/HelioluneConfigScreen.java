package github.yifei.heliolune.client;

import github.yifei.heliolune.client.HelioluneClientConfig.Quality;
import github.yifei.heliolune.client.HelioluneClientConfig.ShaderMode;
import github.yifei.heliolune.client.HelioluneClientConfig.Settings;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Loader-independent configuration screen. Fabric exposes it through ModMenu;
 * saving writes {@code config/heliolune-client.properties} and updates the
 * live settings immediately, so no restart or reload is needed.
 */
public final class HelioluneConfigScreen extends Screen {
    private static final String[] LABEL_KEYS = {
            "heliolune.config.enabled",
            "heliolune.config.force_vanilla",
            "heliolune.config.realistic_sizes",
            "heliolune.config.sun_size_scale",
            "heliolune.config.moon_size_scale",
            "heliolune.config.darken_sky_during_eclipse",
            "heliolune.config.quality",
            "heliolune.config.shader_mode"
    };
    private static final int FIRST_ROW_Y = 36;
    private static final int ROW_STEP = 20;
    private static final int WIDGET_WIDTH = 170;

    private final Screen parent;
    private CycleButton<Boolean> enabledButton;
    private CycleButton<Boolean> forceVanillaButton;
    private CycleButton<Boolean> realisticSizesButton;
    private EditBox sunSizeBox;
    private EditBox moonSizeBox;
    private CycleButton<Boolean> darkenSkyButton;
    private CycleButton<Quality> qualityButton;
    private CycleButton<ShaderMode> shaderModeButton;
    private boolean saveFailed;

    public HelioluneConfigScreen(Screen parent) {
        super(Component.translatable("heliolune.config.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        HelioluneClientConfig.loadIfNeeded();
        Settings settings = HelioluneClientConfig.get();
        int widgetX = widgetX();
        enabledButton = booleanButton(0, settings.enabled(), "heliolune.config.enabled",
                "heliolune.config.enabled.tooltip");
        forceVanillaButton = booleanButton(1, settings.forceVanilla(), "heliolune.config.force_vanilla",
                "heliolune.config.force_vanilla.tooltip");
        realisticSizesButton = booleanButton(2, settings.realisticSizes(), "heliolune.config.realistic_sizes",
                "heliolune.config.realistic_sizes.tooltip");

        sunSizeBox = new EditBox(this.font, widgetX, rowY(3), WIDGET_WIDTH, 18,
                Component.translatable("heliolune.config.sun_size_scale"));
        sunSizeBox.setMaxLength(16);
        sunSizeBox.setValue(Double.toString(settings.sunSizeScale()));
        sunSizeBox.setTooltip(Tooltip.create(Component.translatable("heliolune.config.size.tooltip")));
        addRenderableWidget(sunSizeBox);

        moonSizeBox = new EditBox(this.font, widgetX, rowY(4), WIDGET_WIDTH, 18,
                Component.translatable("heliolune.config.moon_size_scale"));
        moonSizeBox.setMaxLength(16);
        moonSizeBox.setValue(Double.toString(settings.moonSizeScale()));
        moonSizeBox.setTooltip(Tooltip.create(Component.translatable("heliolune.config.size.tooltip")));
        addRenderableWidget(moonSizeBox);

        darkenSkyButton = booleanButton(5, settings.darkenSkyDuringEclipse(),
                "heliolune.config.darken_sky_during_eclipse",
                "heliolune.config.darken_sky_during_eclipse.tooltip");

        qualityButton = CycleButton.<Quality>builder(
                        value -> Component.translatable("heliolune.config.quality." + value.name()),
                        settings.quality())
                .withValues(Quality.values())
                .displayOnlyValue()
                .create(widgetX, rowY(6), WIDGET_WIDTH, 20,
                        Component.translatable("heliolune.config.quality"));
        qualityButton.setTooltip(Tooltip.create(Component.translatable("heliolune.config.quality.tooltip")));
        addRenderableWidget(qualityButton);

        shaderModeButton = CycleButton.<ShaderMode>builder(
                        value -> Component.translatable("heliolune.config.shader_mode." + value.name()),
                        settings.shaderMode())
                .withValues(ShaderMode.values())
                .displayOnlyValue()
                .create(widgetX, rowY(7), WIDGET_WIDTH, 20,
                        Component.translatable("heliolune.config.shader_mode"));
        shaderModeButton.setTooltip(Tooltip.create(Component.translatable("heliolune.config.shader_mode.tooltip")));
        addRenderableWidget(shaderModeButton);

        int buttonY = Math.max(noteY() + 14, this.height - 27);
        int buttonX = Math.max(4, this.width / 2 - 156);
        addRenderableWidget(Button.builder(Component.translatable("heliolune.config.done"),
                        button -> saveAndClose())
                .pos(buttonX, buttonY)
                .width(100)
                .build());
        addRenderableWidget(Button.builder(Component.translatable("heliolune.config.reset"),
                        button -> resetControls())
                .pos(buttonX + 106, buttonY)
                .width(100)
                .build());
        addRenderableWidget(Button.builder(Component.translatable("heliolune.config.cancel"),
                        button -> this.onClose())
                .pos(buttonX + 212, buttonY)
                .width(100)
                .build());
    }

    private CycleButton<Boolean> booleanButton(int row, boolean initialValue, String labelKey, String tooltipKey) {
        CycleButton<Boolean> button = CycleButton.builder(
                        (Boolean value) -> Component.translatable(
                                value ? "heliolune.value.yes" : "heliolune.value.no"),
                        initialValue)
                .withValues(Boolean.TRUE, Boolean.FALSE)
                .displayOnlyValue()
                .create(widgetX(), rowY(row), WIDGET_WIDTH, 20,
                        labelKey == null ? Component.empty() : Component.translatable(labelKey));
        button.setTooltip(Tooltip.create(Component.translatable(tooltipKey)));
        addRenderableWidget(button);
        return button;
    }

    private void resetControls() {
        Settings defaults = HelioluneClientConfig.defaults();
        enabledButton.setValue(defaults.enabled());
        forceVanillaButton.setValue(defaults.forceVanilla());
        realisticSizesButton.setValue(defaults.realisticSizes());
        sunSizeBox.setValue(Double.toString(defaults.sunSizeScale()));
        moonSizeBox.setValue(Double.toString(defaults.moonSizeScale()));
        darkenSkyButton.setValue(defaults.darkenSkyDuringEclipse());
        qualityButton.setValue(defaults.quality());
        shaderModeButton.setValue(defaults.shaderMode());
        saveFailed = false;
    }

    private void saveAndClose() {
        Settings current = HelioluneClientConfig.get();
        double sun = parseScale(sunSizeBox.getValue(), current.sunSizeScale());
        double moon = parseScale(moonSizeBox.getValue(), current.moonSizeScale());
        Settings updated = new Settings(
                enabledButton.getValue(),
                forceVanillaButton.getValue(),
                realisticSizesButton.getValue(),
                sun,
                moon,
                darkenSkyButton.getValue(),
                qualityButton.getValue(),
                shaderModeButton.getValue());
        saveFailed = !HelioluneClientConfig.save(updated);
        if (!saveFailed) {
            this.onClose();
        }
    }

    private static double parseScale(String text, double fallback) {
        try {
            double value = Double.parseDouble(text.trim());
            return Double.isFinite(value) ? value : fallback;
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics) {
        super.extractRenderState(graphics);
        graphics.centeredText(this.font, this.title, this.width / 2, 10, 0xFFFFFFFF);
        int labelX = labelX();
        for (int row = 0; row < LABEL_KEYS.length; row++) {
            graphics.text(this.font, Component.translatable(LABEL_KEYS[row]), labelX,
                    rowY(row) + 6, 0xFFFFFFFF);
        }
        Component footer = Component.translatable(saveFailed
                ? "heliolune.config.save_failed"
                : "heliolune.config.experimental_note");
        graphics.centeredText(this.font, footer, this.width / 2, noteY(),
                saveFailed ? 0xFFFF5555 : 0xFFFFD37F);
    }

    @Override
    public void onClose() {
        this.minecraft.gui.setScreen(this.parent);
    }

    private int labelX() {
        return Math.max(4, this.width / 2 - 176);
    }

    private int widgetX() {
        return Math.min(this.width - WIDGET_WIDTH - 4, this.width / 2 + 4);
    }

    private static int rowY(int row) {
        return FIRST_ROW_Y + row * ROW_STEP;
    }

    private static int noteY() {
        return rowY(LABEL_KEYS.length) + 2;
    }
}
