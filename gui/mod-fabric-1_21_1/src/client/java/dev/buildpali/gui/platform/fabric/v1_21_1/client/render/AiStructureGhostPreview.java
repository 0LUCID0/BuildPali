package dev.buildpali.gui.platform.fabric.v1_21_1.client.render;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.input.ViewportRaycastManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Renders 3D holographic ghost block previews for proposed AI architectural structures
 * prior to physical world block placement.
 *
 * <p>All OpenGL {@link GhostMesh} uploads and releases happen lazily on the client render thread
 * inside {@link #render(MatrixStack, Vec3d, EditorState)}, so {@link #setPreviewBlocks},
 * {@link #previewCommands}, and {@link #clear} are safe to call from any thread.</p>
 */
public final class AiStructureGhostPreview {

    private static final int MAX_PREVIEW_BLOCKS = 16_384;
    private static final GhostMesh MESH = GhostMesh.blocks();

    private static Map<BlockPos, BlockState> pendingBlocks = new HashMap<>();
    private static BlockPos origin = BlockPos.ORIGIN;
    private static boolean active = false;
    private static boolean dirty = false;

    private AiStructureGhostPreview() {}

    public static synchronized boolean isActive() {
        return active && !pendingBlocks.isEmpty();
    }

    public static synchronized int getBlockCount() {
        return pendingBlocks.size();
    }

    public static synchronized void setPreviewBlocks(Map<BlockPos, BlockState> blocks, BlockPos baseOrigin) {
        if (blocks == null || blocks.isEmpty()) {
            clear();
            return;
        }
        pendingBlocks = new HashMap<>(blocks);
        origin = baseOrigin != null ? baseOrigin : resolveDefaultOrigin();
        active = true;
        dirty = true;
    }

    /**
     * Synthesizes a 3D holographic ghost block preview from a list of AI-generated BuildPali/vanilla commands.
     */
    public static synchronized int previewCommands(List<String> commands, BlockPos baseOrigin) {
        if (commands == null || commands.isEmpty()) {
            clear();
            return 0;
        }
        BlockPos resolvedOrigin = baseOrigin != null ? baseOrigin : resolveDefaultOrigin();
        Map<BlockPos, BlockState> blocks = new HashMap<>();

        for (String rawCmd : commands) {
            if (rawCmd == null || rawCmd.isBlank()) continue;
            if (blocks.size() >= MAX_PREVIEW_BLOCKS) break;
            synthesizeCommandBlocks(rawCmd.trim(), resolvedOrigin, blocks);
        }

        if (blocks.isEmpty()) {
            clear();
            return 0;
        }
        setPreviewBlocks(blocks, resolvedOrigin);
        return blocks.size();
    }

    public static BlockPos resolveDefaultOrigin() {
        EditorState state = EditorState.get();
        if (state.selectionPos1 != null) {
            return state.selectionPos1;
        }
        BlockHitResult hit = ViewportRaycastManager.previewHit();
        if (hit != null) {
            return hit.getBlockPos().offset(hit.getSide());
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.player != null) {
            return mc.player.getBlockPos().offset(mc.player.getHorizontalFacing(), 4);
        }
        return BlockPos.ORIGIN;
    }

    public static synchronized void clear() {
        pendingBlocks.clear();
        active = false;
        dirty = true;
    }

    public static synchronized void render(MatrixStack matrices, Vec3d cam, EditorState state) {
        if (dirty) {
            dirty = false;
            if (!active || pendingBlocks.isEmpty()) {
                MESH.close();
                return;
            }
            Map<BlockPos, BlockState> snapshot = new HashMap<>(pendingBlocks);
            MESH.buildBlocks(snapshot, snapshot, PreviewPalette.A_BLOCK);
        }
        if (!active || !state.ghostPreview) return;
        MESH.draw(matrices, cam, origin);
    }

    private static void synthesizeCommandBlocks(String cmd, BlockPos anchor, Map<BlockPos, BlockState> out) {
        int ox = 0, oy = 0, oz = 0;
        String work = cmd;
        if (work.toLowerCase(Locale.ROOT).startsWith("@offset ")) {
            String[] parts = work.split("\\s+", 5);
            if (parts.length >= 5) {
                ox = parseIntSafe(parts[1], 0);
                oy = parseIntSafe(parts[2], 0);
                oz = parseIntSafe(parts[3], 0);
                work = parts[4].trim();
            }
        }
        if (work.startsWith("/")) {
            work = work.substring(1).trim();
        }
        if (work.toLowerCase(Locale.ROOT).startsWith("bp ")) {
            work = work.substring(3).trim();
        }

        String[] tokens = work.split("\\s+");
        if (tokens.length < 2) return;
        String head = tokens[0].toLowerCase(Locale.ROOT);

        if ("shape".equals(head) && tokens.length >= 4) {
            String kind = tokens[1].toLowerCase(Locale.ROOT);
            BlockState state = resolveBlockState(tokens[2]);
            boolean hollow = work.toLowerCase(Locale.ROOT).endsWith(" hollow");

            if ("cylinder".equals(kind) && tokens.length >= 5) {
                int r = clamp(parseIntSafe(tokens[3], 3), 1, 24);
                int h = clamp(parseIntSafe(tokens[4], 6), 1, 48);
                addCylinder(ox, oy, oz, r, h, hollow, state, out);
            } else if ("cone".equals(kind) && tokens.length >= 5) {
                int r = clamp(parseIntSafe(tokens[3], 3), 1, 24);
                int h = clamp(parseIntSafe(tokens[4], 6), 1, 48);
                addCone(ox, oy, oz, r, h, state, out);
            } else if (("dome".equals(kind) || "sphere".equals(kind)) && tokens.length >= 4) {
                int r = clamp(parseIntSafe(tokens[3], 4), 1, 20);
                addDomeOrSphere(ox, oy, oz, r, "dome".equals(kind), state, out);
            } else if (("cuboid".equals(kind) || "box".equals(kind)) && tokens.length >= 6) {
                int w = clamp(parseIntSafe(tokens[3], 5), 1, 32);
                int h = clamp(parseIntSafe(tokens[4], 5), 1, 32);
                int d = clamp(parseIntSafe(tokens[5], 5), 1, 32);
                addBox(ox - w / 2, oy, oz - d / 2, ox + (w - 1) / 2, oy + h - 1, oz + (d - 1) / 2, hollow, state, out);
            } else if ("pyramid".equals(kind) && tokens.length >= 4) {
                int r = clamp(parseIntSafe(tokens[3], 4), 1, 24);
                int h = tokens.length >= 5 ? clamp(parseIntSafe(tokens[4], r), 1, 32) : r;
                addCone(ox, oy, oz, r, h, state, out);
            }
        } else if ("setblock".equals(head) && tokens.length >= 5) {
            int x = parseCoord(tokens[1], anchor.getX()) - anchor.getX() + ox;
            int y = parseCoord(tokens[2], anchor.getY()) - anchor.getY() + oy;
            int z = parseCoord(tokens[3], anchor.getZ()) - anchor.getZ() + oz;
            BlockState state = resolveBlockState(tokens[4]);
            if (out.size() < MAX_PREVIEW_BLOCKS) {
                out.put(new BlockPos(x, y, z), state);
            }
        } else if ("fill".equals(head) && tokens.length >= 8) {
            int x1 = parseCoord(tokens[1], anchor.getX()) - anchor.getX() + ox;
            int y1 = parseCoord(tokens[2], anchor.getY()) - anchor.getY() + oy;
            int z1 = parseCoord(tokens[3], anchor.getZ()) - anchor.getZ() + oz;
            int x2 = parseCoord(tokens[4], anchor.getX()) - anchor.getX() + ox;
            int y2 = parseCoord(tokens[5], anchor.getY()) - anchor.getY() + oy;
            int z2 = parseCoord(tokens[6], anchor.getZ()) - anchor.getZ() + oz;
            boolean hollow = work.toLowerCase(Locale.ROOT).contains(" hollow") || work.toLowerCase(Locale.ROOT).contains(" outline");
            BlockState state = resolveBlockState(tokens[7]);
            addBox(Math.min(x1, x2), Math.min(y1, y2), Math.min(z1, z2),
                    Math.max(x1, x2), Math.max(y1, y2), Math.max(z1, z2), hollow, state, out);
        }
    }

    private static void addCylinder(int ox, int oy, int oz, int r, int h, boolean hollow, BlockState state, Map<BlockPos, BlockState> out) {
        int r2 = r * r;
        int innerR2 = Math.max(0, (r - 1) * (r - 1));
        for (int dy = 0; dy < h && out.size() < MAX_PREVIEW_BLOCKS; dy++) {
            for (int dx = -r; dx <= r && out.size() < MAX_PREVIEW_BLOCKS; dx++) {
                for (int dz = -r; dz <= r && out.size() < MAX_PREVIEW_BLOCKS; dz++) {
                    int d2 = dx * dx + dz * dz;
                    if (d2 <= r2 && (!hollow || d2 >= innerR2 || dy == 0 || dy == h - 1)) {
                        out.put(new BlockPos(ox + dx, oy + dy, oz + dz), state);
                    }
                }
            }
        }
    }

    private static void addCone(int ox, int oy, int oz, int r, int h, BlockState state, Map<BlockPos, BlockState> out) {
        for (int dy = 0; dy < h && out.size() < MAX_PREVIEW_BLOCKS; dy++) {
            double layerR = Math.max(0.5, r * (1.0 - (double) dy / Math.max(1, h)));
            double r2 = layerR * layerR;
            double innerR2 = Math.max(0.0, (layerR - 1.0) * (layerR - 1.0));
            int ir = (int) Math.ceil(layerR);
            for (int dx = -ir; dx <= ir && out.size() < MAX_PREVIEW_BLOCKS; dx++) {
                for (int dz = -ir; dz <= ir && out.size() < MAX_PREVIEW_BLOCKS; dz++) {
                    int d2 = dx * dx + dz * dz;
                    if (d2 <= r2 && d2 >= innerR2) {
                        out.put(new BlockPos(ox + dx, oy + dy, oz + dz), state);
                    }
                }
            }
        }
    }

    private static void addDomeOrSphere(int ox, int oy, int oz, int r, boolean domeOnly, BlockState state, Map<BlockPos, BlockState> out) {
        int r2 = r * r;
        int innerR2 = Math.max(0, (r - 1) * (r - 1));
        int minY = domeOnly ? 0 : -r;
        for (int dy = minY; dy <= r && out.size() < MAX_PREVIEW_BLOCKS; dy++) {
            for (int dx = -r; dx <= r && out.size() < MAX_PREVIEW_BLOCKS; dx++) {
                for (int dz = -r; dz <= r && out.size() < MAX_PREVIEW_BLOCKS; dz++) {
                    int d2 = dx * dx + dy * dy + dz * dz;
                    if (d2 <= r2 && d2 >= innerR2) {
                        out.put(new BlockPos(ox + dx, oy + dy, oz + dz), state);
                    }
                }
            }
        }
    }

    private static void addBox(int x1, int y1, int z1, int x2, int y2, int z2, boolean hollow, BlockState state, Map<BlockPos, BlockState> out) {
        int mx1 = clamp(x1, -48, 48), mx2 = clamp(x2, -48, 48);
        int my1 = clamp(y1, -48, 64), my2 = clamp(y2, -48, 64);
        int mz1 = clamp(z1, -48, 48), mz2 = clamp(z2, -48, 48);
        for (int y = my1; y <= my2 && out.size() < MAX_PREVIEW_BLOCKS; y++) {
            for (int x = mx1; x <= mx2 && out.size() < MAX_PREVIEW_BLOCKS; x++) {
                for (int z = mz1; z <= mz2 && out.size() < MAX_PREVIEW_BLOCKS; z++) {
                    boolean boundary = (x == mx1 || x == mx2 || y == my1 || y == my2 || z == mz1 || z == mz2);
                    if (!hollow || boundary) {
                        out.put(new BlockPos(x, y, z), state);
                    }
                }
            }
        }
    }

    private static BlockState resolveBlockState(String pattern) {
        String id = GhostBlockRenderer.firstBlock(pattern);
        if (id != null) {
            Identifier key = Identifier.tryParse(id.contains(":") ? id : "minecraft:" + id);
            if (key != null && Registries.BLOCK.containsId(key)) {
                BlockState s = Registries.BLOCK.get(key).getDefaultState();
                if (!s.isAir()) return s;
            }
        }
        return Blocks.STONE_BRICKS.getDefaultState();
    }

    private static int parseCoord(String token, int base) {
        if (token.startsWith("~")) {
            return token.length() == 1 ? base : base + parseIntSafe(token.substring(1), 0);
        }
        return parseIntSafe(token, base);
    }

    private static int parseIntSafe(String s, int fallback) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Exception e) {
            return fallback;
        }
    }

    private static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
