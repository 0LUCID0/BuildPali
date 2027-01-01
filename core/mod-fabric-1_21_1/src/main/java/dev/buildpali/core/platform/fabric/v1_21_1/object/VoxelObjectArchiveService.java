package dev.buildpali.core.platform.fabric.v1_21_1.object;

import dev.buildpali.api.io.SafeFiles;
import dev.buildpali.api.clipboard.ClipboardBlockEntry;
import dev.buildpali.api.object.VoxelObject;
import dev.buildpali.core.logic.edit.operation.PackedBatchOperation;
import dev.buildpali.core.logic.object.VoxelObjectArchive;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ArchiveHeader;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ArchiveSummary;
import dev.buildpali.core.logic.object.VoxelObjectArchive.ObjectEntry;
import dev.buildpali.core.logic.object.VoxelObjectArchiveCodec;
import dev.buildpali.core.logic.object.VoxelObjectBaker;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.SessionEditRunner;
import dev.buildpali.core.platform.fabric.v1_21_1.io.BlueprintThumbnail;
import dev.buildpali.core.platform.fabric.v1_21_1.network.ObjectThumbRequestPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.world.FabricBlockStates;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import dev.buildpali.api.world.BlockPos3i;

/**
 * Manages persistence, summary inspection, and Track B streaming placement of BuildPali
 * {@code .bpobj} ({@code BPO1}) object-centric archives under {@code config/buildpali/objects/}.
 */
public final class VoxelObjectArchiveService {

    public static final String EXTENSION = ".bpobj";
    public static final int DEFAULT_THUMBNAIL_SIZE = 128;
    private static final long MAX_CLIENT_THUMB_CELLS = 4_000_000L;
    private static final Pattern SAFE_NAME = Pattern.compile("^[A-Za-z0-9._-]+$");

    private static volatile VoxelObjectArchiveService instance;

    private final Path objectsDir;
    private final Set<String> pendingClientThumbnails = ConcurrentHashMap.newKeySet();

    public VoxelObjectArchiveService(Path objectsDir) {
        this.objectsDir = Objects.requireNonNull(objectsDir, "objectsDir").toAbsolutePath().normalize();
    }

    public static VoxelObjectArchiveService getInstance() {
        VoxelObjectArchiveService current = instance;
        if (current == null) {
            Path defaultDir = FabricLoader.getInstance()
                .getConfigDir()
                .resolve("buildpali")
                .resolve("objects");
            current = new VoxelObjectArchiveService(defaultDir);
            instance = current;
        }
        return current;
    }

    /** Sanitizes an archive name (stripping optional {@code .bpobj}) and guards against traversal. */
    public String sanitizeName(String rawName) {
        String trimmed = rawName == null ? "" : rawName.trim();
        if (trimmed.endsWith(EXTENSION)) {
            trimmed = trimmed.substring(0, trimmed.length() - EXTENSION.length());
        }
        if (trimmed.isEmpty() || trimmed.equals(".") || trimmed.equals("..")
            || trimmed.contains("..") || !SAFE_NAME.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("Invalid archive name: " + rawName);
        }
        return trimmed;
    }

    public Path resolveArchivePath(String rawName) {
        String clean = sanitizeName(rawName);
        Path target = objectsDir.resolve(clean + EXTENSION).normalize();
        if (!target.startsWith(objectsDir)) {
            throw new IllegalArgumentException("Archive path escapes storage directory: " + rawName);
        }
        return target;
    }

    public SaveResult saveSessionObjects(
        String rawName,
        List<VoxelObject> objects,
        boolean renderThumbnail
    ) throws IOException {
        return saveSessionObjects(rawName, objects, renderThumbnail, null);
    }

