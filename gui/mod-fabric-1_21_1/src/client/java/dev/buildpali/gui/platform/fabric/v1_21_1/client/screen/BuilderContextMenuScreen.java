package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.GuiManager;
import dev.buildpali.gui.fabric.GuiEventHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.creative.PalettePresetManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.FirstPersonToolMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorFixedColors;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager;
import net.minecraft.block.Block;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.narration.NarrationMessageBuilder;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Compact, resolution-responsive 1st-person Builder Context HUD opened while holding the bound context key.
 * Measures actual text widths so labels never truncate with "..", using clean icon tiles with tooltips when compact.
 */
public class BuilderContextMenuScreen extends Screen {

    private static final int SCRIM_BG = 0x4806080E;
    private static final int SURFACE_BG = 0xE611151E;
    private static final int SURFACE_ALT_BG = 0xE6171C28;
    private static final int BORDER_DEFAULT = 0xFF283244;
    private static final int BORDER_HOVER = 0xFF60A5FA;

    private static final int CAP_ON_BG = 0xE612281D;
    private static final int CAP_ON_BORDER = 0xFF22C55E;
    private static final int CAP_ON_ICON = 0xFF4ADE80;

    private static final int TOOL_ON_BG = 0xE8162D4C;
    private static final int TEXT_PRIMARY = 0xFFF1F5F9;
    private static final int TEXT_MUTED = 0xFF94A3B8;
    private static final int TEXT_HINT = 0xFFCBD5E1;

    private static final int TOP_BAR_H = 22;
    private static final int HOTBAR_SLOT_SIZE = 18;
    private static final int HOTBAR_SLOT_GAP = 2;
    private static final int HOTBAR_H = 40;

    private int topBarX;
    private int topBarY;
    private int topBarW;
    private int topSliderW;
    private int topCreativeW;
    private int topSpectatorW;
    private int topStudioW;
    private boolean topIconOnlyStudio;

    private int capGridX;
    private int capGridY;
    private int capTileW;
    private int capTileH;
    private int capGap;

    private int wheelCx;
    private int wheelCy;
    private int radialRx;
    private int radialRy;
    private int nodeW;
    private int nodeH;

    private int hotbarX;
    private int hotbarY;
    private int hotbarW;
    private int hotbarSlotsX;
    private int hotbarSlotsY;

    private Text hoveredLabel = Text.empty();
    private Text hoveredTooltip = Text.empty();

    public BuilderContextMenuScreen() {
        super(Text.translatable("gui.builder.context.title"));
    }

    @Override
    protected void init() {
        FirstPersonToolMode.syncFromPlayerAbilities(this.client);
        this.clearChildren();
        computeLayout();
        initTopBarWidgets();
        initCapabilityTiles();
        initRadialToolNodes();
        initHotbarWidgets();
    }

