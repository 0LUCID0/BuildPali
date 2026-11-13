package dev.buildpali.gui.platform.fabric.v1_21_1.client.screen;

import dev.buildpali.gui.integration.ClipboardCommandHelper;
import dev.buildpali.gui.integration.CommandContextHelper;
import dev.buildpali.gui.integration.EditCommandHelper;
import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.integration.SelectionCommandHelper;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.gizmo.SelectionGrabHandler;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.panel.WorldEditorPanelState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ui.EditorStyle;
import net.minecraft.client.MinecraftClient;
import io.wispforest.owo.ui.component.ButtonComponent;
import io.wispforest.owo.ui.component.Components;
import io.wispforest.owo.ui.container.Containers;
import io.wispforest.owo.ui.container.FlowLayout;
import io.wispforest.owo.ui.core.Color;
import io.wispforest.owo.ui.core.HorizontalAlignment;
import io.wispforest.owo.ui.core.Insets;
import io.wispforest.owo.ui.core.Sizing;
import io.wispforest.owo.ui.core.VerticalAlignment;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.function.Consumer;

import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.size;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.tooltip;
import static dev.buildpali.gui.platform.fabric.v1_21_1.client.owo.OwoCompat.w;
import io.wispforest.owo.ui.core.Component;

/**
 * 뷰포트 하단 중앙의 선택 영역 컨텍스트 바.
 *
 * <p>선택 영역이 활성화({@code EditorState.get().hasSelection})되었을 때만 표시되어
 * 자르기·복사·붙여넣기·채우기·공기 비우기·선택 해제 작업을 뷰포트 안에서 즉시 실행합니다.</p>
 */
public final class ViewportSelectionBar {

    public static final String BAR_ID = "viewport.selection_context_bar";

    private String lastSignature = "";

    public void reset() {
        lastSignature = "";
    }

    public void sync(FlowLayout centerViewportContainer, boolean modalOpen) {
        if (centerViewportContainer == null) return;
        EditorState st = EditorState.get();
        boolean visible = st.hasSelection && !modalOpen;
        String dimText = visible ? formatSelectionBadge(st) : "";
        String sig = visible ? ("1|" + dimText) : "0";
        if (sig.equals(lastSignature)) return;
        lastSignature = sig;
        UiFrameCache.markDirty();

        centerViewportContainer.clearChildren();
        if (!visible) return;

        centerViewportContainer.verticalAlignment(VerticalAlignment.BOTTOM);
        centerViewportContainer.horizontalAlignment(HorizontalAlignment.CENTER);
        centerViewportContainer.padding(Insets.of(0, 8, 4, 4));

        FlowLayout pill = Containers.horizontalFlow(Sizing.content(), Sizing.fixed(26));
        pill.id(BAR_ID);
        pill.padding(Insets.of(3, 3, 6, 6));
        pill.gap(3);
        pill.verticalAlignment(VerticalAlignment.CENTER);
        pill.surface((ctx, comp) -> {
            int x = comp.x(), y = comp.y(), wd = comp.width(), h = comp.height();
            int bg = (0xE6 << 24) | (EditorStyle.get(EditorStyle.Token.POPUP_BG) & 0x00FFFFFF);
            ctx.fill(x, y, x + wd, y + h, bg);
            ctx.drawBorder(x, y, wd, h, EditorStyle.get(EditorStyle.Token.BORDER));
        });

        var dimLabel = Components.label(Text.literal(dimText));
        dimLabel.color(Color.ofArgb(EditorStyle.get(EditorStyle.Token.ACCENT)));
        dimLabel.margins(Insets.right(4));
        pill.child(w(dimLabel));

        pill.child(barBtn("cut", b -> {
            CommandContextHelper.sendCommand("clip cut");
            EditorState.get().showToast(Text.translatable("gui.toast.clip_cut").getString(), false);
        }));
        pill.child(barBtn("copy", b -> ClipboardCommandHelper.sendCopyCommandWithTracking()));
        pill.child(barBtn("paste", b -> ClipboardCommandHelper.sendPasteCommand()));
        pill.child(barBtn("fill", b -> {
            var state = WorldEditorPanelState.get();
            EditCommandHelper.sendSetCommand(state != null ? state.buildPatternExpr() : "stone");
        }));
        pill.child(barBtn("air", b -> EditCommandHelper.sendSetCommand("air")));
        pill.child(barBtn(GuiIconResources.ROTATE, "rotate",
            b -> GuiEditorPackets.op("rotate_sel", "90", 90, activeAxis(), "")));
        pill.child(barBtn(GuiIconResources.FLIP, "flip",
            b -> SelectionGrabHandler.flip(activeAxis())));
        pill.child(barBtn(GuiIconResources.STACK, "stack",
            b -> GuiEditorPackets.op("stack", 1, activeDir())));
        pill.child(barBtn(GuiIconResources.EXTRUDE, "extrude",
            b -> GuiEditorPackets.op("extrude_sel", 1, activeDir())));
        pill.child(barBtn(GuiIconResources.MOVE, "move",
            b -> GuiEditorPackets.op("move", 1, activeDir())));
        pill.child(barBtn("deselect", "clear", b -> SelectionCommandHelper.sendClearSelectionCommand()));

        centerViewportContainer.child(pill);
    }