    public SaveResult saveSessionObjects(
        String rawName,
        List<VoxelObject> objects,
        boolean renderThumbnail,
        String playerUuid
    ) throws IOException {
        if (objects == null || objects.isEmpty()) {
            throw new IllegalArgumentException("No objects to save");
        }
        String cleanName = sanitizeName(rawName);
        Path file = resolveArchivePath(cleanName);

        byte[] thumbnail = renderThumbnail ? tryRenderThumbnail(objects, playerUuid) : null;
        int dataVersion = tryGetDataVersion();
        List<ObjectEntry> entries = new ArrayList<>(objects.size());
        for (VoxelObject obj : objects) {
            entries.add(new ObjectEntry(obj, null, -1));
        }

        VoxelObjectArchive archive = new VoxelObjectArchive(
            new ArchiveHeader(1, dataVersion, System.currentTimeMillis(), cleanName),
            entries,
            thumbnail,
            -1
        );
        byte[] bytes = VoxelObjectArchiveCodec.writeArchive(archive);
        Files.createDirectories(objectsDir);
        SafeFiles.write(file, bytes);

        ArchiveSummary summary = VoxelObjectArchiveCodec.readSummary(bytes);
        return new SaveResult(
            cleanName,
            file,
            bytes.length,
            summary.objects().size(),
            summary.assetCount(),
            thumbnail != null
        );
    }

