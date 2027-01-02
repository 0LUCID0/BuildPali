package dev.buildpali.core.platform.fabric.v1_21_1.network;

import dev.buildpali.core.logic.network.ProtectionPreviewLimit;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import dev.buildpali.core.logic.clipboard.transform.PasteStamp;
import dev.buildpali.api.world.BlockPos3i;
import net.minecraft.util.math.BlockPos;

import java.util.Map;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;

/**
 * Server-to-client packets that feed the editor: selection and its shape, ghost blocks, lists, jobs, thumbnails, permissions.
 * <p>Parts: selection and shape payloads · ghost and verify block payloads · list payloads (schematics, aliases, history,
 * clipboard, jobs, rules, registry ids) · thumbnails · permission and protection previews
 */
public final class SelectionCustomPayloads {
    private SelectionCustomPayloads() {}

    public static final CustomPayload.Id<SelectionPacketPayload> SELECTION_ID =
        new CustomPayload.Id<>(WireFormat.id("visualizer_selection"));

    public static final PacketCodec<PacketByteBuf, SelectionPacketPayload> SELECTION_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                try {
                    BlockPos p1 = payload != null && payload.pos1() != null ? payload.pos1() : BlockPos.ORIGIN;
                    BlockPos p2 = payload != null && payload.pos2() != null ? payload.pos2() : BlockPos.ORIGIN;
                    buf.writeBlockPos(p1);
                    buf.writeBlockPos(p2);
                    buf.writeByte(payload != null && payload.regionType() != null ? payload.regionType().id : 0);
                } catch (Throwable t) {
                    buf.writeBlockPos(BlockPos.ORIGIN);
                    buf.writeBlockPos(BlockPos.ORIGIN);
                    buf.writeByte(0);
                }
            },
            buf -> {
                try {
                    BlockPos p1 = buf.readBlockPos();
                    BlockPos p2 = buf.readBlockPos();
                    byte rId = buf.readByte();
                    return new SelectionPacketPayload(p1, p2, SelectionPackets.RegionType.of(rId));
                } catch (Throwable t) {
                    return new SelectionPacketPayload(BlockPos.ORIGIN, BlockPos.ORIGIN, SelectionPackets.RegionType.CUBOID);
                }
            }
        );

    public static final CustomPayload.Id<GhostPacketPayload> GHOST_ID =
        new CustomPayload.Id<>(WireFormat.id("visualizer_ghost"));

    public static final PacketCodec<PacketByteBuf, GhostPacketPayload> GHOST_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                try {
                    Map<BlockPos, Integer> map = payload != null && payload.blocks() != null ? payload.blocks() : Map.of();
                    buf.writeInt(map.size());
                    for (Map.Entry<BlockPos, Integer> e : map.entrySet()) {
                        if (e.getKey() != null) {
                            buf.writeBlockPos(e.getKey());
                            buf.writeInt(e.getValue() != null ? e.getValue() : 0);
                        }
                    }
                    buf.writeBoolean(payload == null || payload.clipboard());
                    buf.writeBoolean(payload == null || payload.whole());
                    if (payload != null && payload.box() != null) {
                        var box = payload.box();
                        for (var p : new BlockPos3i[]{box.min, box.max}) {
                            buf.writeInt(p.getX());
                            buf.writeInt(p.getY());
                            buf.writeInt(p.getZ());
                        }
                        buf.writeBoolean(payload.implicitAir());
                        buf.writeBoolean(payload.heights() != null);
                        if (payload.heights() != null) {
                            for (int y : payload.heights()) buf.writeVarInt(y);
                        }
                    }
                } catch (Throwable t) {
                    buf.writeInt(0);
                    buf.writeBoolean(true);
                    buf.writeBoolean(true);
                }
            },
            buf -> {
                try {
                    int size = Math.max(0, Math.min(100000, buf.readInt()));
                    Map<BlockPos, Integer> map = new HashMap<>(Math.min(1024, size));
                    for (int i = 0; i < size; i++) {
                        BlockPos p = buf.readBlockPos();
                        int id = buf.readInt();
                        map.put(p, id);
                    }
                    boolean clipboard = !buf.isReadable() || buf.readBoolean();
                    boolean whole = !buf.isReadable() || buf.readBoolean();
                    if (!clipboard || !buf.isReadable()) return new GhostPacketPayload(map, clipboard, whole);
                    var box = new PasteStamp.Box(BlockPos3i.of(buf.readInt(), buf.readInt(), buf.readInt()),
                        BlockPos3i.of(buf.readInt(), buf.readInt(), buf.readInt()));
                    boolean implicitAir = buf.readBoolean();
                    int[] heights = null;
                    if (buf.readBoolean()) {
                        if (whole || box.columns() > PasteStamp.Box.MAX_COLUMNS) throw new IllegalArgumentException("Invalid ghost footprint");
                        heights = new int[(int) box.columns()];
                        for (int i = 0; i < heights.length; i++) heights[i] = buf.readVarInt();
                    }
                    return new GhostPacketPayload(map, true, whole, box, heights, implicitAir);
                } catch (Throwable t) {
                    return new GhostPacketPayload(Map.of());
                }
            }
        );

    public record SelectionPacketPayload(BlockPos pos1, BlockPos pos2, SelectionPackets.RegionType regionType) implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return SELECTION_ID; }
    }

    /**
     * @param clipboard true: the player's clipboard (drives the paste preview);
     *                  false: a transient snapshot of the selection for a move/clone
     *                  drag. Both used to share one store, so a drag replaced what
     *                  the paste preview showed.
     * @param whole     false when blocks are missing: too many, or in chunks that are not loaded
     */
    public record GhostPacketPayload(Map<BlockPos, Integer> blocks, boolean clipboard, boolean whole,
                                     PasteStamp.Box box, int[] heights, boolean implicitAir) implements CustomPayload {
        public GhostPacketPayload(Map<BlockPos, Integer> blocks, boolean clipboard, boolean whole) {
            this(blocks, clipboard, whole, null, null, false);
        }

        public GhostPacketPayload(Map<BlockPos, Integer> blocks) {
            this(blocks, true, true);
        }

        @Override public Id<? extends CustomPayload> getId() { return GHOST_ID; }
    }

    // ── Schematic Verification ──────────────────────────────────────────────

    public static final CustomPayload.Id<VerifyPayload> VERIFY_ID =
        new CustomPayload.Id<>(WireFormat.id("schem_verify"));

    public static final PacketCodec<PacketByteBuf, VerifyPayload> VERIFY_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                try {
                    boolean clear = payload != null && payload.clear();
                    buf.writeBoolean(clear);
                    if (!clear && payload != null) {
                        buf.writeBlockPos(payload.anchor() != null ? payload.anchor() : BlockPos.ORIGIN);
                        Map<BlockPos, Integer> map = payload.blocks() != null ? payload.blocks() : Map.of();
                        buf.writeInt(map.size());
                        for (Map.Entry<BlockPos, Integer> e : map.entrySet()) {
                            if (e.getKey() != null) {
                                buf.writeBlockPos(e.getKey());
                                buf.writeInt(e.getValue() != null ? e.getValue() : 0);
                            }
                        }
                    }
                } catch (Throwable t) {
                    buf.writeBoolean(true);
                }
            },
            buf -> {
                try {
                    boolean clear = buf.readBoolean();
                    if (clear) return new VerifyPayload(null, null, true);
                    BlockPos anchor = buf.readBlockPos();
                    int size = Math.max(0, Math.min(100000, buf.readInt()));
                    Map<BlockPos, Integer> map = new HashMap<>(Math.min(1024, size));
                    for (int i = 0; i < size; i++) {
                        map.put(buf.readBlockPos(), buf.readInt());
                    }
                    return new VerifyPayload(anchor, map, false);
                } catch (Throwable t) {
                    return new VerifyPayload(null, null, true);
                }
            }
        );

    public record VerifyPayload(BlockPos anchor, Map<BlockPos, Integer> blocks, boolean clear)
            implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return VERIFY_ID; }
    }

    // ── Schematic (blueprint) list ──────────────────────────────────────────
    // Entries are "name formattedSize" (space-separated) so the browser panel can show both
    // without a second round trip.

    public static final CustomPayload.Id<SchemListPayload> SCHEM_LIST_ID =
        new CustomPayload.Id<>(WireFormat.id("schem_list"));

    private static final int MAX_SCHEM_ENTRIES = 4096;

    public static final PacketCodec<PacketByteBuf, SchemListPayload> SCHEM_LIST_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                try {
                    List<String> entries =
                        payload != null && payload.entries() != null ? payload.entries() : List.of();
                    int n = Math.min(entries.size(), MAX_SCHEM_ENTRIES);
                    buf.writeInt(n);
                    for (int i = 0; i < n; i++) {
                        String e = entries.get(i);
                        buf.writeString(e != null ? e : "", 512);
                    }
                } catch (Throwable t) {
                    buf.writeInt(0);
                }
            },
            buf -> {
                try {
                    int n = Math.max(0, Math.min(MAX_SCHEM_ENTRIES, buf.readInt()));
                    List<String> entries = new ArrayList<>(Math.min(256, n));
                    for (int i = 0; i < n; i++) entries.add(buf.readString(512));
                    return new SchemListPayload(entries);
                } catch (Throwable t) {
                    return new SchemListPayload(List.of());
                }
            }
        );

    public record SchemListPayload(List<String> entries) implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return SCHEM_LIST_ID; }
    }

    // ── Aliases ────────────────────────────────────────────────────────────
    // The aliases a player can run, for the editor's command palette: "name<TAB>usage<TAB>owner".

    public static final CustomPayload.Id<AliasListPayload> ALIAS_LIST_ID =
        new CustomPayload.Id<>(WireFormat.id("alias_list"));

    private static final int MAX_ALIAS_ROWS = 2048;

    public static final PacketCodec<PacketByteBuf, AliasListPayload> ALIAS_LIST_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                List<String> rows = payload != null && payload.rows() != null ? payload.rows() : List.of();
                int n = Math.min(rows.size(), MAX_ALIAS_ROWS);
                buf.writeInt(n);
                for (int i = 0; i < n; i++) buf.writeString(rows.get(i) != null ? rows.get(i) : "", 1024);
            },
            buf -> {
                int n = Math.max(0, Math.min(buf.readInt(), MAX_ALIAS_ROWS));
                List<String> rows = new ArrayList<>(n);
                for (int i = 0; i < n; i++) rows.add(buf.readString(1024));
                return new AliasListPayload(rows);
            }
        );

    public record AliasListPayload(List<String> rows) implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return ALIAS_LIST_ID; }
    }

    // ── Macros ─────────────────────────────────────────────────────────────
    // The macros a player can play: their names, then the steps of each as written ("" is the one being recorded).

    public static final CustomPayload.Id<MacroListPayload> MACRO_LIST_ID =
        new CustomPayload.Id<>(WireFormat.id("macro_list"));

    public static final PacketCodec<PacketByteBuf, MacroListPayload> MACRO_LIST_CODEC = PacketCodec.of(
        (payload, buf) -> buf.writeCollection(payload.rows(), (b, row) -> b.writeString(row)),
        buf -> new MacroListPayload(buf.readList(b -> b.readString())));

    public record MacroListPayload(List<String> rows) implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return MACRO_LIST_ID; }
    }

    public static final CustomPayload.Id<MacroStepsPayload> MACRO_STEPS_ID =
        new CustomPayload.Id<>(WireFormat.id("macro_steps"));

    public static final PacketCodec<PacketByteBuf, MacroStepsPayload> MACRO_STEPS_CODEC = PacketCodec.of(
        (payload, buf) -> {
            buf.writeString(payload.name());
            buf.writeCollection(payload.steps(), (b, step) -> b.writeString(step));
        },
        buf -> new MacroStepsPayload(buf.readString(), buf.readList(b -> b.readString())));

    public record MacroStepsPayload(String name, List<String> steps) implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return MACRO_STEPS_ID; }
    }

    // ── History timeline ────────────────────────────────────────────────────
    // The history view's rows: "time<TAB>what it did", undo side first (most recent first),
    // then the redo side (next first); undoCount says where one ends.

    public static final CustomPayload.Id<HistoryListPayload> HISTORY_LIST_ID =
        new CustomPayload.Id<>(WireFormat.id("history_list"));

    private static final int MAX_HISTORY_ENTRIES = 200;

    public static final PacketCodec<PacketByteBuf, HistoryListPayload> HISTORY_LIST_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                List<String> entries = payload.entries() == null ? List.of() : payload.entries();
                int n = Math.min(entries.size(), MAX_HISTORY_ENTRIES);
                buf.writeInt(Math.max(0, Math.min(n, payload.undoCount())));
                buf.writeInt(n);
                for (int i = 0; i < n; i++) buf.writeString(entries.get(i) == null ? "" : entries.get(i), 256);
            },
            buf -> {
                try {
                    int undo = buf.readInt();
                    int n = Math.max(0, Math.min(MAX_HISTORY_ENTRIES, buf.readInt()));
                    List<String> entries = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) entries.add(buf.readString(256));
                    return new HistoryListPayload(entries, Math.max(0, Math.min(n, undo)));
                } catch (Throwable t) {
                    return new HistoryListPayload(List.of(), 0);
                }
            }
        );

    public record HistoryListPayload(List<String> entries, int undoCount) implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return HISTORY_LIST_ID; }
    }

    // ── Clipboard history ───────────────────────────────────────────────────
    // The clipboard history modal's rows, oldest first as the server keeps them:
    // "HH:mm:ss<TAB>width<TAB>height<TAB>depth<TAB>blocks", and which one is the clipboard now (-1: none of them).
    // Then the ones other players sent, newest first, each with "<TAB>sender" added, and which of those it is.

    public static final CustomPayload.Id<ClipHistoryPayload> CLIP_HISTORY_ID =
        new CustomPayload.Id<>(WireFormat.id("clip_history"));

    public static final PacketCodec<PacketByteBuf, ClipHistoryPayload> CLIP_HISTORY_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                writeClipRows(buf, payload.rows());
                buf.writeInt(payload.cursor());
                writeClipRows(buf, payload.received());
                buf.writeInt(payload.receivedCursor());
            },
            buf -> {
                try {
                    return new ClipHistoryPayload(readClipRows(buf), buf.readInt(), readClipRows(buf), buf.readInt());
                } catch (Throwable t) {
                    return new ClipHistoryPayload(List.of(), -1, List.of(), -1);
                }
            }
        );

    private static void writeClipRows(PacketByteBuf buf, List<String> rows) {
        int n = rows == null ? 0 : Math.min(rows.size(), 32);
        buf.writeInt(n);
        for (int i = 0; i < n; i++) buf.writeString(rows.get(i) == null ? "" : rows.get(i), 128);
    }

    private static List<String> readClipRows(PacketByteBuf buf) {
        int n = Math.max(0, Math.min(32, buf.readInt()));
        List<String> rows = new ArrayList<>(n);
        for (int i = 0; i < n; i++) rows.add(buf.readString(128));
        return rows;
    }

    public record ClipHistoryPayload(List<String> rows, int cursor, List<String> received, int receivedCursor)
            implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return CLIP_HISTORY_ID; }
    }

    // ── Jobs ────────────────────────────────────────────────────────────────
    // The job monitor's rows, "number<TAB>name<TAB>percent<TAB>completed<TAB>total<TAB>paused<TAB>blocks/s<TAB>ms left"
    // (-1: not known), the jobs still waiting, the server's average tick in hundredths of a millisecond, and the
    // waiting jobs as "name<TAB>ms until it starts<TAB>ms until it's done" (-1: not known).

    public static final CustomPayload.Id<JobsPayload> JOBS_ID =
        new CustomPayload.Id<>(WireFormat.id("jobs"));

    private static final int MAX_JOBS = 64;

    public static final PacketCodec<PacketByteBuf, JobsPayload> JOBS_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                List<String> rows = payload.rows() == null ? List.of() : payload.rows();
                int n = Math.min(rows.size(), MAX_JOBS);
                buf.writeInt(n);
                for (int i = 0; i < n; i++) buf.writeString(rows.get(i) == null ? "" : rows.get(i), 256);
                buf.writeInt(payload.waiting());
                buf.writeInt(payload.msptHundredths());
                List<String> queued = payload.queued() == null ? List.of() : payload.queued();
                int m = Math.min(queued.size(), MAX_JOBS);
                buf.writeInt(m);
                for (int i = 0; i < m; i++) buf.writeString(queued.get(i) == null ? "" : queued.get(i), 256);
            },
            buf -> {
                try {
                    int n = Math.max(0, Math.min(MAX_JOBS, buf.readInt()));
                    List<String> rows = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) rows.add(buf.readString(256));
                    int waiting = buf.readInt();
                    int mspt = buf.readInt();
                    int m = Math.max(0, Math.min(MAX_JOBS, buf.readInt()));
                    List<String> queued = new ArrayList<>(m);
                    for (int i = 0; i < m; i++) queued.add(buf.readString(256));
                    return new JobsPayload(rows, waiting, mspt, queued);
                } catch (Throwable t) {
                    return new JobsPayload(List.of(), 0, 0, List.of());
                }
            }
        );

    public record JobsPayload(List<String> rows, int waiting, int msptHundredths,
                              List<String> queued) implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return JOBS_ID; }
    }

    // ── World rules ─────────────────────────────────────────────────────────
    // The world panel's rules as "name=value", so its levers show where each one stands.

    public static final CustomPayload.Id<WorldRulesPayload> WORLD_RULES_ID =
        new CustomPayload.Id<>(WireFormat.id("world_rules"));

    /** Every game rule the world has (vanilla's 51, BuildPali's own, other mods'): it was 32, which cut off the rules after "s". */
    private static final int MAX_WORLD_RULES = 256;

    public static final PacketCodec<PacketByteBuf, WorldRulesPayload> WORLD_RULES_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                List<String> rules = payload.rules() == null ? List.of() : payload.rules();
                int n = Math.min(rules.size(), MAX_WORLD_RULES);
                buf.writeInt(n);
                for (int i = 0; i < n; i++) buf.writeString(rules.get(i) == null ? "" : rules.get(i), 128);
            },
            buf -> {
                try {
                    int n = Math.max(0, Math.min(MAX_WORLD_RULES, buf.readInt()));
                    List<String> rules = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) rules.add(buf.readString(128));
                    return new WorldRulesPayload(rules);
                } catch (Throwable t) {
                    return new WorldRulesPayload(List.of());
                }
            }
        );

    public record WorldRulesPayload(List<String> rules) implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return WORLD_RULES_ID; }
    }

    // ── Selection shape ─────────────────────────────────────────────────────
    // The blocks of a selection that is not a plain box (magic select, union, sphere...), so
    // the client can show exactly what is selected. Empty: a plain box (or too big to send).

    public static final CustomPayload.Id<SelectionShapePayload> SELECTION_SHAPE_ID =
        new CustomPayload.Id<>(WireFormat.id("selection_shape"));

    /** Blocks in one part; a set of blocks goes in parts, up to {@link #MAX_SHAPE_PARTS} (it stopped at one part:
     *  a lasso or magic select over 16384 blocks showed as its box). */
    public static final int MAX_SHAPE_BLOCKS = 16384, MAX_SHAPE_PARTS = 16;

    public static final PacketCodec<PacketByteBuf, SelectionShapePayload> SELECTION_SHAPE_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                long[] packed = payload.packed() == null ? new long[0] : payload.packed();
                int n = Math.min(packed.length, MAX_SHAPE_BLOCKS);
                buf.writeVarInt(Math.max(0, payload.part()));
                buf.writeVarInt(Math.max(1, payload.parts()));
                buf.writeVarInt(n);
                for (int i = 0; i < n; i++) buf.writeLong(packed[i]);
            },
            buf -> {
                int part = Math.max(0, Math.min(MAX_SHAPE_PARTS - 1, buf.readVarInt()));
                int parts = Math.max(1, Math.min(MAX_SHAPE_PARTS, buf.readVarInt()));
                int n = Math.max(0, Math.min(MAX_SHAPE_BLOCKS, buf.readVarInt()));
                long[] packed = new long[n];
                for (int i = 0; i < n; i++) packed[i] = buf.readLong();
                return new SelectionShapePayload(packed, part, parts);
            }
        );

    /** @param packed {@code BlockPos.asLong()} of each selected block in this part; {@code part} of {@code parts} */
    public record SelectionShapePayload(long[] packed, int part, int parts) implements CustomPayload {
        public SelectionShapePayload(long[] packed) {
            this(packed, 0, 1);
        }

        @Override public Id<? extends CustomPayload> getId() { return SELECTION_SHAPE_ID; }
    }

    // ── Blueprint thumbnail ─────────────────────────────────────────────────
    // A size x size ABGR top-down picture of a blueprint for the browser.

    public static final CustomPayload.Id<SchemThumbPayload> SCHEM_THUMB_ID =
        new CustomPayload.Id<>(WireFormat.id("schem_thumb"));

    public static final int MAX_THUMB_SIZE = 128;

    public static final PacketCodec<PacketByteBuf, SchemThumbPayload> SCHEM_THUMB_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                buf.writeString(payload.name() == null ? "" : payload.name(), 512);
                int size = Math.max(0, Math.min(MAX_THUMB_SIZE, payload.size()));
                buf.writeVarInt(size);
                int[] px = payload.pixels() == null ? new int[0] : payload.pixels();
                for (int i = 0; i < size * size; i++) buf.writeInt(i < px.length ? px[i] : 0);
                buf.writeBoolean(payload.previewComplete());
            },
            buf -> {
                String name = buf.readString(512);
                int size = Math.max(0, Math.min(MAX_THUMB_SIZE, buf.readVarInt()));
                int[] px = new int[size * size];
                for (int i = 0; i < px.length; i++) px[i] = buf.readInt();
                return new SchemThumbPayload(name, size, px, buf.readBoolean());
            }
        );

    /**
     * @param previewComplete the paste preview sent with the load holds every block of the
     *                        blueprint, so the client can draw the picture with real textures
     */
    public record SchemThumbPayload(String name, int size, int[] pixels, boolean previewComplete) implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return SCHEM_THUMB_ID; }
    }
    // ── Registry ids ────────────────────────────────────────────────────────
    // Every id of a registry the client doesn't get by itself (configured features, structures: the server's own,
    // vanilla and modded), for the pickers. Asked for with the editor action "registry list <kind>".

    public static final CustomPayload.Id<RegistryIdsPayload> REGISTRY_IDS_ID =
        new CustomPayload.Id<>(WireFormat.id("registry_ids"));

    private static final int MAX_REGISTRY_IDS = 4096;

    /** The longest kind and entry the reply carries: a structure size kind names the structure ("structure_size:minecraft:trial_chambers" is 39), a selection shape line grows with each set operation. Past these the encode failed on the network thread and the connection dropped. */
    public static final int REGISTRY_KIND_MAX = 256, REGISTRY_ENTRY_MAX = 32767;

    public static final PacketCodec<PacketByteBuf, RegistryIdsPayload> REGISTRY_IDS_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                List<String> ids = payload.ids() == null ? List.of() : payload.ids();
                buf.writeString(payload.kind() == null ? "" : payload.kind(), REGISTRY_KIND_MAX);
                int n = Math.min(ids.size(), MAX_REGISTRY_IDS);
                buf.writeInt(n);
                for (int i = 0; i < n; i++) buf.writeString(ids.get(i) == null ? "" : ids.get(i), REGISTRY_ENTRY_MAX);
            },
            buf -> {
                try {
                    String kind = buf.readString(REGISTRY_KIND_MAX);
                    int n = Math.max(0, Math.min(MAX_REGISTRY_IDS, buf.readInt()));
                    List<String> ids = new ArrayList<>(n);
                    for (int i = 0; i < n; i++) ids.add(buf.readString(REGISTRY_ENTRY_MAX));
                    return new RegistryIdsPayload(kind, ids);
                } catch (Throwable t) {
                    return new RegistryIdsPayload("", List.of());
                }
            }
        );

    public record RegistryIdsPayload(String kind, List<String> ids) implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return REGISTRY_IDS_ID; }
    }

    // ── Permission summary (§9.5) ─────────────────────────────────────────────

    public static final CustomPayload.Id<PermissionSummaryPayload> PERMISSIONS_SUMMARY_ID =
        new CustomPayload.Id<>(WireFormat.id("permissions_summary"));

    private static final int MAX_PERMISSION_ENTRIES = 128;

    public static final PacketCodec<PacketByteBuf, PermissionSummaryPayload> PERMISSIONS_SUMMARY_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                try {
                    Map<String, Boolean> map = payload != null && payload.permissions() != null ? payload.permissions() : Map.of();
                    int n = Math.min(map.size(), MAX_PERMISSION_ENTRIES);
                    buf.writeVarInt(n);
                    int written = 0;
                    for (Map.Entry<String, Boolean> e : map.entrySet()) {
                        if (written >= n) break;
                        buf.writeString(e.getKey() == null ? "" : e.getKey(), 128);
                        buf.writeBoolean(Boolean.TRUE.equals(e.getValue()));
                        written++;
                    }
                    buf.writeBoolean(payload != null && payload.landProtectionActive());
                    buf.writeBoolean(payload != null && payload.singleplayerHost());
                } catch (Throwable t) {
                    buf.writeVarInt(0);
                    buf.writeBoolean(false);
                    buf.writeBoolean(false);
                }
            },
            buf -> {
                try {
                    int n = Math.max(0, Math.min(MAX_PERMISSION_ENTRIES, buf.readVarInt()));
                    Map<String, Boolean> map = new java.util.LinkedHashMap<>(n);
                    for (int i = 0; i < n; i++) {
                        String key = buf.readString(128);
                        boolean val = buf.readBoolean();
                        if (!key.isEmpty()) map.put(key, val);
                    }
                    boolean landProtection = buf.readBoolean();
                    boolean spHost = buf.readBoolean();
                    return new PermissionSummaryPayload(map, landProtection, spHost);
                } catch (Throwable t) {
                    return new PermissionSummaryPayload(Map.of(), false, false);
                }
            }
        );

    public record PermissionSummaryPayload(Map<String, Boolean> permissions, boolean landProtectionActive,
                                           boolean singleplayerHost) implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return PERMISSIONS_SUMMARY_ID; }
    }

    // ── Land protection preview bitset (§7 / §9.5) ────────────────────────────

    public static final CustomPayload.Id<ProtectionPreviewPayload> PROTECTION_PREVIEW_ID =
        new CustomPayload.Id<>(WireFormat.id("protection_preview"));

    private static final int MAX_PROTECTION_BYTES =
        ProtectionPreviewLimit.MAX_SIDE * ProtectionPreviewLimit.MAX_SIDE * ProtectionPreviewLimit.MAX_SIDE / 8;

    public static final PacketCodec<PacketByteBuf, ProtectionPreviewPayload> PROTECTION_PREVIEW_CODEC =
        PacketCodec.of(
            (payload, buf) -> {
                try {
                    BlockPos origin = payload != null && payload.origin() != null ? payload.origin() : BlockPos.ORIGIN;
                    buf.writeBlockPos(origin);
                    buf.writeVarInt(payload != null ? payload.sizeX() : 0);
                    buf.writeVarInt(payload != null ? payload.sizeY() : 0);
                    buf.writeVarInt(payload != null ? payload.sizeZ() : 0);
                    byte[] bits = payload != null && payload.blockedBits() != null ? payload.blockedBits() : new byte[0];
                    int len = Math.min(bits.length, MAX_PROTECTION_BYTES);
                    buf.writeVarInt(len);
                    if (len > 0) buf.writeBytes(bits, 0, len);
                } catch (Throwable t) {
                    buf.writeBlockPos(BlockPos.ORIGIN);
                    buf.writeVarInt(0);
                    buf.writeVarInt(0);
                    buf.writeVarInt(0);
                    buf.writeVarInt(0);
                }
            },
            buf -> {
                try {
                    BlockPos origin = buf.readBlockPos();
                    int sx = Math.max(0, Math.min(ProtectionPreviewLimit.MAX_SIDE, buf.readVarInt()));
                    int sy = Math.max(0, Math.min(ProtectionPreviewLimit.MAX_SIDE, buf.readVarInt()));
                    int sz = Math.max(0, Math.min(ProtectionPreviewLimit.MAX_SIDE, buf.readVarInt()));
                    int len = Math.max(0, Math.min(MAX_PROTECTION_BYTES, buf.readVarInt()));
                    byte[] bits = new byte[len];
                    if (len > 0) buf.readBytes(bits);
                    return new ProtectionPreviewPayload(origin, sx, sy, sz, bits);
                } catch (Throwable t) {
                    return new ProtectionPreviewPayload(BlockPos.ORIGIN, 0, 0, 0, new byte[0]);
                }
            }
        );

    public record ProtectionPreviewPayload(BlockPos origin, int sizeX, int sizeY, int sizeZ,
                                           byte[] blockedBits) implements CustomPayload {
        @Override public Id<? extends CustomPayload> getId() { return PROTECTION_PREVIEW_ID; }
    }
}
