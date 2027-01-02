package dev.buildpali.core.platform.fabric.v1_21_1.client;

import dev.buildpali.core.platform.fabric.v1_21_1.network.AiChatEventPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.Map;

/**
 * What the core client hands to the editor: the contents of the server's packets. The GUI module implements it and gives
 * it to {@link BuildPaliCoreFabricModClient#setEditor}; without that module nobody does, and the packets are dropped.
 * Called on the client thread.
 */
@Environment(EnvType.CLIENT)
public interface EditorView {

    /** Which BuildPali the server runs: the number its packets are written in, and its version. Comes first on joining. */
    void serverVersion(int wire, String mod);

    /** {@code clipboard}: the paste preview; otherwise a move or clone drag's snapshot, which must not replace it. */
    void ghostBlocks(SelectionCustomPayloads.GhostPacketPayload ghost);

    void selection(BlockPos pos1, BlockPos pos2);

    /** One part of a selection that is not a plain box. */
    void selectionShape(long[] packed, int part, int parts);

    void registryIds(String kind, List<String> ids);

    void aliases(List<String> rows);

    /** The macros there are: "own", "shared" or "recording", a tab, the name. */
    void macros(List<String> rows);

    /** The steps of macro {@code name} as written; of the one being recorded for "". */
    void macroSteps(String name, List<String> steps);

    void schematics(List<String> entries);

    void schematicThumbnail(String name, int size, int[] pixels, boolean previewComplete);

    void history(List<String> entries, int undoCount);

    void clipboardHistory(List<String> rows, int cursor, List<String> received, int receivedCursor);

    void jobs(List<String> rows, int waiting, int msptHundredths, List<String> queued);

    void worldRules(List<String> rules);

    void nbt(String target, String snbt);

    /** Opens the editor, optionally navigating to {@code screen} (null/blank/"editor" opens the main editor). */
    default void openScreen(String screen) {}

    void verification(BlockPos anchor, Map<BlockPos, Integer> blocks);

    void clearVerification();

    void aiEvent(AiChatEventPayload event);

    void permissions(Map<String, Boolean> permissions, boolean landProtectionActive, boolean singleplayerHost);

    void protectionPreview(BlockPos origin, int sizeX, int sizeY, int sizeZ, byte[] blockedBits);

    /** The blocks drawn with the loaded resource pack, {@code size} x {@code size} ABGR pixels. */
    int[] renderBlocks(Map<BlockPos, Integer> blocks, int size);

    /** Left the server: what it said about its version, permissions and protected land no longer holds. */
    void disconnected();
}