    private static String activeAxis() {
        String[] t = SelectionGrabHandler.handleTarget();
        if (t != null && t.length >= 1 && t[0] != null && !t[0].isBlank()) return t[0];
        var mc = MinecraftClient.getInstance();
        if (mc != null && mc.player != null) {
            return mc.player.getHorizontalFacing().getAxis().getName();
        }
        return "y";
    }

    private static String activeDir() {
        String[] t = SelectionGrabHandler.handleTarget();
        if (t != null && t.length >= 2 && t[1] != null && !t[1].isBlank()) return t[1];
        var mc = MinecraftClient.getInstance();
        if (mc != null && mc.player != null) {
            return mc.player.getHorizontalFacing().getName();
        }
        return "north";
    }

    private static String formatSelectionBadge(EditorState st) {
        int count = SelectionShapeStore.size();
        if (count > 0) {
            return count + " BLK";
        }
        if (st.selectionPos1 != null && st.selectionPos2 != null) {
            int dx = Math.abs(st.selectionPos2.getX() - st.selectionPos1.getX()) + 1;
            int dy = Math.abs(st.selectionPos2.getY() - st.selectionPos1.getY()) + 1;
            int dz = Math.abs(st.selectionPos2.getZ() - st.selectionPos1.getZ()) + 1;
            return dx + "×" + dy + "×" + dz;
        }
        return "SEL";
    }

    private static Component barBtn(String actionKey, Consumer<ButtonComponent> press) {
        return barBtn(actionKey, actionKey, press);
    }

    private static Component barBtn(String iconName, String actionKey, Consumer<ButtonComponent> press) {
        return barBtn(GuiIconResources.icon16(iconName), actionKey, press);
    }

    private static Component barBtn(Identifier icon, String actionKey, Consumer<ButtonComponent> press) {
        var btn = Components.button(Text.empty(), press::accept);
        int sz = 18;
        size(btn, Sizing.fixed(sz), Sizing.fixed(sz));
        btn.textShadow(false);
        btn.renderer((ctx, button, delta) -> {
            int x = button.getX(), y = button.getY();
            if (button.isHovered()) {
                ctx.fill(x, y, x + sz, y + sz, EditorStyle.get(EditorStyle.Token.BUTTON_HOVERED));
            }
            GuiIconResources.drawCentered(ctx, icon, x, y, sz, sz, EditorStyle.get(EditorStyle.Token.TEXT));
        });
        w(btn).id("vp.sel." + actionKey);
        tooltip(btn, Text.translatable("gui.panel.actions." + actionKey + ".tip"));
        return w(btn);
    }
}
