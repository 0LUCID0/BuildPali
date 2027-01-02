package dev.buildpali.core.platform.fabric.v1_21_1.config;
import dev.buildpali.api.materials.UnknownMappingPolicy;
import dev.buildpali.core.logic.edit.operation.ClientUpdateBudget;
import dev.buildpali.core.logic.edit.operation.EditTickBudget;
import dev.buildpali.core.logic.permission.GroupLimits;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;


/**
 * Configuration class for BuildPali.
 * Manages all settings for the mod.
 */
public class BuildPaliConfig {

    public enum HistoryPersistenceMode {
        MEMORY,
        DISK,
        HYBRID
    }

    // Player settings
    private String wandItemId = "minecraft:wooden_axe";
    private String navWandItemId = "minecraft:compass";
    private boolean enableLocalization = true;
    private String fallbackLocale = "en_us";

    // Ray distance (unified for wand and hpos commands)
    private double rayTraceDistance = 256.0D;  // 16 chunks, reasonable default
    // Whether raycasts (hpos/wand) should consider fluids (water/lava) as hittable
    // Default: false (do not count fluids)
    private boolean includeFluids = false;

    // Server settings
    private HistoryPersistenceMode historyPersistenceMode = HistoryPersistenceMode.HYBRID;
    private int historyMaxSize = 20;
    private String historyDiskPath = "buildpali/history";
    private int historyMaxInMemory = 4;
    private int historyMaxMemoryMb = 32;
    private int historyMaxUndoCount = 20;
    /** What the kept undo steps of a world may take on disk, and as much again for its named snapshots. */
    private int historyMaxDiskMb = 1024;
    /** Undo steps older than this are forgotten. */
    private int historyKeepDays = 30;

    // Clipboard settings
    private int clipboardMaxBlocks = 500000;
    private int clipboardDiskThreshold = 100000;

    // Performance settings - Time budget based (no more blocksPerTick)
    private int tickTimeBudgetMs = EditTickBudget.DEFAULT_MS;  // server-thread time per tick for edits, in ms
    // Per-tick client chunk/byte cap for paced update packet delivery (closest watched chunks first, after light settles).
    private int maxClientChunksPerTick = ClientUpdateBudget.DEFAULT_CHUNKS_PER_TICK;
    private int maxClientBytesPerTick = ClientUpdateBudget.DEFAULT_BYTES_PER_TICK;
    // FastAsyncWorldEdit's way of writing: a block goes straight into its chunk section (see FabricWorldAccess).
    // Everyone's default; /bp system fast on|off sets it per player.
    private boolean fastEdits = true;
    // Edits skip blocks a land protection mod keeps from the player. On by itself: without such a mod it does nothing.
    private boolean landProtection = true;

    // Selection settings
    private int maxSelectionVolume = 10_000_000;  // 1000만 블록
    /** Server-wide maximum jobs waiting or running at once per player. */
    private int maxConcurrentJobs = 4;
    /** Optional per-group limits table keyed by group name ({@code buildpali.limits.<group>}). */
    private Map<String, GroupLimits.Entry> groupLimits = new LinkedHashMap<>();

    // Legacy mapping failure policy (controls how platform handles unknown legacy id:meta mappings)
    private UnknownMappingPolicy unknownMappingPolicy = UnknownMappingPolicy.WARN_AND_FALLBACK;
    // Fallback canonical id to use when policy instructs fallback (default: air)
    private String unknownMappingFallback = "minecraft:air";

    public String getWandItemId() {
        return wandItemId;
    }

    public void setWandItemId(String wandItemId) {
        this.wandItemId = wandItemId;
    }

    public String getNavWandItemId() {
        return navWandItemId;
    }

    public void setNavWandItemId(String navWandItemId) {
        if (navWandItemId != null && !navWandItemId.isBlank()) {
            this.navWandItemId = navWandItemId;
        }
    }

    /**
     * Gets the ray trace distance for wand and hpos commands.
     * @return distance in blocks
     */
    public double getRayTraceDistance() {
        return rayTraceDistance;
    }

    /**
     * Whether raycasts should include fluids (water/lava) as hittable blocks.
     */
    public boolean isIncludeFluids() {
        return includeFluids;
    }

    /**
     * Set whether raycasts should include fluids.
     */
    public void setIncludeFluids(boolean includeFluids) {
        this.includeFluids = includeFluids;
    }

