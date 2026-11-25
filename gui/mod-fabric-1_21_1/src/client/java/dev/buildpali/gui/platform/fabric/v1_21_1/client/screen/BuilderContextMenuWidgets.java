package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.PalettePresetManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.FirstPersonToolMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.block.Block;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Interactive widgets and live theme-token color helpers for {@link BuilderContextMenuScreen}.
 */
@Environment(EnvType.CLIENT)
final class BuilderContextMenuWidgets {

    interface Host {
        TextRenderer textRenderer();
        void onHoverLabel(Text label);
        void onHoverTooltip(Text tooltip);
    }

    private BuilderContextMenuWidgets() {}

    static int surfaceBg() {
        return EditorStyle.withAlpha(EditorStyle.get(Token.POPUP_BG), 0xE8);
    }

    static int surfaceAltBg() {
        return EditorStyle.withAlpha(EditorStyle.get(Token.SECTION_BG), 0xE8);
    }

    static int hoverBg() {
        return EditorStyle.withAlpha(EditorStyle.get(Token.BUTTON_HOVERED), 0xEC);
    }

    static int insetBg() {
        return EditorStyle.get(Token.WINDOW_BG);
    }

    static int borderDefault() {
        return EditorStyle.get(Token.BORDER);
    }

    static int borderHover() {
        return EditorStyle.get(Token.ACCENT);
    }

    static int textPrimary() {
        return EditorStyle.get(Token.TEXT);
    }

    static int textMuted() {
        return EditorStyle.get(Token.TEXT_MUTED);
    }

    static int armedBg() {
        return EditorStyle.withAlpha(EditorStyle.get(Token.CHIP_ARMED), 0xEC);
    }

    static int armedText() {
        return EditorStyle.contrastTextOn(EditorStyle.get(Token.CHIP_ARMED));
    }

    /** Draggable flight speed slider (0.5x to 5.0x). */
    static final class FlightSpeedSlider extends ClickableWidget {
        private final Host host;
        private boolean dragging = false;

        FlightSpeedSlider(Host host, int x, int y, int width, int height) {
            super(x, y, width, height, Text.empty());
            this.host = host;
        }

        private void updateFromMouse(double mouseX) {
            double ratio = (mouseX - (getX() + 3)) / Math.max(1.0, getWidth() - 6);
            ratio = Math.max(0.0, Math.min(1.0, ratio));
            float min = FirstPersonToolMode.MIN_FLIGHT_SPEED;
            float max = FirstPersonToolMode.MAX_FLIGHT_SPEED;
            FirstPersonToolMode.setFlightSpeedMultiplier(min + (float) ratio * (max - min));
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            this.dragging = true;
            updateFromMouse(mouseX);
        }

        @Override
        protected void onDrag(double mouseX, double mouseY, double deltaX, double deltaY) {
            if (this.dragging) {
                updateFromMouse(mouseX);
            }
        }

        @Override
        public void onRelease(double mouseX, double mouseY) {
            this.dragging = false;
        }

        @Override
        protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            int x = getX();
            int y = getY();
            int w = getWidth();
            int h = getHeight();
            int accent = EditorStyle.get(Token.ACCENT);

            context.fill(x, y, x + w, y + h, insetBg());
            context.drawBorder(x, y, w, h, (isHovered() || dragging) ? borderHover() : borderDefault());

            float min = FirstPersonToolMode.MIN_FLIGHT_SPEED;
            float max = FirstPersonToolMode.MAX_FLIGHT_SPEED;
            float current = FirstPersonToolMode.getFlightSpeedMultiplier();
            float ratio = (current - min) / (max - min);
            int fillW = Math.max(2, Math.round((w - 4) * ratio));

            context.fill(x + 2, y + 2, x + 2 + fillW, y + h - 2, EditorStyle.withAlpha(accent, 0x66));
            int knobX = Math.min(x + w - 4, Math.max(x + 2, x + 2 + fillW - 2));
            context.fill(knobX, y + 1, knobX + 2, y + h - 1, accent);

