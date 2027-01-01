package dev.buildpali.gui.platform.fabric.v1_21_1.client.tool;

import dev.buildpali.gui.integration.GuiEditorPackets;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.Set;

/**
 * The editor's last edit with a tool, so that a value changed in the tool's options can be applied to it ("apply to the last edit").
 *
 * <p>Each tool gives how it sends its edit, with its values read when that runs: run without sending, it tells what the
 * tool would send now, which differs from what was sent once a value has changed. The server keeps where a stroke went,
 * and says whether the edit is still the last one.</p>
 */
public final class LastToolEdit {

    private static final long ASK_MS = 600L;
    /** Ropes and tracks made over several clicks: one click is no edit of its own. */
    private static final Set<String> SEVERAL_CLICKS = Set.of("catenary", "sweep", "surfacespline");

    private static int number;
    private static String tool = "", kind = "";
    private static Runnable send;
    private static String sent = "", applying;
    private static int changes;
    private static boolean stroke;
    private static long askedAt;

    private LastToolEdit() {}

    /** Sends the edit one click of the tool in hand makes, and keeps how. */
    public static void run(Runnable edit) {
        run(edit, edit);
    }

    /** As {@link #run(Runnable)} for an edit whose first half was sent before: {@code whole} sends both. */
    public static void run(Runnable edit, Runnable whole) {
        keep(EditorState.get(), whole);
        GuiEditorPackets.toolEditBegins(number, false);
        edit.run();
        GuiEditorPackets.toolEditEnds(number);
    }

    /** A stroke of the brush or the shape tool begins; its {@link #dab}s follow. */
    public static void strokeBegins() {
        GuiEditorPackets.strokeBegin();
        send = null;
        stroke = true;
    }

    /** One place of the stroke, with the values of now. */
    public static void dab(BlockPos at) {
        EditorState st = EditorState.get();
        if (stroke && send == null && !("left_brush".equals(st.activeTool) && SEVERAL_CLICKS.contains(st.brushType))) {
            keep(st, () -> {
                if ("left_brush".equals(tool)) BrushToolLogic.reconfigureBrush(st);
                sendDab(st, at);
            });
            GuiEditorPackets.toolEditBegins(number, true);
        }
        sendDab(st, at);
    }

    public static void strokeEnds() {
        GuiEditorPackets.strokeEnd();
        if (stroke && send != null) GuiEditorPackets.toolEditEnds(number);
        stroke = false;
    }

    private static void sendDab(EditorState st, BlockPos at) {
        if ("shape".equals(st.activeTool)) {
            GuiEditorPackets.applyShape(st.shapePreviewType, st.shapePreviewMaterial, st.shapePreviewRadius,
                (int) Math.round(st.shapePreviewHeight), at);
        } else {
            GuiEditorPackets.applyBrush(at, st.brushMask);
        }
    }

    private static void keep(EditorState st, Runnable edit) {
        number++;
        tool = st.activeTool;
        kind = kind(st);
        send = edit;
        changes = 0;
        applying = null;
        sent = now(st);
        askedAt = 0L;
    }

    /** What the tool would send now, and the symmetry the server would repeat it with. */
    private static String now(EditorState st) {
        return String.join("\n", GuiEditorPackets.unsent(send)) + "\n" + st.mirrorSummary();
    }

    /** Another brush is another tool, though both are in the brush tool's hand. */
    private static String kind(EditorState st) {
        return "left_brush".equals(st.activeTool) ? st.brushType : "";
    }

    /** The number of the edit kept, as the server knows it. */
    public static int number() {
        return number;
    }

    /** Whether the tool in hand made the last edit: then its options offer to change it. */
    public static boolean ofToolInHand(EditorState st) {
        return send != null && !stroke && st.activeTool.equals(tool) && kind(st).equals(kind);
    }

    /** Whether a value differs from the last edit's and the server can still change that edit. */
    public static boolean canApply(EditorState st) {
        if (!ofToolInHand(st)) return false;
        long time = System.currentTimeMillis();
        if (time - askedAt >= ASK_MS) {
            askedAt = time;
            RegistryIdStore.request(RegistryIdStore.LAST_EDIT);
        }
        List<String> answer = RegistryIdStore.get(RegistryIdStore.LAST_EDIT);
        if (answer.size() != 2 || !answer.get(0).equals(String.valueOf(number))) return false;
        int done = Integer.parseInt(answer.get(1));
        if (done != changes) {   // the values sent with the last press are in the world
            changes = done;
            if (applying != null) sent = applying;
            applying = null;
        }
        return !now(st).equals(sent);
    }

    /** Undoes the last edit and makes it again in its place with the values of now. */
    public static void apply(EditorState st) {
        if (!canApply(st)) return;
        applying = now(st);
        RegistryIdStore.set(RegistryIdStore.LAST_EDIT, List.of());   // until the server has done it
        askedAt = System.currentTimeMillis();
        GuiEditorPackets.toolEditAgain(number, send);
    }
}
