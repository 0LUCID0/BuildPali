package dev.buildpali.gui.platform.fabric.v1_21_1.client.view.panels;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintPreview3DRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintThumbnailTexture;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.VerificationRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import io.wispforest.owo.ui.core.Sizing;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import java.util.Map;
import net.minecraft.util.math.BlockPos;

/**
 * Single-responsibility 60fps visual canvas components for {@link IoPanelView} (Blueprint Library & Stage).
 */
final class BlueprintLibraryCanvases {

    private BlueprintLibraryCanvases() {}

    static final class LiveBlueprintLibraryBanner extends BaseComponent {
        LiveBlueprintLibraryBanner() {
            this.sizing(Sizing.fill(100), Sizing.fixed(28));
            this.margins(Insets.of(1, 0, 2, 0));
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var font = MinecraftClient.getInstance().textRenderer;
            int bx = this.x, by = this.y, bw = this.width, bh = this.height;
            ctx.fill(bx, by, bx + bw, by + bh, EditorStyle.get(EditorStyle.Token.SECTION_BG));
            ctx.drawBorder(bx, by, bw, bh, EditorStyle.get(EditorStyle.Token.BORDER));
            ctx.fill(bx, by, bx + 2, by + bh, EditorStyle.get(EditorStyle.Token.ACCENT));

            var entries = SchematicListStore.getEntries();
            String folder = SchematicListStore.getFolder();
            long folderCount = entries.stream()
                    .map(SchematicListStore.Entry::name)
                    .filter(n -> n.contains("/"))
                    .map(n -> n.substring(0, n.indexOf('/')))
                    .distinct().count();

            String top = entries.size() + " Schem"
                    + (folderCount > 0 ? " · " + folderCount + " Folders" : "")
                    + (folder != null && !folder.isEmpty() ? "  /" + folder : "");
            ctx.drawText(font, font.trimToWidth(top, Math.max(20, bw - 8)), bx + 6, by + 4, EditorStyle.get(EditorStyle.Token.TEXT), false);

            var st = EditorState.get();
            String sub;
            int subCol;
            if (st.selectionPos1 != null && st.selectionPos2 != null) {
                sub = Text.translatable("gui.panel.io.sel_ready", SelectionPanelView.sizeText(st)).getString();
                if (font.getWidth(sub) > Math.max(20, bw - 10)) {
                    sub = SelectionPanelView.sizeText(st);
                }
                subCol = EditorStyle.semanticSuccessText();
            } else {
                sub = Text.translatable("gui.panel.io.empty").getString();
                subCol = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            }
            ctx.drawText(font, font.trimToWidth(sub, Math.max(20, bw - 10)), bx + 6, by + 16, subCol, false);
        }
    }

    static final class LiveBlueprintStageCanvas extends BaseComponent {
        private final String selected;
        private final Runnable onRebuild;
        private float previewYaw = 42.0f;
        private float previewPitch = 26.0f;
        private boolean draggingPreview = false;
        private long lastPreviewNanos = System.nanoTime();
        private Map<BlockPos, Integer> lastBlocksRef;

        LiveBlueprintStageCanvas(String selected, Runnable onRebuild) {
            this.selected = selected;
            this.onRebuild = onRebuild;
            this.sizing(Sizing.fill(100), Sizing.fixed(72));
            this.margins(Insets.of(1, 0, 2, 0));
        }

        @Override
        public boolean canFocus(FocusSource source) {
            return true;
        }

