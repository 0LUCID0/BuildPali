package dev.buildpali.gui.integration;

import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads;
import dev.buildpali.core.platform.fabric.v1_21_1.client.EditorView;
import dev.buildpali.core.platform.fabric.v1_21_1.network.AiChatEventPayload;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintTextureRenderer;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AliasListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientProtectionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardHistoryStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.HistoryListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.JobListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.MacroListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.NbtViewStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ServerVersionStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.VerificationStore;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.WorldRuleStore;
import net.minecraft.util.math.BlockPos;

import java.util.List;
import java.util.Map;

/** Puts what the server sent, as the core client hands it over, into the editor's stores. */
public final class CoreEditorView implements EditorView {

    @Override
    public void serverVersion(int wire, String mod) {
        ServerVersionStore.set(wire, mod);
    }

    @Override
    public void ghostBlocks(SelectionCustomPayloads.GhostPacketPayload ghost) {
        if (ghost.clipboard()) ClipboardGhostStore.setClipboardBlocks(ghost);
        else ClipboardGhostStore.setDragBlocks(ghost.blocks(), ghost.whole());
    }

    @Override
    public void selection(BlockPos pos1, BlockPos pos2) {
        EditorState state = EditorState.get();
        // a corner held in the hand is the hand's: the server is sent only some steps of the drag, and its answer to one
        // of them would pull the box back
        if (state.boxDragging) return;
        state.updatePos1(pos1);
        state.updatePos2(pos2);
    }

    @Override
    public void selectionShape(long[] packed, int part, int parts) {
        SelectionShapeStore.setPart(packed, part, parts);
    }

    @Override
    public void registryIds(String kind, List<String> ids) {
        RegistryIdStore.set(kind, ids);
    }

    @Override
    public void aliases(List<String> rows) {
        AliasListStore.set(rows);
    }

    @Override
    public void macros(List<String> rows) {
        MacroListStore.setNames(rows);
    }

    @Override
    public void macroSteps(String name, List<String> steps) {
        MacroListStore.setSteps(name, steps);
    }

    @Override
    public void schematics(List<String> entries) {
        SchematicListStore.setEntries(entries);
    }

    @Override
    public void schematicThumbnail(String name, int size, int[] pixels, boolean previewComplete) {
        SchematicListStore.setThumbnail(name, size, pixels, previewComplete);
    }

    @Override
    public void history(List<String> entries, int undoCount) {
        HistoryListStore.set(entries, undoCount);
    }

    @Override
    public void clipboardHistory(List<String> rows, int cursor, List<String> received, int receivedCursor) {
        ClipboardHistoryStore.set(rows, cursor, received, receivedCursor);
    }

    @Override
    public void jobs(List<String> rows, int waiting, int msptHundredths, List<String> queued) {
        JobListStore.set(rows, waiting, msptHundredths, queued);
    }

    @Override
    public void worldRules(List<String> rules) {
        WorldRuleStore.set(rules);
    }

    @Override
    public void nbt(String target, String snbt) {
        NbtViewStore.set(target, snbt);
    }

    @Override
    public void openScreen(String screen) {
        dev.buildpali.gui.GuiManager.getInstance().openMainGui();
        if (screen != null && !screen.isBlank() && !"editor".equalsIgnoreCase(screen)) {
            var current = net.minecraft.client.MinecraftClient.getInstance().currentScreen;
            if (current instanceof dev.buildpali.gui.platform.fabric.v1_21_1.client.screen.BuildPaliEditorScreen editor) {
                editor.openScreen(screen);
            }
        }
    }

    @Override
    public void verification(BlockPos anchor, Map<BlockPos, Integer> blocks) {
        VerificationStore.setVerification(anchor, blocks);
    }

    @Override
    public void clearVerification() {
        VerificationStore.clear();
    }

    @Override
    public void aiEvent(AiChatEventPayload event) {
        AiSessionManager.onStructuredEvent(event.turnId(), event.kind(), event.text(), event.commands(), event.current(),
            event.total(), event.pendingApproval(), event.jobId());
    }

    @Override
    public void permissions(Map<String, Boolean> permissions, boolean landProtectionActive, boolean singleplayerHost) {
        ClientPermissionStore.set(permissions, landProtectionActive, singleplayerHost);
    }

    @Override
    public void protectionPreview(BlockPos origin, int sizeX, int sizeY, int sizeZ, byte[] blockedBits) {
        ClientProtectionStore.set(origin, sizeX, sizeY, sizeZ, blockedBits);
    }

    @Override
    public int[] renderBlocks(Map<BlockPos, Integer> blocks, int size) {
        return BlueprintTextureRenderer.render(blocks, size);
    }

    @Override
    public void disconnected() {
        ServerVersionStore.clear();
        ClientPermissionStore.reset();
        ClientProtectionStore.clear();
        MacroListStore.clear();
    }
}
