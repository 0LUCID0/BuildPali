package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.GuiManager;
import dev.buildpali.gui.fabric.GuiEventHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.PalettePresetManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.FirstPersonToolMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Axiom-style 1st-person Builder Context Menu opened while holding the bound context key.
 * Renders sharp dark cards without Minecraft's menu blur so the world remains clear behind it.
 */
public class BuilderContextMenuScreen extends Screen {

    private static final int CARD_BG = 0xE611141B;
    private static final int CARD_BORDER = 0xFF2B3242;
    private static final int TITLE_COLOR = 0xFFF1F5F9;
    private static final int MUTED_COLOR = 0xFF94A3B8;
    private static final int HINT_COLOR = 0xFFCBD5E1;
    private static final int ACCENT_COLOR = 0xFF4A9EFF;

    private static final int BTN_BG = 0xFF1A1F2B;
    private static final int BTN_HOVER_BG = 0xFF232A3A;
    private static final int BTN_ACTIVE_BG = 0xFF173354;
    private static final int BTN_BORDER = 0xFF2E374A;
    private static final int BTN_TEXT = 0xFFDCE3F0;
    private static final int BTN_ACTIVE_TEXT = 0xFFFFFFFF;

    private static final int PANEL_W = 556;
    private static final int PANEL_H = 236;
    private static final int COL_W = 176;
    private static final int COL_GAP = 14;

    private int leftX;
    private int centerX;
    private int rightX;
    private int topY;

    public BuilderContextMenuScreen() {
        super(Text.translatable("gui.builder.context.title"));
    }

    @Override
    protected void init() {
        this.clearChildren();
        int startX = (this.width - PANEL_W) / 2;
        this.topY = Math.max(16, (this.height - PANEL_H) / 2);
        this.leftX = startX;
        this.centerX = startX + COL_W + COL_GAP;
        this.rightX = this.centerX + COL_W + COL_GAP;

        initCapabilitiesColumn();
        initToolsAndMirrorColumn();
        initFlightAndHotbarColumn();
    }

    private void initCapabilitiesColumn() {
        int btnW = (COL_W - 18) / 2;
        int btnH = 20;
        int y = topY + 28;
        int rowGap = 24;

        addCapToggle(leftX + 6, y, btnW, btnH, "gui.builder.cap.noclip",
                () -> CapabilityState.noClip, () -> CapabilityState.setNoClip(!CapabilityState.noClip));
        addCapToggle(leftX + 12 + btnW, y, btnW, btnH, "gui.builder.cap.reach",
                () -> CapabilityState.infiniteReach, () -> CapabilityState.setInfiniteReach(!CapabilityState.infiniteReach));
        y += rowGap;

        addCapToggle(leftX + 6, y, btnW, btnH, "gui.builder.cap.angel",
                () -> CapabilityState.angelPlacement, () -> CapabilityState.angelPlacement = !CapabilityState.angelPlacement);
        addCapToggle(leftX + 12 + btnW, y, btnW, btnH, "gui.builder.cap.fast",
                () -> CapabilityState.fastPlace, () -> CapabilityState.fastPlace = !CapabilityState.fastPlace);
        y += rowGap;

        addCapToggle(leftX + 6, y, btnW, btnH, "gui.builder.cap.bulldozer",
                () -> CapabilityState.bulldozer, () -> CapabilityState.bulldozer = !CapabilityState.bulldozer);
        addCapToggle(leftX + 12 + btnW, y, btnW, btnH, "gui.builder.cap.replace",
                () -> CapabilityState.replaceMode, () -> CapabilityState.replaceMode = !CapabilityState.replaceMode);
        y += rowGap;

        addCapToggle(leftX + 6, y, btnW, btnH, "gui.builder.cap.force",
                () -> CapabilityState.forcePlace, () -> CapabilityState.forcePlace = !CapabilityState.forcePlace);
        addCapToggle(leftX + 12 + btnW, y, btnW, btnH, "gui.builder.cap.tinker",
                () -> CapabilityState.tinker, () -> CapabilityState.tinker = !CapabilityState.tinker);
        y += rowGap;

        addCapToggle(leftX + 6, y, btnW, btnH, "gui.builder.cap.noupdates",
                () -> CapabilityState.noUpdates, () -> CapabilityState.setNoUpdates(!CapabilityState.noUpdates));
        addCapToggle(leftX + 12 + btnW, y, btnW, btnH, "gui.builder.cap.phantom",
                () -> CapabilityState.phantom, () -> CapabilityState.setPhantom(!CapabilityState.phantom));
    }