    private void computeLayout() {
        Text creativeText = Text.translatable("gui.builder.gm.creative");
        Text spectatorText = Text.translatable("gui.builder.gm.spectator");
        Text studioText = Text.translatable("gui.builder.action.open_studio");
        this.topCreativeW = this.textRenderer.getWidth(creativeText) + 10;
        this.topSpectatorW = this.textRenderer.getWidth(spectatorText) + 10;
        int axesTotalW = 16 * 3 + 4;
        int fullStudioW = this.textRenderer.getWidth(studioText) + 24;
        int maxTopW = Math.min(480, this.width - 16);
        this.topIconOnlyStudio = (maxTopW - 10 - (this.topCreativeW + this.topSpectatorW + axesTotalW + fullStudioW + 22)) < 58;
        this.topStudioW = this.topIconOnlyStudio ? 20 : fullStudioW;
        int fixedRightW = this.topStudioW + axesTotalW + this.topCreativeW + this.topSpectatorW + 18;
        int availSliderW = Math.max(54, maxTopW - 10 - fixedRightW);
        this.topSliderW = Math.max(58, Math.min(92, availSliderW));
        this.topBarW = Math.min(this.width - 16, this.topSliderW + fixedRightW + 10);
        this.topBarX = (this.width - this.topBarW) / 2;
        this.topBarY = 8;

        int slotsTotalW = 9 * HOTBAR_SLOT_SIZE + 8 * HOTBAR_SLOT_GAP;
        this.hotbarW = Math.min(this.width - 16, Math.max(slotsTotalW + 16, 224));
        this.hotbarX = (this.width - this.hotbarW) / 2;
        this.hotbarY = this.height - HOTBAR_H - 36;
        this.hotbarSlotsX = this.hotbarX + (this.hotbarW - slotsTotalW) / 2;
        this.hotbarSlotsY = this.hotbarY + 19;

        int midTop = this.topBarY + TOP_BAR_H + 6;
        int midBottom = this.hotbarY - 6;
        int availH = Math.max(110, midBottom - midTop);

        // Capability tiles: crisp 26x(20..24) icon tiles with hover tooltip (never clipped text)
        this.capGap = 3;
        this.capTileW = 26;
        this.capTileH = Math.max(20, Math.min(25, (availH - 12 - this.capGap * 4) / 5));

        int capGridW = this.capTileW * 2 + this.capGap;
        int capGridH = this.capTileH * 5 + this.capGap * 4;
        this.capGridY = midTop + Math.max(10, (availH - capGridH) / 2);

        // Size radial tool nodes from actual longest localized mode name so they never clip
        int maxModeTextW = 0;
        for (FirstPersonToolMode.Mode mode : FirstPersonToolMode.Mode.values()) {
            int tw = this.textRenderer.getWidth(Text.translatable(mode.translationKey));
            if (tw > maxModeTextW) {
                maxModeTextW = tw;
            }
        }
        this.nodeW = Math.max(48, maxModeTextW + 10);
        this.nodeH = availH < 156 ? 25 : 28;
        this.radialRy = Math.max(36, Math.min(52, (availH - this.nodeH) / 2 - 3));

        int minLeftBound = 10 + capGridW + 12;
        int rightBound = this.width - 10;
        int availWheelW = Math.max(150, rightBound - minLeftBound);
        this.radialRx = Math.max(48, Math.min(72, (availWheelW - this.nodeW) / 2 - 4));

        int desiredCx = this.width / 2;
        int minCx = minLeftBound + this.radialRx + this.nodeW / 2;
        int maxCx = rightBound - this.radialRx - this.nodeW / 2;
        this.wheelCx = (minCx <= maxCx)
                ? Math.max(minCx, Math.min(maxCx, desiredCx))
                : (minLeftBound + rightBound) / 2;
        this.wheelCy = midTop + availH / 2;
        this.capGridX = Math.max(10, this.wheelCx - this.radialRx - this.nodeW / 2 - capGridW - 16);
    }