    /**
     * Sets the ray trace distance for wand and hpos commands.
     * @param distance distance in blocks (16-1024)
     */
    public void setRayTraceDistance(double distance) {
        this.rayTraceDistance = Math.clamp(distance, 16.0, 1024.0);
    }

    public boolean isEnableLocalization() {
        return enableLocalization;
    }

    public void setEnableLocalization(boolean enableLocalization) {
        this.enableLocalization = enableLocalization;
    }

    public String getFallbackLocale() {
        return fallbackLocale;
    }

    public void setFallbackLocale(String fallbackLocale) {
        this.fallbackLocale = fallbackLocale;
    }

    public HistoryPersistenceMode getHistoryPersistenceMode() {
        return historyPersistenceMode;
    }

    public void setHistoryPersistenceMode(HistoryPersistenceMode historyPersistenceMode) {
        this.historyPersistenceMode = historyPersistenceMode != null ? historyPersistenceMode : HistoryPersistenceMode.HYBRID;
    }

    public int getHistoryMaxSize() {
        return historyMaxSize;
    }

    public void setHistoryMaxSize(int historyMaxSize) {
        if (historyMaxSize > 0) {
            this.historyMaxSize = historyMaxSize;
            if (this.historyMaxInMemory <= 0) {
                this.historyMaxInMemory = historyMaxSize;
            }
        }
    }

    public int getHistoryMaxInMemory() {
        int val = historyMaxInMemory > 0 ? historyMaxInMemory : 4;
        return Math.max(1, Math.min(1000, val));
    }

    public void setHistoryMaxInMemory(int historyMaxInMemory) {
        if (historyMaxInMemory > 0) {
            this.historyMaxInMemory = Math.max(1, Math.min(1000, historyMaxInMemory));
        }
    }

    public int getHistoryMaxMemoryMb() {
        return Math.max(4, Math.min(2048, historyMaxMemoryMb));
    }

    public void setHistoryMaxMemoryMb(int historyMaxMemoryMb) {
        this.historyMaxMemoryMb = Math.max(4, Math.min(2048, historyMaxMemoryMb));
    }

    public int getHistoryMaxDiskMb() {
        return Math.max(16, Math.min(1_048_576, historyMaxDiskMb));
    }

    public void setHistoryMaxDiskMb(int historyMaxDiskMb) {
        this.historyMaxDiskMb = Math.max(16, Math.min(1_048_576, historyMaxDiskMb));
    }

    public int getHistoryKeepDays() {
        return Math.max(1, Math.min(3650, historyKeepDays));
    }

    public void setHistoryKeepDays(int historyKeepDays) {
        this.historyKeepDays = Math.max(1, Math.min(3650, historyKeepDays));
    }

    public String getHistoryDiskPath() {
        return historyDiskPath;
    }

    public void setHistoryDiskPath(String historyDiskPath) {
        if (historyDiskPath != null && !historyDiskPath.isBlank()) {
            this.historyDiskPath = historyDiskPath;
        }
    }

    public int getHistoryMaxUndoCount() {
        return historyMaxUndoCount > 0 ? historyMaxUndoCount : 100;
    }

    public void setHistoryMaxUndoCount(int historyMaxUndoCount) {
        if (historyMaxUndoCount > 0) {
            this.historyMaxUndoCount = historyMaxUndoCount;
        }
    }

    /**
     * Get the time budget per tick in milliseconds.
     * This controls how much time BuildPali can use each server tick for block placement.
     * Default and bounds: {@link EditTickBudget}.
     */
    public int getTickTimeBudgetMs() {
        return EditTickBudget.clamp(tickTimeBudgetMs);
    }

    /** The budget of the supplied config, or {@link EditTickBudget#DEFAULT_MS} when none is loaded yet. */
    public static int tickTimeBudgetMs(Supplier<BuildPaliConfig> config) {
        BuildPaliConfig c = config != null ? config.get() : null;
        return c != null ? c.getTickTimeBudgetMs() : EditTickBudget.DEFAULT_MS;
    }

    /**
     * Set the time budget per tick in milliseconds.
     * @param ms clamped to {@link EditTickBudget#MIN_MS}..{@link EditTickBudget#MAX_MS}
     */
    public void setTickTimeBudgetMs(int ms) {
        this.tickTimeBudgetMs = EditTickBudget.clamp(ms);
    }

    /** Maximum number of edited chunks flushed to watching clients per tick. */
    public int getMaxClientChunksPerTick() {
        return ClientUpdateBudget.clampChunks(maxClientChunksPerTick);
    }