    private void initToolsAndMirrorColumn() {
        FirstPersonToolMode.Mode[] modes = FirstPersonToolMode.Mode.values();
        int btnW = (COL_W - 18) / 2;
        int btnH = 20;
        int y = topY + 28;
        int rowGap = 24;

        for (int i = 0; i < modes.length; i++) {
            FirstPersonToolMode.Mode mode = modes[i];
            int col = i % 2;
            int row = i / 2;
            int bx = centerX + 6 + col * (btnW + 6);
            int by = y + row * rowGap;
            boolean active = FirstPersonToolMode.getActive() == mode;
            addDrawableChild(new ContextButton(bx, by, btnW, btnH, Text.translatable(mode.translationKey), active, b -> {
                FirstPersonToolMode.setActive(mode);
                init();
            }));
        }

        // Mirror X / Y / Z row
        int mirrorY = topY + 144;
        int mW = (COL_W - 24) / 3;
        EditorState editor = EditorState.get();
        addDrawableChild(new ContextButton(centerX + 6, mirrorY, mW, 20, Text.literal("X"), editor.mirrorX, b -> {
            MirrorModeManager.toggleX();
            init();
        }));
        addDrawableChild(new ContextButton(centerX + 12 + mW, mirrorY, mW, 20, Text.literal("Y"), editor.mirrorY, b -> {
            MirrorModeManager.toggleY();
            init();
        }));
        addDrawableChild(new ContextButton(centerX + 18 + mW * 2, mirrorY, mW, 20, Text.literal("Z"), editor.mirrorZ, b -> {
            MirrorModeManager.toggleZ();
            init();
        }));

        // Quick Studio / Radial buttons
        int actionY = topY + 178;
        addDrawableChild(new ContextButton(centerX + 6, actionY, COL_W - 12, 20,
                Text.translatable("gui.builder.action.open_studio"), false, b -> {
            close();
            GuiManager.getInstance().openMainGui();
        }));
        addDrawableChild(new ContextButton(centerX + 6, actionY + 24, COL_W - 12, 20,
                Text.translatable("gui.builder.action.open_radial"), false, b -> {
            EditorState.get().radialOpen = true;
            if (client != null) {
                client.setScreen(new EditorRadialScreen(null));
            }
        }));
    }

    private void initFlightAndHotbarColumn() {
        int y = topY + 28;
        int halfW = (COL_W - 18) / 2;

        // Flight speed - / +
        addDrawableChild(new ContextButton(rightX + 6, y + 12, 32, 20, Text.literal("-"), false, b -> {
            FirstPersonToolMode.adjustFlightSpeed(-FirstPersonToolMode.FLIGHT_SPEED_STEP);
            init();
        }));
        addDrawableChild(new ContextButton(rightX + COL_W - 38, y + 12, 32, 20, Text.literal("+"), false, b -> {
            FirstPersonToolMode.adjustFlightSpeed(FirstPersonToolMode.FLIGHT_SPEED_STEP);
            init();
        }));

        // Gamemode quick buttons
        int gmY = y + 54;
        addDrawableChild(new ContextButton(rightX + 6, gmY, halfW, 20,
                Text.translatable("gui.builder.gm.creative"), false, b -> sendGamemode("creative")));
        addDrawableChild(new ContextButton(rightX + 12 + halfW, gmY, halfW, 20,
                Text.translatable("gui.builder.gm.spectator"), false, b -> sendGamemode("spectator")));

        // Hotbar preset swapper
        int hbY = y + 106;
        addDrawableChild(new ContextButton(rightX + 6, hbY + 16, 28, 20, Text.literal("<"), false, b -> {
            FirstPersonToolMode.cycleHotbarPreset(-1);
            init();
        }));
        addDrawableChild(new ContextButton(rightX + COL_W - 34, hbY + 16, 28, 20, Text.literal(">"), false, b -> {
            FirstPersonToolMode.cycleHotbarPreset(1);
            init();
        }));
        addDrawableChild(new ContextButton(rightX + 6, hbY + 44, COL_W - 12, 20,
                Text.translatable("gui.builder.hotbar.apply"), false, b -> {
            int idx = Math.max(0, FirstPersonToolMode.getHotbarPresetIndex());
            FirstPersonToolMode.applyHotbarPreset(idx);
            init();
        }));
    }

    private void addCapToggle(int x, int y, int w, int h, String key, BooleanSupplier state, Runnable toggle) {
        addDrawableChild(new ContextButton(x, y, w, h, Text.translatable(key), state.getAsBoolean(), b -> {
            toggle.run();
            init();
        }));
    }