    private void initTopBarWidgets() {
        int x = topBarX + 5;
        int y = topBarY + 3;
        int h = 16;

        Text creativeText = Text.translatable("gui.builder.gm.creative");
        Text spectatorText = Text.translatable("gui.builder.gm.spectator");
        Text studioText = Text.translatable("gui.builder.action.open_studio");

        int creativeW = this.topCreativeW;
        int spectatorW = this.topSpectatorW;
        int axisW = 16;
        boolean iconOnlyStudio = this.topIconOnlyStudio;
        int studioW = this.topStudioW;
        int sliderW = this.topSliderW;

        addDrawableChild(new FlightSpeedSlider(x, y, sliderW, h));
        x += sliderW + 6;

        addDrawableChild(new PillButton(x, y, creativeW, h,
                creativeText, null, null, () -> isGamemode(true), 0, () -> sendGamemode("creative")));
        x += creativeW + 2;

        addDrawableChild(new PillButton(x, y, spectatorW, h,
                spectatorText, null, null, () -> isGamemode(false), 0, () -> sendGamemode("spectator")));
        x += spectatorW + 6;

        EditorState editor = EditorState.get();
        addDrawableChild(new PillButton(x, y, axisW, h, Text.literal("X"), null, null,
                () -> editor.mirrorX, EditorFixedColors.Overlay3D.AXIS_X_RED, MirrorModeManager::toggleX));
        x += axisW + 2;
        addDrawableChild(new PillButton(x, y, axisW, h, Text.literal("Y"), null, null,
                () -> editor.mirrorY, EditorFixedColors.Overlay3D.AXIS_Y_GREEN, MirrorModeManager::toggleY));
        x += axisW + 2;
        addDrawableChild(new PillButton(x, y, axisW, h, Text.literal("Z"), null, null,
                () -> editor.mirrorZ, EditorFixedColors.Overlay3D.AXIS_Z_BLUE, MirrorModeManager::toggleZ));

        int studioX = topBarX + topBarW - 5 - studioW;
        addDrawableChild(new PillButton(studioX, y, studioW, h,
                iconOnlyStudio ? Text.empty() : studioText,
                iconOnlyStudio ? studioText : null,
                GuiIconResources.TOOLS, () -> false, 0, () -> {
            close();
            GuiManager.getInstance().openMainGui();
        }));
    }

    private void initCapabilityTiles() {
        record CapDef(String key, Identifier icon, BooleanSupplier state, Runnable toggle) {}
        List<CapDef> caps = List.of(
                new CapDef("gui.builder.cap.noclip", GuiIconResources.icon16("wall_pass_arrow"),
                        () -> CapabilityState.noClip, () -> CapabilityState.setNoClip(!CapabilityState.noClip)),
                new CapDef("gui.builder.cap.reach", GuiIconResources.icon16("target_ray"),
                        () -> CapabilityState.infiniteReach, () -> CapabilityState.setInfiniteReach(!CapabilityState.infiniteReach)),
                new CapDef("gui.builder.cap.angel", GuiIconResources.icon16("winged_block"),
                        () -> CapabilityState.angelPlacement, () -> CapabilityState.angelPlacement = !CapabilityState.angelPlacement),
                new CapDef("gui.builder.cap.fast", GuiIconResources.icon16("speed_block"),
                        () -> CapabilityState.fastPlace, () -> CapabilityState.fastPlace = !CapabilityState.fastPlace),
                new CapDef("gui.builder.cap.bulldozer", GuiIconResources.icon16("cracked_block"),
                        () -> CapabilityState.bulldozer, () -> CapabilityState.bulldozer = !CapabilityState.bulldozer),
                new CapDef("gui.builder.cap.replace", GuiIconResources.icon16("block_to_block"),
                        () -> CapabilityState.replaceMode, () -> CapabilityState.replaceMode = !CapabilityState.replaceMode),
                new CapDef("gui.builder.cap.force", GuiIconResources.icon16("alert_block"),
                        () -> CapabilityState.forcePlace, () -> CapabilityState.forcePlace = !CapabilityState.forcePlace),
                new CapDef("gui.builder.cap.tinker", GuiIconResources.icon16("curved_arrow_block"),
                        () -> CapabilityState.tinker, () -> CapabilityState.tinker = !CapabilityState.tinker),
                new CapDef("gui.builder.cap.noupdates", GuiIconResources.icon16("block_pause"),
                        () -> CapabilityState.noUpdates, () -> CapabilityState.setNoUpdates(!CapabilityState.noUpdates)),
                new CapDef("gui.builder.cap.phantom", GuiIconResources.icon16("ghost"),
                        () -> CapabilityState.phantom, () -> CapabilityState.setPhantom(!CapabilityState.phantom))
        );

        for (int i = 0; i < caps.size(); i++) {
            CapDef cap = caps.get(i);
            int col = i % 2;
            int row = i / 2;
            int tx = capGridX + col * (capTileW + capGap);
            int ty = capGridY + row * (capTileH + capGap);
            addDrawableChild(new CapabilityTile(tx, ty, capTileW, capTileH,
                    Text.translatable(cap.key), cap.icon, cap.state, cap.toggle));
        }
    }

