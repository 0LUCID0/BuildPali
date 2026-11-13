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
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Axiom-style 1st-person Builder Context Menu opened while holding Left Alt.
 * Exposes CapabilityState toggles, 1st-person tool modes, mirror axes,
 * flight speed, gamemode quick switch, and hotbar palette preset swapping.
 */
public class BuilderContextMenuScreen extends Screen {

    private static final int CARD_BG = 0xD912151C;
    private static final int CARD_BORDER = 0xFF2B3242;
    private static final int TITLE_COLOR = 0xFFE6ECF5;
    private static final int MUTED_COLOR = 0xFF93A0B8;
    private static final int ACCENT_COLOR = 0xFF4A9EFF;

    private static final int PANEL_W = 548;
    private static final int PANEL_H = 264;
    private static final int COL_W = 172;
    private static final int COL_GAP = 16;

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
            Text label = formatToggleLabel(Text.translatable(mode.translationKey).getString(), active);
            addDrawableChild(ButtonWidget.builder(label, b -> {
                FirstPersonToolMode.setActive(mode);
                init();
            }).dimensions(bx, by, btnW, btnH).build());
        }

        // Mirror X / Y / Z row
        int mirrorY = topY + 148;
        int mW = (COL_W - 24) / 3;
        EditorState editor = EditorState.get();
        addDrawableChild(ButtonWidget.builder(formatToggleLabel("X", editor.mirrorX), b -> {
            MirrorModeManager.toggleX();
            init();
        }).dimensions(centerX + 6, mirrorY, mW, 20).build());

        addDrawableChild(ButtonWidget.builder(formatToggleLabel("Y", editor.mirrorY), b -> {
            MirrorModeManager.toggleY();
            init();
        }).dimensions(centerX + 12 + mW, mirrorY, mW, 20).build());

        addDrawableChild(ButtonWidget.builder(formatToggleLabel("Z", editor.mirrorZ), b -> {
            MirrorModeManager.toggleZ();
            init();
        }).dimensions(centerX + 18 + mW * 2, mirrorY, mW, 20).build());

        // Quick Studio / Radial buttons
        int actionY = topY + 180;
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.builder.action.open_studio"), b -> {
            close();
            GuiManager.getInstance().openMainGui();
        }).dimensions(centerX + 6, actionY, COL_W - 12, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.builder.action.open_radial"), b -> {
            EditorState.get().radialOpen = true;
            if (client != null) {
                client.setScreen(new EditorRadialScreen(null));
            }
        }).dimensions(centerX + 6, actionY + 24, COL_W - 12, 20).build());
    }

    private void initFlightAndHotbarColumn() {
        int y = topY + 28;
        int halfW = (COL_W - 18) / 2;

        // Flight speed - / +
        addDrawableChild(ButtonWidget.builder(Text.literal("-"), b -> {
            FirstPersonToolMode.adjustFlightSpeed(-FirstPersonToolMode.FLIGHT_SPEED_STEP);
            init();
        }).dimensions(rightX + 6, y + 14, 34, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("+"), b -> {
            FirstPersonToolMode.adjustFlightSpeed(FirstPersonToolMode.FLIGHT_SPEED_STEP);
            init();
        }).dimensions(rightX + COL_W - 40, y + 14, 34, 20).build());

        // Gamemode quick buttons
        int gmY = y + 54;
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.builder.gm.creative"), b -> sendGamemode("creative"))
                .dimensions(rightX + 6, gmY, halfW, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.builder.gm.spectator"), b -> sendGamemode("spectator"))
                .dimensions(rightX + 12 + halfW, gmY, halfW, 20).build());

        // Hotbar preset swapper
        int hbY = y + 104;
        addDrawableChild(ButtonWidget.builder(Text.literal("<"), b -> {
            FirstPersonToolMode.cycleHotbarPreset(-1);
            init();
        }).dimensions(rightX + 6, hbY + 16, 28, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal(">"), b -> {
            FirstPersonToolMode.cycleHotbarPreset(1);
            init();
        }).dimensions(rightX + COL_W - 34, hbY + 16, 28, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.translatable("gui.builder.hotbar.apply"), b -> {
            int idx = Math.max(0, FirstPersonToolMode.getHotbarPresetIndex());
            FirstPersonToolMode.applyHotbarPreset(idx);
            init();
        }).dimensions(rightX + 6, hbY + 42, COL_W - 12, 20).build());
    }

    private void addCapToggle(int x, int y, int w, int h, String key, BooleanSupplier state, Runnable toggle) {
        Text label = formatToggleLabel(Text.translatable(key).getString(), state.getAsBoolean());
        addDrawableChild(ButtonWidget.builder(label, b -> {
            toggle.run();
            init();
        }).dimensions(x, y, w, h).build());
    }

    private static Text formatToggleLabel(String base, boolean active) {
        return active ? Text.literal("[*] " + base).styled(s -> s.withColor(ACCENT_COLOR))
                      : Text.literal(base);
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

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // Semi-transparent backdrop without heavy blur so the 1st-person world stays readable
        context.fill(0, 0, this.width, this.height, 0x55000000);

        drawCard(context, leftX, topY, COL_W, PANEL_H, Text.translatable("gui.builder.section.capabilities"));
        drawCard(context, centerX, topY, COL_W, PANEL_H, Text.translatable("gui.builder.section.tools"));
        drawCard(context, rightX, topY, COL_W, PANEL_H, Text.translatable("gui.builder.section.flight_hotbar"));

        // Mirror sub-header
        context.drawTextWithShadow(this.textRenderer, Text.translatable("gui.builder.section.mirror"),
                centerX + 8, topY + 134, MUTED_COLOR);

        // Flight speed readout
        String speedLabel = Text.translatable("gui.builder.flight_speed",
                String.format("%.1fx", FirstPersonToolMode.getFlightSpeedMultiplier())).getString();
        context.drawCenteredTextWithShadow(this.textRenderer, Text.literal(speedLabel),
                rightX + COL_W / 2, topY + 48, TITLE_COLOR);

        // Gamemode sub-header
        context.drawTextWithShadow(this.textRenderer, Text.translatable("gui.builder.section.gamemode"),
                rightX + 8, topY + 70, MUTED_COLOR);

        // Hotbar preset readout
        context.drawTextWithShadow(this.textRenderer, Text.translatable("gui.builder.section.hotbar"),
                rightX + 8, topY + 120, MUTED_COLOR);
        String presetName = resolveActivePresetName();
        context.drawCenteredTextWithShadow(this.textRenderer, Text.literal(presetName),
                rightX + COL_W / 2, topY + 154, TITLE_COLOR);

        // Bottom hint
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.translatable("gui.builder.context.hint", GuiEventHandler.getBuilderContextKeyName()),
                this.width / 2, topY + PANEL_H + 8, MUTED_COLOR);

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
        context.drawTextWithShadow(this.textRenderer, title, x + 8, y + 8, TITLE_COLOR);
        context.fill(x + 6, y + 20, x + w - 6, y + 21, CARD_BORDER);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