    private void sendGamemode(String mode) {
        MinecraftClient mc = this.client;
        if (mc != null && mc.player != null && mc.player.networkHandler != null) {
            mc.player.networkHandler.sendChatCommand("gamemode " + mode);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.client == null) return;
        long window = this.client.getWindow().getHandle();
        if (!GuiEventHandler.isBuilderContextKeyHeld(window)) {
            this.close();
        }
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (GuiEventHandler.matchesBuilderContextKey(keyCode, scanCode)) {
            this.close();
            return true;
        }
        return super.keyReleased(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount != 0) {
            int delta = verticalAmount > 0 ? -1 : 1;
            if (mouseX >= rightX && mouseX <= rightX + COL_W) {
                FirstPersonToolMode.cycleHotbarPreset(delta);
            } else {
                FirstPersonToolMode.cycle(delta);
            }
            init();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    /** Suppress Minecraft 1.21.1's Gaussian menu blur so the 1st-person world and cards stay sharp. */
    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, 0x45000000);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);

        drawCard(context, leftX, topY, COL_W, PANEL_H, Text.translatable("gui.builder.section.capabilities"));
        drawCard(context, centerX, topY, COL_W, PANEL_H, Text.translatable("gui.builder.section.tools"));
        drawCard(context, rightX, topY, COL_W, PANEL_H, Text.translatable("gui.builder.section.flight_hotbar"));

        // Mirror sub-header
        context.drawTextWithShadow(this.textRenderer, Text.translatable("gui.builder.section.mirror"),
                centerX + 8, topY + 130, MUTED_COLOR);

        // Flight speed readout
        String speedLabel = Text.translatable("gui.builder.flight_speed",
                String.format("%.1fx", FirstPersonToolMode.getFlightSpeedMultiplier())).getString();
        context.drawCenteredTextWithShadow(this.textRenderer, Text.literal(speedLabel),
                rightX + COL_W / 2, topY + 46, TITLE_COLOR);

        // Gamemode sub-header
        context.drawTextWithShadow(this.textRenderer, Text.translatable("gui.builder.section.gamemode"),
                rightX + 8, topY + 68, MUTED_COLOR);

        // Hotbar preset readout
        context.drawTextWithShadow(this.textRenderer, Text.translatable("gui.builder.section.hotbar"),
                rightX + 8, topY + 120, MUTED_COLOR);
        String presetName = resolveActivePresetName();
        context.drawCenteredTextWithShadow(this.textRenderer, Text.literal(presetName),
                rightX + COL_W / 2, topY + 156, TITLE_COLOR);

        // Bottom hint
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.translatable("gui.builder.context.hint", GuiEventHandler.getBuilderContextKeyName()),
                this.width / 2, topY + PANEL_H + 8, HINT_COLOR);

        super.render(context, mouseX, mouseY, delta);
    }

    private String resolveActivePresetName() {
        List<PalettePresetManager.PalettePreset> presets = PalettePresetManager.getAllPresets();
        if (presets.isEmpty()) {
            return Text.translatable("gui.builder.hotbar.none").getString();
        }
        int idx = FirstPersonToolMode.getHotbarPresetIndex();
        if (idx < 0 || idx >= presets.size()) {
            return presets.get(0).name;
        }
        return presets.get(idx).name;
    }

    private void drawCard(DrawContext context, int x, int y, int w, int h, Text title) {
        context.fill(x, y, x + w, y + h, CARD_BG);
        context.drawBorder(x, y, w, h, CARD_BORDER);
        context.drawTextWithShadow(this.textRenderer, title, x + 8, y + 7, TITLE_COLOR);
        context.fill(x + 6, y + 19, x + w - 6, y + 20, CARD_BORDER);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    /** Crisp dark-themed flat button matching BuildPali's studio palette. */
    private final class ContextButton extends ButtonWidget {
        private final boolean active;

        ContextButton(int x, int y, int width, int height, Text message, boolean active, PressAction onPress) {
            super(x, y, width, height, message, onPress, DEFAULT_NARRATION_SUPPLIER);
            this.active = active;
        }

        @Override
        protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
            int bg = active ? BTN_ACTIVE_BG : (isHovered() ? BTN_HOVER_BG : BTN_BG);
            int border = (active || isHovered()) ? ACCENT_COLOR : BTN_BORDER;
            context.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), bg);
            context.drawBorder(getX(), getY(), getWidth(), getHeight(), border);
            if (active) {
                context.fill(getX() + 1, getY() + 1, getX() + 3, getY() + getHeight() - 1, ACCENT_COLOR);
            }
            int textColor = active ? BTN_ACTIVE_TEXT : BTN_TEXT;
            drawScrollableText(context, BuilderContextMenuScreen.this.textRenderer, 4, textColor);
        }
    }
}