        @Override
        public boolean onMouseDown(double mouseX, double mouseY, int button) {
            if (button == 0 && mouseX >= 4 && mouseX < 68 && mouseY >= 4 && mouseY < 68
                && !ClipboardGhostStore.getBlocks().isEmpty() && SchematicListStore.isPreviewComplete()) {
                draggingPreview = true;
                return true;
            }
            if (button == 1 && mouseX >= 4 && mouseX < 68 && mouseY >= 4 && mouseY < 68) {
                previewYaw = 42.0f;
                previewPitch = 26.0f;
                return true;
            }
            if (button == 0 && mouseX >= 68 && mouseY >= 48 && mouseY <= 66) {
                var st = EditorState.get();
                st.stampRandomRotate = !st.stampRandomRotate;
                if (onRebuild != null) onRebuild.run();
                return true;
            }
            return super.onMouseDown(mouseX, mouseY, button);
        }

        @Override
        public boolean onMouseDrag(double mouseX, double mouseY, double deltaX, double deltaY, int button) {
            if (draggingPreview && button == 0) {
                previewYaw = (previewYaw + (float) (deltaX * 1.1)) % 360.0f;
                previewPitch = Math.max(-80.0f, Math.min(80.0f, previewPitch + (float) (deltaY * 0.9)));
                return true;
            }
            return super.onMouseDrag(mouseX, mouseY, deltaX, deltaY, button);
        }

        @Override
        public boolean onMouseUp(double mouseX, double mouseY, int button) {
            if (draggingPreview && button == 0) {
                draggingPreview = false;
                return true;
            }
            return super.onMouseUp(mouseX, mouseY, button);
        }

        @Override
        public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
            var font = MinecraftClient.getInstance().textRenderer;
            int bx = this.x, by = this.y, bw = this.width, bh = this.height;
            int accent = EditorStyle.get(EditorStyle.Token.ACCENT);
            int textCol = EditorStyle.get(EditorStyle.Token.TEXT);
            int muted = EditorStyle.get(EditorStyle.Token.TEXT_MUTED);
            int borderCol = EditorStyle.get(EditorStyle.Token.BORDER);

            long now = System.nanoTime();
            double dt = Math.min(0.1, Math.max(0.0, (now - lastPreviewNanos) / 1_000_000_000.0));
            lastPreviewNanos = now;

            ctx.fill(bx, by, bx + bw, by + bh, EditorStyle.get(EditorStyle.Token.SECTION_BG));
            ctx.drawBorder(bx, by, bw, bh, borderCol);

            int sx = bx + 4, sy = by + 4, sw = 64, sh = 64;
            int gridLine = EditorStyle.withAlpha(accent, 0x1A);
            ctx.fill(sx, sy, sx + sw, sy + sh, EditorStyle.get(EditorStyle.Token.WINDOW_BG));
            ctx.drawBorder(sx, sy, sw, sh, EditorStyle.get(EditorStyle.Token.SEPARATOR));
            for (int gx = sx + 16; gx < sx + sw; gx += 16) ctx.fill(gx, sy + 1, gx + 1, sy + sh - 1, gridLine);
            for (int gy = sy + 16; gy < sy + sh; gy += 16) ctx.fill(sx + 1, gy, sx + sw - 1, gy + 1, gridLine);

            var blocks = ClipboardGhostStore.getBlocks();
            if (blocks.isEmpty()) {
                BlueprintPreview3DRenderer.clear();
            }
            if (blocks != lastBlocksRef) {
                lastBlocksRef = blocks;
                previewYaw = 42.0f;
                previewPitch = 26.0f;
            }

            boolean previewHovered = mouseX >= sx && mouseX < sx + sw && mouseY >= sy && mouseY < sy + sh;
            boolean canInteractive3d = !blocks.isEmpty() && SchematicListStore.isPreviewComplete() && (previewHovered || draggingPreview);
            if (previewHovered && !draggingPreview && canInteractive3d) {
                previewYaw = (previewYaw + (float) (32.0 * dt)) % 360.0f;
            }

            boolean drew3d = canInteractive3d && BlueprintPreview3DRenderer.draw(
                ctx, blocks, sx + 2, sy + 2, sw - 4, sh - 4, previewYaw, previewPitch, 1.0f
            );
            if (!drew3d) {
                var mats = ctx.getMatrices();
                mats.push();
                mats.translate(sx + 3, sy + 3, 0);
                float scale = 58f / 32f;
                mats.scale(scale, scale, 1f);
                ctx.drawTexture(BlueprintThumbnailTexture.ID, 0, 0, 0, 0, 32, 32, 32, 32);
                mats.pop();
            }