    public void setMaxClientChunksPerTick(int chunksPerTick) {
        this.maxClientChunksPerTick = ClientUpdateBudget.clampChunks(chunksPerTick);
    }

    /** Maximum estimated bytes of edited section updates flushed to watching clients per tick. */
    public int getMaxClientBytesPerTick() {
        return ClientUpdateBudget.clampBytes(maxClientBytesPerTick);
    }

    public void setMaxClientBytesPerTick(int bytesPerTick) {
        this.maxClientBytesPerTick = ClientUpdateBudget.clampBytes(bytesPerTick);
    }

    /** Whether edits write straight into chunk sections, for players who haven't chosen (/bp system fast). */
    public boolean isFastEdits() {
        return fastEdits;
    }

    public void setFastEdits(boolean fastEdits) {
        this.fastEdits = fastEdits;
    }

    public boolean isLandProtection() {
        return landProtection;
    }

    public void setLandProtection(boolean landProtection) {
        this.landProtection = landProtection;
    }

    public int getClipboardMaxBlocks() {
        return clipboardMaxBlocks;
    }

    public void setClipboardMaxBlocks(int max) {
        this.clipboardMaxBlocks = Math.max(1000, max);
    }

    public int getClipboardDiskThreshold() {
        return clipboardDiskThreshold;
    }

    // Clipboard disk threshold is configured via config file; setter removed because it was unused.
    // If runtime updates are needed in future, re-introduce with proper usage.

    public int getMaxSelectionVolume() {
        return maxSelectionVolume;
    }

    public int getMaxConcurrentJobs() {
        return Math.max(1, Math.min(64, maxConcurrentJobs));
    }

    public void setMaxConcurrentJobs(int maxConcurrentJobs) {
        this.maxConcurrentJobs = Math.max(1, Math.min(64, maxConcurrentJobs));
    }

    public Map<String, GroupLimits.Entry> getGroupLimits() {
        return groupLimits != null ? groupLimits : Map.of();
    }

    public void setGroupLimits(Map<String, GroupLimits.Entry> groupLimits) {
        this.groupLimits = groupLimits != null ? new LinkedHashMap<>(groupLimits) : new LinkedHashMap<>();
    }

    // Radius limits, by what an edit costs (sent to the editor: its sliders and Ctrl+wheel stop here). They were
    // numbers in the code that differed command to command (16, 20, 32, 64) and no server could change.
    /** A brush painted by dragging (dabs many times a second): terrain, sphere, feature and structure brushes. */
    private int maxBrushRadius = 64;
    /** A search radius around a point (e.g. the removemobs brush): scans entities/blocks without changing terrain shape. */
    private int maxSearchRadius = 128;
    /** A workload radius for volume/flood-style tools (flood, stacker) that bound total touched blocks. */
    private int maxWorkloadRadius = 256;
    /** A shape placed with one click, and the generators. */
    private int maxShapeRadius = 64;
    /** The biome brush (biomes are kept in 4x4x4 cells: light work). */
    private int maxBiomeRadius = 64;

    public int getMaxBrushRadius() {
        return Math.clamp(maxBrushRadius, 1, 128);
    }

    public int getMaxSearchRadius() {
        return Math.clamp(maxSearchRadius, 1, 512);
    }

    public int getMaxWorkloadRadius() {
        return Math.clamp(maxWorkloadRadius, 1, 512);
    }

    public int getMaxShapeRadius() {
        // the shape engine stops at its own MAX_RADIUS: more here would promise sliders what never gets built
        return Math.clamp(maxShapeRadius, 1, dev.buildpali.core.logic.shape.EditorShapes.MAX_RADIUS);
    }

    public int getMaxBiomeRadius() {
        return Math.clamp(maxBiomeRadius, 1, 256);
    }

    public void setMaxSelectionVolume(int maxVolume) {
        this.maxSelectionVolume = Math.max(1000, maxVolume);
    }

    public UnknownMappingPolicy getUnknownMappingPolicy() {
        return unknownMappingPolicy != null ? unknownMappingPolicy : UnknownMappingPolicy.WARN_AND_FALLBACK;
    }

    public void setUnknownMappingPolicy(UnknownMappingPolicy policy) {
        if (policy != null) this.unknownMappingPolicy = policy;
    }

    public String getUnknownMappingFallback() {
        return unknownMappingFallback != null ? unknownMappingFallback : "minecraft:air";
    }

    public void setUnknownMappingFallback(String fallback) {
        if (fallback != null && !fallback.isBlank()) this.unknownMappingFallback = fallback;
    }
}