            String label = String.format("%.1fx", current);
            int textW = host.textRenderer().getWidth(label);
            context.drawText(host.textRenderer(), Text.literal(label),
                    x + (w - textW) / 2, y + (h - 8) / 2, textPrimary(), !EditorStyle.isLightTheme());
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }
    }

    /** Compact top/bottom pill button supporting optional icon, tooltip, and custom active highlight color. */
    static final class PillButton extends ClickableWidget {
        private final Host host;
        private final Text tooltip;
        private final Identifier icon;
        private final BooleanSupplier activeSupplier;
        private final int customAccent;
        private final Runnable onPress;

        PillButton(Host host, int x, int y, int width, int height, Text message, Text tooltip, Identifier icon,
                   BooleanSupplier activeSupplier, int customAccent, Runnable onPress) {
            super(x, y, width, height, message);
            this.host = host;
            this.tooltip = tooltip;
            this.icon = icon;
            this.activeSupplier = activeSupplier;
            this.customAccent = customAccent;
            this.onPress = onPress;
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            this.onPress.run();
        }

        @Override
        protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            boolean active = activeSupplier != null && activeSupplier.getAsBoolean();
            boolean useCustom = customAccent != 0;
            int accent = useCustom ? customAccent : EditorStyle.get(Token.ACCENT);
            int bg = active
                    ? (useCustom ? EditorStyle.withAlpha(customAccent, 0xEC) : armedBg())
                    : (isHovered() ? hoverBg() : EditorStyle.withAlpha(EditorStyle.get(Token.BUTTON), 0xE8));
            int border = active ? accent : (isHovered() ? borderHover() : borderDefault());
            int textColor = active
                    ? (useCustom ? EditorStyle.contrastTextOn(customAccent) : armedText())
                    : textPrimary();

            context.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), bg);
            context.drawBorder(getX(), getY(), getWidth(), getHeight(), border);

            String msg = getMessage().getString();
            boolean shadow = !EditorStyle.isLightTheme() && !active;
            if (icon != null && msg.isEmpty()) {
                GuiIconResources.drawCentered(context, icon, getX(), getY(), getWidth(), getHeight(), textColor);
            } else if (icon != null) {
                GuiIconResources.draw(context, icon, getX() + 3, getY() + (getHeight() - 16) / 2, textColor);
                context.drawText(host.textRenderer(), getMessage(),
                        getX() + 21, getY() + (getHeight() - 8) / 2, textColor, shadow);
            } else {
                int tw = host.textRenderer().getWidth(getMessage());
                context.drawText(host.textRenderer(), getMessage(),
                        getX() + (getWidth() - tw) / 2, getY() + (getHeight() - 8) / 2, textColor, shadow);
            }

            if (isHovered() && tooltip != null && !tooltip.getString().isEmpty()) {
                host.onHoverTooltip(tooltip);
            }
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }
    }

    /** Left-rail capability icon tile with theme-unified active state and semantic indicator dot. */
    static final class CapabilityTile extends ClickableWidget {
        private final Host host;
        private final Identifier icon;
        private final BooleanSupplier stateSupplier;
        private final Runnable toggle;

        CapabilityTile(Host host, int x, int y, int width, int height, Text label, Identifier icon,
                       BooleanSupplier stateSupplier, Runnable toggle) {
            super(x, y, width, height, label);
            this.host = host;
            this.icon = icon;
            this.stateSupplier = stateSupplier;
            this.toggle = toggle;
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            this.toggle.run();
        }

        @Override
        protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            boolean active = stateSupplier.getAsBoolean();
            int accent = EditorStyle.get(Token.ACCENT);
            int bg = active ? armedBg() : (isHovered() ? hoverBg() : surfaceBg());
            int border = active ? accent : (isHovered() ? borderHover() : borderDefault());
            int iconColor = active ? armedText() : (isHovered() ? textPrimary() : textMuted());

            context.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), bg);
            context.drawBorder(getX(), getY(), getWidth(), getHeight(), border);

            int dotColor = active ? EditorStyle.semanticSuccessText() : EditorStyle.get(Token.SEPARATOR);
            context.fill(getX() + getWidth() - 5, getY() + 3, getX() + getWidth() - 3, getY() + 5, dotColor);

            GuiIconResources.drawCentered(context, icon, getX(), getY(), getWidth(), getHeight(), iconColor);

            if (isHovered()) {
                host.onHoverLabel(getMessage());
                host.onHoverTooltip(getMessage());
            }
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }
    }

    /** Radial tool wheel node sized to fit its full localized label without truncation. */
    static final class RadialToolNode extends ClickableWidget {
        private final Host host;
        private final FirstPersonToolMode.Mode mode;
        private final Identifier icon;

        RadialToolNode(Host host, int x, int y, int width, int height,
                       FirstPersonToolMode.Mode mode, Identifier icon) {
            super(x, y, width, height, Text.translatable(mode.translationKey));
            this.host = host;
            this.mode = mode;
            this.icon = icon;
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            FirstPersonToolMode.setActive(this.mode);
        }

        @Override
        protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            boolean active = FirstPersonToolMode.getActive() == this.mode;
            int accent = EditorStyle.get(Token.ACCENT);
            int bg = active ? armedBg() : (isHovered() ? hoverBg() : surfaceBg());
            int border = active ? accent : (isHovered() ? borderHover() : borderDefault());
            int iconColor = active ? armedText() : (isHovered() ? accent : textMuted());
            int textColor = active ? armedText() : (isHovered() ? textPrimary() : textMuted());

            context.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), bg);
            context.drawBorder(getX(), getY(), getWidth(), getHeight(), border);
            if (active) {
                context.fill(getX() + 1, getY() + 1, getX() + getWidth() - 1, getY() + 3, accent);
            }

            int iconY = getHeight() <= 25 ? getY() + 1 : getY() + 2;
            GuiIconResources.draw(context, icon, getX() + (getWidth() - 16) / 2, iconY, iconColor);

            int textY = getY() + getHeight() - 9;
            int tw = host.textRenderer().getWidth(getMessage());
            context.drawText(host.textRenderer(), getMessage(),
                    getX() + (getWidth() - tw) / 2, textY, textColor, !EditorStyle.isLightTheme() && !active);

            if (isHovered()) {
                host.onHoverLabel(getMessage());
            }
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }
    }

    static void renderRadialCenterHub(DrawContext context, TextRenderer textRenderer, Text hoveredLabel,
                                      Identifier activeIcon, int wheelCx, int wheelCy,
                                      int radialRx, int radialRy, int nodeW, int nodeH) {
        FirstPersonToolMode.Mode active = FirstPersonToolMode.getActive();
        Text hubText = !hoveredLabel.getString().isEmpty()
                ? hoveredLabel
                : Text.translatable(active.translationKey);
        int textW = textRenderer.getWidth(hubText);
        int hubW = Math.max(60, textW + 14);
        int hubH = 30;
        int hx = wheelCx - hubW / 2;
        int hy = wheelCy - hubH / 2;
        int accent = EditorStyle.get(Token.ACCENT);
        int guide = EditorStyle.withAlpha(EditorStyle.get(Token.SEPARATOR), 0x80);

        context.fill(wheelCx - radialRx + nodeW / 2, wheelCy, wheelCx + radialRx - nodeW / 2, wheelCy + 1, guide);
        context.fill(wheelCx, wheelCy - radialRy + nodeH / 2, wheelCx + 1, wheelCy + radialRy - nodeH / 2, guide);

        context.fill(hx, hy, hx + hubW, hy + hubH, surfaceAltBg());
        context.drawBorder(hx, hy, hubW, hubH,
                active != FirstPersonToolMode.Mode.NONE ? accent : borderDefault());

        GuiIconResources.draw(context, activeIcon, wheelCx - 8, hy + 2,
                active != FirstPersonToolMode.Mode.NONE ? accent : textPrimary());

        context.drawText(textRenderer, hubText,
                wheelCx - textW / 2, hy + 19, textPrimary(), !EditorStyle.isLightTheme());
    }

    static void renderHotbarSwapper(DrawContext context, TextRenderer textRenderer,
                                    int hotbarX, int hotbarY, int hotbarW, int hotbarH,
                                    int hotbarSlotsX, int hotbarSlotsY, int slotSize, int slotGap) {
        context.fill(hotbarX, hotbarY, hotbarX + hotbarW, hotbarY + hotbarH, surfaceBg());
        context.drawBorder(hotbarX, hotbarY, hotbarW, hotbarH, borderDefault());

        List<PalettePresetManager.PalettePreset> presets = PalettePresetManager.getAllPresets();
        int idx = FirstPersonToolMode.getHotbarPresetIndex();
        PalettePresetManager.PalettePreset activePreset = null;
        String title;
        if (presets.isEmpty()) {
            title = Text.translatable("gui.builder.hotbar.none").getString();
        } else {
            int safeIdx = (idx >= 0 && idx < presets.size()) ? idx : 0;
            activePreset = presets.get(safeIdx);
            title = activePreset.name + " (" + (safeIdx + 1) + "/" + presets.size() + ")";
        }

        int applyW = textRenderer.getWidth(Text.translatable("gui.builder.hotbar.apply")) + 10;
        int titleAreaLeft = hotbarX + 24;
        int titleAreaRight = hotbarX + hotbarW - applyW - 28;
        int titleCenterX = (titleAreaLeft + titleAreaRight) / 2;
        int maxTitleW = Math.max(40, titleAreaRight - titleAreaLeft - 4);
        String fittedTitle = textRenderer.getWidth(title) <= maxTitleW
                ? title
                : textRenderer.trimToWidth(title, maxTitleW);
        int titleW = textRenderer.getWidth(fittedTitle);
        context.drawText(textRenderer, Text.literal(fittedTitle),
                titleCenterX - titleW / 2, hotbarY + 6, textPrimary(), !EditorStyle.isLightTheme());

        int slotBg = insetBg();
        int slotBorder = EditorStyle.get(Token.SEPARATOR);
        List<Block> blocks = activePreset != null ? activePreset.getBlocks() : List.of();
        for (int slot = 0; slot < 9; slot++) {
            int sx = hotbarSlotsX + slot * (slotSize + slotGap);
            context.fill(sx, hotbarSlotsY, sx + slotSize, hotbarSlotsY + slotSize, slotBg);
            context.drawBorder(sx, hotbarSlotsY, slotSize, slotSize, slotBorder);

            if (slot < blocks.size() && blocks.get(slot) != null) {
                ItemStack stack = new ItemStack(blocks.get(slot).asItem());
                if (!stack.isEmpty()) {
                    context.drawItem(stack, sx + 1, hotbarSlotsY + 1);
                }
            }
        }
    }
}