    /**
     * If the saving player runs a BuildPali client, asks their client to render a higher-detail
     * block-textured {@code BPT1} thumbnail via {@code BlueprintTextureRenderer} and upload it
     * back to upgrade {@code THMB}.
     */
    public boolean requestClientTexturedThumbnail(
        ServerPlayerEntity player,
        String rawName,
        List<VoxelObject> objects
    ) {
        if (player == null || objects == null || objects.isEmpty()) {
            return false;
        }
        try {
            if (!ServerPlayNetworking.canSend(player, ObjectThumbRequestPayload.ID)) {
                return false;
            }
            String cleanName = sanitizeName(rawName);
            byte[] packedBlocks = packClientThumbnailBlocks(objects);
            if (packedBlocks == null || packedBlocks.length > ObjectThumbRequestPayload.MAX_PAYLOAD_BYTES) {
                return false;
            }
            registerPendingClientThumbnail(player.getUuidAsString(), cleanName);
            ServerPlayNetworking.send(
                player,
                new ObjectThumbRequestPayload(cleanName, DEFAULT_THUMBNAIL_SIZE, packedBlocks)
            );
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public void registerPendingClientThumbnail(String playerUuid, String rawName) {
        if (playerUuid == null || playerUuid.isEmpty()) return;
        String cleanName = sanitizeName(rawName);
        if (pendingClientThumbnails.size() > 1024) {
            pendingClientThumbnails.clear();
        }
        pendingClientThumbnails.add(pendingKey(playerUuid, cleanName));
    }

    public void forgetPendingRequests(String playerUuid) {
        if (playerUuid == null || playerUuid.isEmpty()) return;
        String prefix = playerUuid + ":";
        pendingClientThumbnails.removeIf(k -> k.startsWith(prefix));
    }

    /**
     * Validates and writes an uploaded client-rendered {@code BPT1} thumbnail into the archive's
     * {@code THMB} section if the player had an outstanding save request for that archive.
     */
    public boolean acceptClientThumbnail(String playerUuid, String rawName, byte[] bpt1Bytes) throws IOException {
        if (playerUuid == null || playerUuid.isEmpty() || bpt1Bytes == null || bpt1Bytes.length == 0) {
            return false;
        }
        String cleanName = sanitizeName(rawName);
        if (!pendingClientThumbnails.remove(pendingKey(playerUuid, cleanName))) {
            return false;
        }
        BlueprintThumbnail.decodeAbgrThumbnail(bpt1Bytes);
        Path file = resolveExistingArchivePath(cleanName);
        VoxelObjectArchiveCodec.replaceThumbnail(file, bpt1Bytes);
        return true;
    }

    private static String pendingKey(String playerUuid, String cleanName) {
        return playerUuid + ":" + cleanName;
    }

    private static byte[] packClientThumbnailBlocks(List<VoxelObject> objects) {
        List<ClipboardBlockEntry> baked = new ArrayList<>();
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (VoxelObject obj : objects) {
            if (obj == null || !obj.metadata().isVisible() || obj.blocks().isEmpty()) {
                continue;
            }
            for (ClipboardBlockEntry entry : VoxelObjectBaker.bake(obj).blocks().values()) {
                if (entry.block() == null) continue;
                baked.add(entry);
                if (baked.size() > ObjectThumbRequestPayload.MAX_REQUEST_BLOCKS) {
                    return null;
                }
                BlockPos3i p = entry.position();
                if (p.getX() < minX) minX = p.getX();
                if (p.getY() < minY) minY = p.getY();
                if (p.getZ() < minZ) minZ = p.getZ();
                if (p.getX() > maxX) maxX = p.getX();
                if (p.getY() > maxY) maxY = p.getY();
                if (p.getZ() > maxZ) maxZ = p.getZ();
            }
        }
        if (baked.isEmpty()) {
            return null;
        }
        long w = maxX - minX + 1L;
        long h = maxY - minY + 1L;
        long l = maxZ - minZ + 1L;
        if (w <= 0 || h <= 0 || l <= 0 || w * h * l > MAX_CLIENT_THUMB_CELLS) {
            return null;
        }

        Map<String, Integer> resolvedIds = new HashMap<>();
        Map<BlockPos, Integer> relative = new HashMap<>(baked.size());
        for (ClipboardBlockEntry entry : baked) {
            String key = entry.block().getId() + entry.block().getProperties();
            Integer stateId = resolvedIds.get(key);
            if (stateId == null) {
                stateId = resolveRawStateId(entry.block());
                resolvedIds.put(key, stateId);
            }
            if (stateId < 0) continue;
            BlockPos3i p = entry.position();
            relative.put(new BlockPos(p.getX() - minX, p.getY() - minY, p.getZ() - minZ), stateId);
        }
        return ObjectThumbRequestPayload.packBlocks(relative);
    }

    private static int resolveRawStateId(dev.buildpali.api.world.Block block) {
        Identifier id = Identifier.tryParse(block.getId());
        if (id == null || !Registries.BLOCK.containsId(id)) {
            return -1;
        }
        BlockState state = FabricBlockStates.withProperties(
            Registries.BLOCK.get(id).getDefaultState(),
            block.getProperties()
        );
        if (state.isAir() || state.getRenderType() == BlockRenderType.INVISIBLE) {
            return -1;
        }
        return net.minecraft.block.Block.getRawIdFromState(state);
    }

    public VoxelObjectArchive loadIntoSession(
        String rawName,
        VoxelObjectSessionManager sessionManager,
        String playerUuid
    ) throws IOException {
        Path file = resolveExistingArchivePath(rawName);
        VoxelObjectArchive archive = VoxelObjectArchiveCodec.read(file);
        sessionManager.registerArchiveObjects(playerUuid, archive.objects());
        return archive;
    }

    public ArchiveSummary readSummary(String rawName) throws IOException {
        Path file = resolveExistingArchivePath(rawName);
        return VoxelObjectArchiveCodec.readSummary(file);
    }

    /**
     * Track B direct world paste: decodes {@code BPO1} directly to {@link PackedBatchOperation}
     * and submits to {@link SessionEditRunner#applyPackedBatches}.
     */
    public PasteResult pasteArchive(
        ServerPlayerEntity player,
        String rawName,
        boolean includeHidden
    ) throws IOException {
        Path file = resolveExistingArchivePath(rawName);
        byte[] bytes = Files.readAllBytes(file);
        String clean = sanitizeName(rawName);
        List<PackedBatchOperation> batches = VoxelObjectArchiveCodec.bakeToPackedBatches(
            bytes,
            "bpobj-" + clean,
            player.getUuidAsString(),
            0,
            includeHidden
        );
        int queuedBlocks = SessionEditRunner.applyPackedBatches(player, batches);
        if (queuedBlocks < 0) return new PasteResult(clean, 0, 0);   // over the limits of the player's group
        restoreEntities(player, bytes, "Paste object archive " + clean);
        return new PasteResult(clean, batches.size(), queuedBlocks);
    }

    /** Encodes entities within the bounding box of {@code objects} into the archive's optional {@code ENTS} section. */
    public void saveSessionEntities(ServerPlayerEntity player, List<VoxelObject> objects, Path archiveFile) throws IOException {
        if (player == null || objects == null || objects.isEmpty() || archiveFile == null) return;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        boolean any = false;
        for (VoxelObject obj : objects) {
            if (obj == null || obj.blocks().isEmpty()) continue;
            for (BlockPos3i p : VoxelObjectBaker.bake(obj).blocks().keySet()) {
                any = true;
                minX = Math.min(minX, p.getX());
                minY = Math.min(minY, p.getY());
                minZ = Math.min(minZ, p.getZ());
                maxX = Math.max(maxX, p.getX());
                maxY = Math.max(maxY, p.getY());
                maxZ = Math.max(maxZ, p.getZ());
            }
        }
        if (!any) return;
        var entities = dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.EntityCopies.read(
            player.getServerWorld(),
            BlockPos3i.of(minX, minY, minZ),
            BlockPos3i.of(maxX, maxY, maxZ),
            null,
            dev.buildpali.core.logic.clipboard.EntityFilter.ALL
        );
        if (entities.isEmpty()) return;
        java.io.ByteArrayOutputStream baos = new java.io.ByteArrayOutputStream();
        try (java.io.DataOutputStream out = new java.io.DataOutputStream(baos)) {
            out.writeInt(entities.size());
            for (var e : entities) {
                out.writeDouble(minX + e.x);
                out.writeDouble(minY + e.y);
                out.writeDouble(minZ + e.z);
                net.minecraft.nbt.NbtIo.write((net.minecraft.nbt.NbtElement) e.data, out);
            }
        }
        VoxelObjectArchiveCodec.replaceEntities(archiveFile, baos.toByteArray());
    }

    private static void restoreEntities(ServerPlayerEntity player, byte[] archiveBytes, String description) {
        try {
            byte[] raw = VoxelObjectArchiveCodec.readEntities(archiveBytes);
            if (raw == null || raw.length == 0) return;
            List<dev.buildpali.core.logic.clipboard.ClipboardEntity> list = new ArrayList<>();
            try (java.io.DataInputStream in = new java.io.DataInputStream(new java.io.ByteArrayInputStream(raw))) {
                int count = in.readInt();
                for (int i = 0; i < count; i++) {
                    double x = in.readDouble();
                    double y = in.readDouble();
                    double z = in.readDouble();
                    net.minecraft.nbt.NbtCompound nbt = net.minecraft.nbt.NbtIo.readCompound(in);
                    if (nbt != null) {
                        list.add(new dev.buildpali.core.logic.clipboard.ClipboardEntity(x, y, z, nbt, true));
                    }
                }
            }
            if (!list.isEmpty()) {
                dev.buildpali.core.platform.fabric.v1_21_1.service.clipboard.EntityCopies.place(
                    player, list, List.of(BlockPos3i.of(0, 0, 0)), description);
            }
        } catch (IOException | RuntimeException ignored) {
            // Keep pasted blocks even if an archive's ENTS section cannot be decoded.
        }
    }

    public List<String> listArchives() throws IOException {
        if (!Files.exists(objectsDir)) {
            return Collections.emptyList();
        }
        List<String> names = new ArrayList<>();
        try (Stream<Path> stream = Files.list(objectsDir)) {
            stream.filter(Files::isRegularFile)
                .map(p -> p.getFileName().toString())
                .filter(name -> name.endsWith(EXTENSION))
                .map(name -> name.substring(0, name.length() - EXTENSION.length()))
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .forEach(names::add);
        }
        return names;
    }

    public boolean deleteArchive(String rawName) throws IOException {
        Path file = resolveArchivePath(rawName);
        return Files.deleteIfExists(file);
    }

    private Path resolveExistingArchivePath(String rawName) throws FileNotFoundException {
        Path file = resolveArchivePath(rawName);
        if (!Files.isRegularFile(file)) {
            throw new FileNotFoundException("Archive not found: " + file.getFileName());
        }
        return file;
    }

    private static byte[] tryRenderThumbnail(List<VoxelObject> objects, String playerUuid) {
        try {
            return BlueprintThumbnail.renderObjectArchiveThumbnail(objects, DEFAULT_THUMBNAIL_SIZE, playerUuid);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static int tryGetDataVersion() {
        try {
            return SharedConstants.getGameVersion().getSaveVersion().getId();
        } catch (Throwable ignored) {
            return 0;
        }
    }

    public record SaveResult(
        String name,
        Path path,
        long byteSize,
        int objectCount,
        int uniqueAssetCount,
        boolean hasThumbnail
    ) {}

    public record PasteResult(
        String name,
        int batchCount,
        int blockCount
    ) {}
}