    private void initRadialToolNodes() {
        FirstPersonToolMode.Mode[] modes = FirstPersonToolMode.Mode.values();
        for (int i = 0; i < modes.length; i++) {
            FirstPersonToolMode.Mode mode = modes[i];
            double angle = Math.toRadians(-90.0 + i * (360.0 / modes.length));
            int nx = (int) Math.round(wheelCx + Math.cos(angle) * radialRx) - nodeW / 2;
            int ny = (int) Math.round(wheelCy + Math.sin(angle) * radialRy) - nodeH / 2;
            addDrawableChild(new RadialToolNode(nx, ny, nodeW, nodeH, mode, iconForMode(mode)));
        }
    }

    private void initHotbarWidgets() {
        int btnY = hotbarY + 3;
        Text applyText = Text.translatable("gui.builder.hotbar.apply");
        int applyW = this.textRenderer.getWidth(applyText) + 10;

        addDrawableChild(new PillButton(hotbarX + 5, btnY, 16, 14, Text.empty(), null,
                GuiIconResources.CHEVRON_LEFT, () -> false, 0,
                () -> FirstPersonToolMode.cycleHotbarPreset(-1)));

        addDrawableChild(new PillButton(hotbarX + hotbarW - applyW - 25, btnY, 16, 14, Text.empty(), null,
                GuiIconResources.CHEVRON_RIGHT, () -> false, 0,
                () -> FirstPersonToolMode.cycleHotbarPreset(1)));

        addDrawableChild(new PillButton(hotbarX + hotbarW - applyW - 5, btnY, applyW, 14,
                applyText, null, null, () -> false, 0, () -> {
            int idx = Math.max(0, FirstPersonToolMode.getHotbarPresetIndex());
            FirstPersonToolMode.applyHotbarPreset(idx);
        }));
    }

    private static Identifier iconForMode(FirstPersonToolMode.Mode mode) {
        return switch (mode) {
            case NONE -> GuiIconResources.DESELECT;
            case SCULPT -> GuiIconResources.icon16("sculpt");
            case GRAB -> GuiIconResources.icon16("selection");
            case MOVE -> GuiIconResources.MOVE;
            case CLONE -> GuiIconResources.CLIPBOARD;
            case STACK -> GuiIconResources.STACK;
            case EXTRUDE -> GuiIconResources.EXTRUDE;
            case ERASE -> GuiIconResources.CLEAR;
        };
    }

    private boolean isGamemode(boolean creative) {
        MinecraftClient mc = this.client;
        if (mc == null || mc.player == null) return false;
        return creative ? mc.player.isCreative() : mc.player.isSpectator();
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
            if (mouseY >= hotbarY - 4) {
                FirstPersonToolMode.cycleHotbarPreset(delta);
            } else {
                FirstPersonToolMode.cycle(delta);
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0 && mouseX >= hotbarX && mouseX <= hotbarX + hotbarW
                && mouseY >= hotbarSlotsY - 2 && mouseY <= hotbarSlotsY + HOTBAR_SLOT_SIZE + 2) {
            int idx = Math.max(0, FirstPersonToolMode.getHotbarPresetIndex());
            FirstPersonToolMode.applyHotbarPreset(idx);
            return true;
        }
        return false;
    }

