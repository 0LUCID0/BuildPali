package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.camera.EditorCameraManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.GuiIconResources;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.view.BPViewBuilder.*;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.UserFontManager;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;

/**
 * UI panel for 3D voxel text generation tool.
 */
public final class TextToolPanelView {

    private TextToolPanelView() {}

    /** The text tool's options in the quick tools: the text, scale, depth, wall or floor; a click in the viewport places it. */
    public static void buildTextSection(FlowLayout content, Runnable onRebuild) {
        EditorState st = EditorState.get();
        content.child(new LiveVoxelTextCanvas());
        var textBox = Components.textBox(Sizing.fill(100), st.textToolText);
        textBox.setMaxLength(120);
        textBox.onChanged().subscribe(v -> st.textToolText = v == null ? "" : v);
        content.child(w(textBox));
        // the block the letters are made of: the material every tool shares (it had none, and took the shape tool's)
        content.child(MaterialFieldView.create());
        content.child(buildSliderRow(Text.translatable("gui.panel.text.scale").getString(), 1, 6,
                Math.clamp(st.textToolScale, 1, 6), v -> st.textToolScale = v));
        content.child(buildSliderRow(Text.translatable("gui.panel.text.depth").getString(), 1, 8,
                Math.clamp(st.textToolDepth, 1, 8), v -> st.textToolDepth = v));
        FlowLayout modeRow = iconRow(3);
        modeRow.child(w(squareToggleBtn(GuiIconResources.WALL, 22, "text.wall",
                Text.translatable("gui.panel.text.wall"), () -> !st.textToolFloor, b -> {
                    st.textToolFloor = false;
                    if (onRebuild != null) onRebuild.run();
                })));
        modeRow.child(w(squareToggleBtn(GuiIconResources.GRID, 22, "text.floor",
                Text.translatable("gui.panel.text.floor"), () -> st.textToolFloor, b -> {
                    st.textToolFloor = true;
                    if (onRebuild != null) onRebuild.run();
                })));
        content.child(modeRow);

        FlowLayout fontRow = Containers.horizontalFlow(Sizing.fill(100), Sizing.fixed(20));
        fontRow.gap(2);
        var fontBtn = Components.button(Text.literal(textFontLabel(st.textToolFont)), b -> {
            List<String> options = new ArrayList<>();
            options.add("pixel");
            options.add("suit");
            options.addAll(UserFontManager.listAvailableFonts());
            int cur = options.indexOf(st.textToolFont);
            st.textToolFont = options.get((cur + 1) % options.size());
            b.setMessage(Text.literal(textFontLabel(st.textToolFont)));
        });
        OwoCompat.size(fontBtn, Sizing.expand(), Sizing.fixed(20));
        OwoCompat.tooltip(fontBtn, Text.translatable("gui.panel.text.font_tip"));
        fontRow.child(w(fontBtn));
        fontRow.child(w(squareIconBtn(GuiIconResources.FOLDER, 20, "text.font_folder",
                Text.translatable("gui.settings.theme.custom_font.open_folder"),
                b -> UserFontManager.openFontsFolder())));
        content.child(fontRow);

        content.child(infoLabel(Text.translatable("gui.text.place_hint").getString()));
    }

    private static String textFontLabel(String fontSpec) {
        if ("suit".equals(fontSpec)) return "SUIT";
        if (fontSpec == null || fontSpec.isBlank() || "pixel".equals(fontSpec)) {
            return Text.translatable("gui.panel.text.font_pixel").getString();
        }
        return UserFontManager.displayLabel(fontSpec);
    }

    /** Places the text on {@code anchor}, facing the way the camera looks. */
    public static void place(BlockPos anchor) {
        EditorState st = EditorState.get();
        {
            float yaw = EditorCameraManager.isActive()
                    ? EditorCameraManager.getYaw(1f) : 0f;
            String facing = Direction.fromRotation(yaw).asString();
            String shared = dev.buildpali.gui.platform.fabric.v1_21_1.client.state.CurrentMaterial.get();
            String material = shared == null || shared.isBlank() ? "stone" : shared;
            GuiEditorPackets.text(st.textToolText.replace('|', '\n'), material, st.textToolScale, st.textToolDepth,
                    st.textToolFloor, facing, anchor, st.textToolFont);
        }
    }

    /**
     * 60fps 3D Voxel Text Extrusion Preview Banner:
     * Renders the typed text with a 3D depth offset shadow, scale/depth telemetry, and live camera facing badge.
     */
    private static final class LiveVoxelTextCanvas extends BaseComponent {
        LiveVoxelTextCanvas() {
            this.sizing(Sizing.fill(100), Sizing.fixed(38));
            this.margins(Insets.of(1, 0, 2, 0));
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var font = MinecraftClient.getInstance().textRenderer;
            int bx = this.x, by = this.y, bw = this.width, bh = this.height;
            ctx.fill(bx, by, bx + bw, by + bh, EditorStyle.get(EditorStyle.Token.SECTION_BG));
            ctx.drawBorder(bx, by, bw, bh, EditorStyle.get(EditorStyle.Token.BORDER));

            EditorState st = EditorState.get();
            String txt = (st.textToolText == null || st.textToolText.isBlank()) ? "BUILDPALI" : st.textToolText.replace('|', ' ');
            String clipped = font.trimToWidth(txt, Math.max(20, bw - 14));

            // Draw 3D extrusion depth layers behind the text
            int depthCol = EditorStyle.tone(EditorStyle.Token.ACCENT, EditorStyle.Token.WINDOW_BG, 0.55f);
            int depthPx = Math.min(4, Math.max(1, st.textToolDepth / 2));
            for (int d = depthPx; d >= 1; d--) {
                ctx.drawText(font, clipped, bx + 6 + d, by + 6 + d, depthCol, false);
            }
            ctx.drawText(font, clipped, bx + 6, by + 6, EditorStyle.get(EditorStyle.Token.TEXT), false);

            float yaw = EditorCameraManager.isActive() ? EditorCameraManager.getYaw(partialTicks) : 0f;
            // translated (it read "Floor · 5x · D:1 · WEST" in English and lost its end)
            String facing = net.minecraft.client.resource.language.I18n.translate("gui.ops.dir." + Direction.fromRotation(yaw).asString());
            String mode = net.minecraft.client.resource.language.I18n.translate(st.textToolFloor ? "gui.panel.text.floor" : "gui.panel.text.wall");
            String meta = net.minecraft.client.resource.language.I18n.translate("gui.panel.text.card_meta", mode, st.textToolScale, st.textToolDepth, facing);
            ctx.drawText(font, font.trimToWidth(meta, Math.max(20, bw - 12)), bx + 6, by + 23, EditorStyle.get(EditorStyle.Token.TEXT_MUTED), false);
        }
    }
}