            boolean tex3d = SchematicListStore.isTextured();
            String modeBadge = drew3d ? "3D (Auto)" : (tex3d ? "3D" : "MAP");
            int badgeW = font.getWidth(modeBadge) + 4;
            int badgeBg = EditorStyle.withAlpha(EditorStyle.get(tex3d ? EditorStyle.Token.CHIP_ARMED : EditorStyle.Token.PANEL_HEADER_BG), 0xCC);
            ctx.fill(sx + 2, sy + 2, sx + 2 + badgeW, sy + 11, badgeBg);
            ctx.drawText(font, modeBadge, sx + 4, sy + 3, EditorStyle.contrastTextOn(badgeBg), false);

            int rx = sx + sw + 6;
            int rw = Math.max(24, bw - (rx - bx) - 4);

            int slash = selected.lastIndexOf('/');
            String shortName = slash >= 0 ? selected.substring(slash + 1) : selected;
            String folderName = slash >= 0 ? selected.substring(0, slash + 1) : "/";
            ctx.drawText(font, font.trimToWidth(shortName, rw), rx, by + 6, textCol, false);
            ctx.drawText(font, font.trimToWidth("└ " + folderName, rw), rx, by + 17, muted, false);

            String sizeStr = "";
            for (var e : SchematicListStore.getEntries()) {
                if (selected.equals(e.name())) { sizeStr = e.size(); break; }
            }
            int ghostCount = ClipboardGhostStore.getBlocks().size();
            String meta = (sizeStr.isEmpty() ? "" : sizeStr + " · ")
                    + (ghostCount > 0 ? ghostCount + " blk" : "armed");
            ctx.drawText(font, font.trimToWidth(meta, rw), rx, by + 29, accent, false);

            var st = EditorState.get();
            if (st.verifyActive) {
                String vStats = VerificationRenderer.getStatsSummary();
                ctx.drawText(font, font.trimToWidth("● " + (vStats.isEmpty() ? Text.translatable("gui.panel.io.verifying").getString() : vStats), rw), rx, by + 40, EditorStyle.semanticSuccessText(), false);
            } else {
                String statusTxt = st.clipboardPreviewActive
                        ? "● " + Text.translatable("gui.panel.io.preview_active").getString()
                        : "○ " + Text.translatable("gui.panel.io.ready").getString();
                ctx.drawText(font, font.trimToWidth(statusTxt, rw), rx, by + 40,
                        st.clipboardPreviewActive ? EditorStyle.semanticSuccessText() : muted, false);
            }

            boolean rnd = st.stampRandomRotate;
            boolean hov = mouseX >= (rx - bx) && mouseY >= 48 && mouseY <= 66;
            int pillBg = rnd
                    ? EditorStyle.get(hov ? EditorStyle.Token.CHIP_ARMED_HOVERED : EditorStyle.Token.CHIP_ARMED)
                    : EditorStyle.get(hov ? EditorStyle.Token.BUTTON_HOVERED : EditorStyle.Token.BUTTON);
            int pillBdr = rnd ? accent : borderCol;
            ctx.fill(rx, by + 51, rx + rw, by + 65, pillBg);
            ctx.drawBorder(rx, by + 51, rw, 14, pillBdr);
            String rndTxt = rnd
                    ? Text.translatable("gui.panel.io.rnd_rot_on").getString()
                    : Text.translatable("gui.panel.io.rnd_rot_off").getString();
            ctx.drawText(font, font.trimToWidth(rndTxt, rw - 6), rx + 4, by + 54, EditorStyle.contrastTextOn(pillBg), false);
        }
    }
}
