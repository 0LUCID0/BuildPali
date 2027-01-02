package dev.buildpali.gui.platform.fabric.v1_21_1.client.util;

import net.minecraft.text.Text;import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.integration.GuiEditorPackets;

/**
 * The editor's symmetry: tells the server which axes are mirrored, into how many slices the circle is divided and where the middle is.
 */
public final class MirrorModeManager {

    private MirrorModeManager() {}

    /** Where the mirror planes cross: set when symmetry turns on, kept while any axis stays on. */
    private static BlockPos origin;

    /**
     * Tells the server the mirror axes and origin. It repeats every brush dab and shape
     * placement mirrored across them (Axiom's symmetry). Turning the first axis on puts the
     * origin at the selection's centre, or at the player without a selection.
     */
    public static void sync() {
        EditorState f = EditorState.get();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.getNetworkHandler() == null) return;
        if (!f.anyMirror()) origin = null;
        else if (origin == null) origin = defaultOrigin(f, client);
        GuiEditorPackets.symmetry(f.mirrorX, f.mirrorY, f.mirrorZ, f.symmetryRotation, origin);
    }

    public static BlockPos origin() {
        return origin;
    }

    private static BlockPos defaultOrigin(EditorState f, MinecraftClient client) {
        if (f.selectionPos1 != null && f.selectionPos2 != null) {
            return new BlockPos((f.selectionPos1.getX() + f.selectionPos2.getX()) / 2,
                (f.selectionPos1.getY() + f.selectionPos2.getY()) / 2,
                (f.selectionPos1.getZ() + f.selectionPos2.getZ()) / 2);
        }
        return client.player.getBlockPos();
    }

    // ── 상태 전환 편의 메서드 ──────────────────────────

    public static void toggleX() {
        EditorState.get().toggleMirrorX();
        sync();
        notifyPlayer(Text.translatable(EditorState.get().mirrorX ? "gui.mirror.x_on" : "gui.mirror.x_off"));
    }

    public static void toggleY() {
        EditorState.get().toggleMirrorY();
        sync();
        notifyPlayer(Text.translatable(EditorState.get().mirrorY ? "gui.mirror.y_on" : "gui.mirror.y_off"));
    }

    public static void toggleZ() {
        EditorState.get().toggleMirrorZ();
        sync();
        notifyPlayer(Text.translatable(EditorState.get().mirrorZ ? "gui.mirror.z_on" : "gui.mirror.z_off"));
    }

    private static void notifyPlayer(Text text) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null)
            client.player.sendMessage(text, true);
    }
}




