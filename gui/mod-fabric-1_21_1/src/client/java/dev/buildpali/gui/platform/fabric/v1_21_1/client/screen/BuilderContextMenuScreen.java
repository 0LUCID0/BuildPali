package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.GuiManager;
import dev.buildpali.gui.fabric.GuiEventHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuilderContextMenuWidgets.CapabilityTile;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuilderContextMenuWidgets.FlightSpeedSlider;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuilderContextMenuWidgets.PillButton;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuilderContextMenuWidgets.RadialToolNode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CapabilityState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.FirstPersonToolMode;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle.Token;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.util.MirrorModeManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Compact, resolution-responsive 1st-person Builder Context HUD opened while holding the bound context key.
 * Measures actual text widths so labels never truncate with "..", using clean icon tiles with tooltips when compact.
 */
public class BuilderContextMenuScreen extends Screen implements BuilderContextMenuWidgets.Host {

    private static final int SCRIM_BG = 0x48000000;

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
    public TextRenderer textRenderer() {
        return this.textRenderer;
    }

    @Override
    public void onHoverLabel(Text label) {
        this.hoveredLabel = label;
    }

    @Override
    public void onHoverTooltip(Text tooltip) {
        this.hoveredTooltip = tooltip;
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

        addDrawableChild(new FlightSpeedSlider(this, x, y, sliderW, h));
        x += sliderW + 6;

        addDrawableChild(new PillButton(this, x, y, creativeW, h,
                creativeText, null, null, () -> isGamemode(true), 0, () -> sendGamemode("creative")));
        x += creativeW + 2;

        addDrawableChild(new PillButton(this, x, y, spectatorW, h,
                spectatorText, null, null, () -> isGamemode(false), 0, () -> sendGamemode("spectator")));
        x += spectatorW + 6;

        EditorState editor = EditorState.get();
        addDrawableChild(new PillButton(this, x, y, axisW, h, Text.literal("X"), null, null,
                () -> editor.mirrorX, EditorStyle.axisColor('X'), MirrorModeManager::toggleX));
        x += axisW + 2;
        addDrawableChild(new PillButton(this, x, y, axisW, h, Text.literal("Y"), null, null,
                () -> editor.mirrorY, EditorStyle.axisColor('Y'), MirrorModeManager::toggleY));
        x += axisW + 2;
        addDrawableChild(new PillButton(this, x, y, axisW, h, Text.literal("Z"), null, null,
                () -> editor.mirrorZ, EditorStyle.axisColor('Z'), MirrorModeManager::toggleZ));

        int studioX = topBarX + topBarW - 5 - studioW;
        addDrawableChild(new PillButton(this, studioX, y, studioW, h,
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
            addDrawableChild(new CapabilityTile(this, tx, ty, capTileW, capTileH,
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
            addDrawableChild(new RadialToolNode(this, nx, ny, nodeW, nodeH, mode, iconForMode(mode)));
        }
    }

    private void initHotbarWidgets() {
        int btnY = hotbarY + 3;
        Text applyText = Text.translatable("gui.builder.hotbar.apply");
        int applyW = this.textRenderer.getWidth(applyText) + 10;

        addDrawableChild(new PillButton(this, hotbarX + 5, btnY, 16, 14, Text.empty(), null,
                GuiIconResources.CHEVRON_LEFT, () -> false, 0,
                () -> FirstPersonToolMode.cycleHotbarPreset(-1)));

        addDrawableChild(new PillButton(this, hotbarX + hotbarW - applyW - 25, btnY, 16, 14, Text.empty(), null,
                GuiIconResources.CHEVRON_RIGHT, () -> false, 0,
                () -> FirstPersonToolMode.cycleHotbarPreset(1)));

        addDrawableChild(new PillButton(this, hotbarX + hotbarW - applyW - 5, btnY, applyW, 14,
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

        int surface = BuilderContextMenuWidgets.surfaceBg();
        int border = BuilderContextMenuWidgets.borderDefault();

        // Top utility dock
        context.fill(topBarX, topBarY, topBarX + topBarW, topBarY + TOP_BAR_H, surface);
        context.drawBorder(topBarX, topBarY, topBarW, TOP_BAR_H, border);

        // Left capabilities header
        if (capGridY >= topBarY + TOP_BAR_H + 12) {
            Text capTitle = Text.translatable("gui.builder.section.capabilities");
            int cw = this.textRenderer.getWidth(capTitle);
            context.fill(capGridX - 2, capGridY - 12, capGridX + cw + 4, capGridY - 1, surface);
            context.drawText(this.textRenderer, capTitle,
                    capGridX + 1, capGridY - 10, BuilderContextMenuWidgets.textMuted(), !EditorStyle.isLightTheme());
        }

        // Bottom hotbar swapper panel + actual block items
        BuilderContextMenuWidgets.renderHotbarSwapper(context, this.textRenderer,
                hotbarX, hotbarY, hotbarW, HOTBAR_H,
                hotbarSlotsX, hotbarSlotsY, HOTBAR_SLOT_SIZE, HOTBAR_SLOT_GAP);

        // Render widgets (populates hoveredLabel & hoveredTooltip)
        super.render(context, mouseX, mouseY, delta);

        // Radial center hub drawn after widgets' hoveredLabel is updated
        BuilderContextMenuWidgets.renderRadialCenterHub(context, this.textRenderer, hoveredLabel,
                iconForMode(FirstPersonToolMode.getActive()),
                wheelCx, wheelCy, radialRx, radialRy, nodeW, nodeH);

        // Bottom keybind hint pill cleanly above vanilla hotbar
        Text hintText = Text.translatable("gui.builder.context.hint", GuiEventHandler.getBuilderContextKeyName());
        int hintW = this.textRenderer.getWidth(hintText);
        int hintX = (this.width - hintW) / 2;
        int hintY = this.height - 32;
        context.fill(hintX - 5, hintY - 2, hintX + hintW + 5, hintY + 10, surface);
        context.drawBorder(hintX - 5, hintY - 2, hintW + 10, 12, border);
        context.drawText(this.textRenderer, hintText,
                hintX, hintY, BuilderContextMenuWidgets.textPrimary(), !EditorStyle.isLightTheme());

        // Crisp floating tooltip for icon-only controls
        if (!hoveredTooltip.getString().isEmpty()) {
            context.drawTooltip(this.textRenderer, hoveredTooltip, mouseX, mouseY);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