    /** Suppress Minecraft 1.21.1's Gaussian menu blur so the 1st-person world stays crisp. */
    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, SCRIM_BG);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.hoveredLabel = Text.empty();
        this.hoveredTooltip = Text.empty();
        this.renderBackground(context, mouseX, mouseY, delta);

        // Top utility dock
        context.fill(topBarX, topBarY, topBarX + topBarW, topBarY + TOP_BAR_H, SURFACE_BG);
        context.drawBorder(topBarX, topBarY, topBarW, TOP_BAR_H, BORDER_DEFAULT);

        // Left capabilities header
        if (capGridY >= topBarY + TOP_BAR_H + 12) {
            context.drawTextWithShadow(this.textRenderer,
                    Text.translatable("gui.builder.section.capabilities"),
                    capGridX + 1, capGridY - 10, TEXT_MUTED);
        }

        // Bottom hotbar swapper panel + actual block items
        renderHotbarSwapper(context);

        // Render widgets (populates hoveredLabel & hoveredTooltip)
        super.render(context, mouseX, mouseY, delta);

        // Radial center hub drawn after widgets' hoveredLabel is updated
        renderRadialCenterHub(context);

        // Bottom keybind hint cleanly above vanilla hotbar
        context.drawCenteredTextWithShadow(this.textRenderer,
                Text.translatable("gui.builder.context.hint", GuiEventHandler.getBuilderContextKeyName()),
                this.width / 2, this.height - 32, TEXT_HINT);

        // Crisp floating tooltip for icon-only controls
        if (!hoveredTooltip.getString().isEmpty()) {
            context.drawTooltip(this.textRenderer, hoveredTooltip, mouseX, mouseY);
        }
    }

    private void renderRadialCenterHub(DrawContext context) {
        FirstPersonToolMode.Mode active = FirstPersonToolMode.getActive();
        Text hubText = !hoveredLabel.getString().isEmpty()
                ? hoveredLabel
                : Text.translatable(active.translationKey);
        int textW = this.textRenderer.getWidth(hubText);
        int hubW = Math.max(60, textW + 14);
        int hubH = 30;
        int hx = wheelCx - hubW / 2;
        int hy = wheelCy - hubH / 2;
        int accent = EditorStyle.get(EditorStyle.Token.ACCENT);

        // Subtle cross guide lines
        context.fill(wheelCx - radialRx + nodeW / 2, wheelCy, wheelCx + radialRx - nodeW / 2, wheelCy + 1, 0x2E38455C);
        context.fill(wheelCx, wheelCy - radialRy + nodeH / 2, wheelCx + 1, wheelCy + radialRy - nodeH / 2, 0x2E38455C);

        context.fill(hx, hy, hx + hubW, hy + hubH, SURFACE_ALT_BG);
        context.drawBorder(hx, hy, hubW, hubH, active != FirstPersonToolMode.Mode.NONE ? accent : BORDER_DEFAULT);

        GuiIconResources.draw(context, iconForMode(active), wheelCx - 8, hy + 2,
                active != FirstPersonToolMode.Mode.NONE ? accent : TEXT_PRIMARY);

        context.drawCenteredTextWithShadow(this.textRenderer, hubText, wheelCx, hy + 19, TEXT_PRIMARY);
    }

    private void renderHotbarSwapper(DrawContext context) {
        context.fill(hotbarX, hotbarY, hotbarX + hotbarW, hotbarY + HOTBAR_H, SURFACE_BG);
        context.drawBorder(hotbarX, hotbarY, hotbarW, HOTBAR_H, BORDER_DEFAULT);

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

        int applyW = this.textRenderer.getWidth(Text.translatable("gui.builder.hotbar.apply")) + 10;
        int titleAreaLeft = hotbarX + 24;
        int titleAreaRight = hotbarX + hotbarW - applyW - 28;
        int titleCenterX = (titleAreaLeft + titleAreaRight) / 2;
        int maxTitleW = Math.max(40, titleAreaRight - titleAreaLeft - 4);
        String fittedTitle = this.textRenderer.getWidth(title) <= maxTitleW
                ? title
                : this.textRenderer.trimToWidth(title, maxTitleW);
        context.drawCenteredTextWithShadow(this.textRenderer, Text.literal(fittedTitle),
                titleCenterX, hotbarY + 6, TEXT_PRIMARY);

        List<Block> blocks = activePreset != null ? activePreset.getBlocks() : List.of();
        for (int slot = 0; slot < 9; slot++) {
            int sx = hotbarSlotsX + slot * (HOTBAR_SLOT_SIZE + HOTBAR_SLOT_GAP);
            int sy = hotbarSlotsY;
            context.fill(sx, sy, sx + HOTBAR_SLOT_SIZE, sy + HOTBAR_SLOT_SIZE, 0xFF0B0E14);
            context.drawBorder(sx, sy, HOTBAR_SLOT_SIZE, HOTBAR_SLOT_SIZE, 0xFF2B3547);

            if (slot < blocks.size() && blocks.get(slot) != null) {
                ItemStack stack = new ItemStack(blocks.get(slot).asItem());
                if (!stack.isEmpty()) {
                    context.drawItem(stack, sx + 1, sy + 1);
                }
            }
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    /** Draggable flight speed slider (0.5x to 5.0x). */
    private final class FlightSpeedSlider extends ClickableWidget {
        private boolean dragging = false;

        FlightSpeedSlider(int x, int y, int width, int height) {
            super(x, y, width, height, Text.empty());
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
            int accent = EditorStyle.get(EditorStyle.Token.ACCENT);

            context.fill(x, y, x + w, y + h, 0xFF0D1119);
            context.drawBorder(x, y, w, h, (isHovered() || dragging) ? BORDER_HOVER : BORDER_DEFAULT);

            float min = FirstPersonToolMode.MIN_FLIGHT_SPEED;
            float max = FirstPersonToolMode.MAX_FLIGHT_SPEED;
            float current = FirstPersonToolMode.getFlightSpeedMultiplier();
            float ratio = (current - min) / (max - min);
            int fillW = Math.max(2, Math.round((w - 4) * ratio));

            context.fill(x + 2, y + 2, x + 2 + fillW, y + h - 2, (accent & 0x00FFFFFF) | 0x66000000);
            int knobX = Math.min(x + w - 4, Math.max(x + 2, x + 2 + fillW - 2));
            context.fill(knobX, y + 1, knobX + 2, y + h - 1, accent);

            String label = String.format("%.1fx", current);
            context.drawCenteredTextWithShadow(BuilderContextMenuScreen.this.textRenderer,
                    Text.literal(label), x + w / 2, y + (h - 8) / 2, TEXT_PRIMARY);
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }
    }

    /** Compact top/bottom pill button supporting optional icon, tooltip, and custom active highlight color. */
    private final class PillButton extends ClickableWidget {
        private final Text tooltip;
        private final Identifier icon;
        private final BooleanSupplier activeSupplier;
        private final int customAccent;
        private final Runnable onPress;

        PillButton(int x, int y, int width, int height, Text message, Text tooltip, Identifier icon,
                   BooleanSupplier activeSupplier, int customAccent, Runnable onPress) {
            super(x, y, width, height, message);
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
            int accent = customAccent != 0 ? customAccent : EditorStyle.get(EditorStyle.Token.ACCENT);
            int bg = active ? ((accent & 0x00FFFFFF) | 0x44000000) : (isHovered() ? 0xFF222A3A : 0xFF171C27);
            int border = active ? accent : (isHovered() ? BORDER_HOVER : BORDER_DEFAULT);

            context.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), bg);
            context.drawBorder(getX(), getY(), getWidth(), getHeight(), border);

            int textColor = active ? TEXT_PRIMARY : 0xFFD0D8E8;
            String msg = getMessage().getString();
            if (icon != null && msg.isEmpty()) {
                GuiIconResources.drawCentered(context, icon, getX(), getY(), getWidth(), getHeight(), textColor);
            } else if (icon != null) {
                GuiIconResources.draw(context, icon, getX() + 3, getY() + (getHeight() - 16) / 2, textColor);
                context.drawTextWithShadow(BuilderContextMenuScreen.this.textRenderer, getMessage(),
                        getX() + 21, getY() + (getHeight() - 8) / 2, textColor);
            } else {
                context.drawCenteredTextWithShadow(BuilderContextMenuScreen.this.textRenderer, getMessage(),
                        getX() + getWidth() / 2, getY() + (getHeight() - 8) / 2, textColor);
            }

            if (isHovered() && tooltip != null && !tooltip.getString().isEmpty()) {
                BuilderContextMenuScreen.this.hoveredTooltip = tooltip;
            }
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }
    }

    /** Left-rail capability icon tile with Axiom-style emerald green active tint and hover tooltip. */
    private final class CapabilityTile extends ClickableWidget {
        private final Identifier icon;
        private final BooleanSupplier stateSupplier;
        private final Runnable toggle;

        CapabilityTile(int x, int y, int width, int height, Text label, Identifier icon,
                       BooleanSupplier stateSupplier, Runnable toggle) {
            super(x, y, width, height, label);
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
            int bg = active ? CAP_ON_BG : (isHovered() ? 0xE61B2230 : SURFACE_BG);
            int border = active ? CAP_ON_BORDER : (isHovered() ? BORDER_HOVER : BORDER_DEFAULT);
            int iconColor = active ? CAP_ON_ICON : (isHovered() ? TEXT_PRIMARY : TEXT_MUTED);

            context.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), bg);
            context.drawBorder(getX(), getY(), getWidth(), getHeight(), border);

            int dotColor = active ? CAP_ON_ICON : 0xFF3A4458;
            context.fill(getX() + getWidth() - 5, getY() + 3, getX() + getWidth() - 3, getY() + 5, dotColor);

            GuiIconResources.drawCentered(context, icon, getX(), getY(), getWidth(), getHeight(), iconColor);

            if (isHovered()) {
                BuilderContextMenuScreen.this.hoveredLabel = getMessage();
                BuilderContextMenuScreen.this.hoveredTooltip = getMessage();
            }
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }
    }

    /** Radial tool wheel node sized to fit its full localized label without truncation. */
    private final class RadialToolNode extends ClickableWidget {
        private final FirstPersonToolMode.Mode mode;
        private final Identifier icon;

        RadialToolNode(int x, int y, int width, int height, FirstPersonToolMode.Mode mode, Identifier icon) {
            super(x, y, width, height, Text.translatable(mode.translationKey));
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
            int accent = EditorStyle.get(EditorStyle.Token.ACCENT);
            int bg = active ? TOOL_ON_BG : (isHovered() ? 0xE61E2636 : SURFACE_BG);
            int border = active ? accent : (isHovered() ? BORDER_HOVER : BORDER_DEFAULT);
            int iconColor = active ? TEXT_PRIMARY : (isHovered() ? BORDER_HOVER : TEXT_MUTED);

            context.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), bg);
            context.drawBorder(getX(), getY(), getWidth(), getHeight(), border);
            if (active) {
                context.fill(getX() + 1, getY() + 1, getX() + getWidth() - 1, getY() + 3, accent);
            }

            int iconY = getHeight() <= 25 ? getY() + 1 : getY() + 2;
            GuiIconResources.draw(context, icon, getX() + (getWidth() - 16) / 2, iconY, iconColor);

            int textY = getY() + getHeight() - 9;
            context.drawCenteredTextWithShadow(BuilderContextMenuScreen.this.textRenderer,
                    getMessage(), getX() + getWidth() / 2, textY,
                    active ? TEXT_PRIMARY : TEXT_HINT);

            if (isHovered()) {
                BuilderContextMenuScreen.this.hoveredLabel = getMessage();
            }
        }

        @Override
        protected void appendClickableNarrations(NarrationMessageBuilder builder) {
            appendDefaultNarrations(builder);
        }
    }
}
