package dev.buildpali.gui.platform.fabric.v1_21_1.client.ui;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintPreview3DRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintThumbnailTexture;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import io.wispforest.owo.ui.base.BaseComponent;
import io.wispforest.owo.ui.core.OwoUIDrawContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

import java.util.Map;

/**
 * Interactive 3D preview widget for schematic/blueprint detail panels.
 *
 * <p>Uses {@link BlueprintPreview3DRenderer} when the client holds the full block map
 * (turntable auto-spin, left-drag orbit, wheel zoom, right/double-click reset), and falls
 * back seamlessly to {@link BlueprintThumbnailTexture#ID} while loading or for oversized
 * (>5000 block) schematics whose server thumbnail covers the full bounding box.</p>
 */
public final class BlueprintInteractivePreviewComponent extends BaseComponent {

    private static final float DEFAULT_YAW = 42.0f;
    private static final float DEFAULT_PITCH = 26.0f;
    private static final float DEFAULT_ZOOM = 1.0f;
    private static final float TURNTABLE_DEG_PER_SEC = 18.0f;

    private float yaw = DEFAULT_YAW;
    private float pitch = DEFAULT_PITCH;
    private float zoom = DEFAULT_ZOOM;
    private boolean dragging = false;
    private boolean autoSpin = true;
    private long lastNanos = System.nanoTime();
    private long lastClickMs = 0L;
    private Map<BlockPos, Integer> lastBlocksRef;

    @Override
    public boolean canFocus(FocusSource source) {
        return true;
    }

    @Override
    public void draw(OwoUIDrawContext ctx, int mouseX, int mouseY, float partialTicks, float delta) {
        long now = System.nanoTime();
        double dt = Math.min(0.1, Math.max(0.0, (now - lastNanos) / 1_000_000_000.0));
        lastNanos = now;

        Map<BlockPos, Integer> blocks = ClipboardGhostStore.getBlocks();
        if (blocks.isEmpty()) {
            BlueprintPreview3DRenderer.clear();
        }
        if (blocks != lastBlocksRef) {
            lastBlocksRef = blocks;
            yaw = DEFAULT_YAW;
            pitch = DEFAULT_PITCH;
            zoom = DEFAULT_ZOOM;
            autoSpin = true;
        }

        boolean can3d = !blocks.isEmpty() && SchematicListStore.isPreviewComplete();
        boolean hovered = isInBoundingBox(mouseX, mouseY);

        if (can3d && autoSpin && !dragging) {
            yaw = (yaw + (float) (TURNTABLE_DEG_PER_SEC * dt)) % 360.0f;
        }

        boolean drew3d = can3d && BlueprintPreview3DRenderer.draw(
            ctx, blocks, this.x, this.y, this.width, this.height, yaw, pitch, zoom
        );

        if (!drew3d) {
            int pad = 4;
            int drawSize = Math.max(16, Math.min(this.width, this.height) - pad * 2);
            int dx = this.x + (this.width - drawSize) / 2;
            int dy = this.y + (this.height - drawSize) / 2;
            var mats = ctx.getMatrices();
            mats.push();
            mats.translate(dx, dy, 0);
            float scale = drawSize / 32.0f;
            mats.scale(scale, scale, 1.0f);
            ctx.drawTexture(BlueprintThumbnailTexture.ID, 0, 0, 0, 0, 32, 32, 32, 32);
            mats.pop();
        }

        var font = MinecraftClient.getInstance().textRenderer;
        String badge = drew3d
            ? (hovered || dragging ? "3D · Drag/Scroll" : (autoSpin ? "3D (Auto)" : "3D"))
            : (SchematicListStore.isTextured() ? "2D HQ" : "MAP");
        int bw = font.getWidth(badge) + 6;
        int bx = this.x + 4;
        int by = this.y + 4;
        int badgeBg = EditorStyle.withAlpha(EditorStyle.get(
                drew3d ? EditorStyle.Token.CHIP_ARMED : EditorStyle.Token.PANEL_HEADER_BG), 0xCC);
        ctx.fill(bx, by, bx + bw, by + 11, badgeBg);
        ctx.drawText(font, badge, bx + 3, by + 2, EditorStyle.contrastTextOn(badgeBg), false);
    }

    @Override
    public boolean onMouseDown(double mouseX, double mouseY, int button) {
        if (button == 1) {
            resetView();
            return true;
        }
        if (button == 0) {
            long now = System.currentTimeMillis();
            if (now - lastClickMs < 280L) {
                resetView();
                lastClickMs = 0L;
                return true;
            }
            lastClickMs = now;
            dragging = true;
            autoSpin = false;
            return true;
        }
        return super.onMouseDown(mouseX, mouseY, button);
    }

    @Override
    public boolean onMouseDrag(double mouseX, double mouseY, double deltaX, double deltaY, int button) {
        if (dragging && button == 0) {
            yaw = (yaw + (float) (deltaX * 0.9)) % 360.0f;
            pitch = Math.max(-80.0f, Math.min(80.0f, pitch + (float) (deltaY * 0.7)));
            return true;
        }
        return super.onMouseDrag(mouseX, mouseY, deltaX, deltaY, button);
    }

    @Override
    public boolean onMouseUp(double mouseX, double mouseY, int button) {
        if (dragging && button == 0) {
            dragging = false;
            return true;
        }
        return super.onMouseUp(mouseX, mouseY, button);
    }

    @Override
    public boolean onMouseScroll(double mouseX, double mouseY, double amount) {
        if (!ClipboardGhostStore.getBlocks().isEmpty() && SchematicListStore.isPreviewComplete()) {
            zoom = Math.max(0.55f, Math.min(2.6f, zoom + (float) (amount * 0.12)));
            return true;
        }
        return super.onMouseScroll(mouseX, mouseY, amount);
    }

    private void resetView() {
        yaw = DEFAULT_YAW;
        pitch = DEFAULT_PITCH;
        zoom = DEFAULT_ZOOM;
        autoSpin = true;
        dragging = false;
    }
}
