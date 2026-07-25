package dev.buildpali.core.logic.brush;
import java.util.Set;


import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * Manages brush bindings and brush tool instances for players.
 *
 * <p>BrushManager handles:</p>
 * <ul>
 *   <li>Binding brushes to specific items</li>
 *   <li>Per-player brush configurations</li>
 *   <li>Brush factory registration</li>
 *   <li>Interaction event routing</li>
 * </ul>
 *
 * <h2>Item Binding</h2>
 * <p>Brushes can be bound to items by item type (e.g., "minecraft:wooden_sword")
 * or by player-specific bindings (player can bind a brush to their held item).</p>
 *
 * @author BuildPali
 */
public class BrushManager {

    /**
     * Represents a player's brush binding to an item.
     */
    public static final class BrushBinding {
        private final String playerId;
        private final String itemId;
        private final BrushTool brush;
        private final long createdAt;

        public BrushBinding(String playerId, String itemId, BrushTool brush) {
            this.playerId = playerId;
            this.itemId = itemId;
            this.brush = brush;
            this.createdAt = System.currentTimeMillis();
        }

        public String getPlayerId() { return playerId; }
        public String getItemId() { return itemId; }
        public BrushTool getBrush() { return brush; }
        public long getCreatedAt() { return createdAt; }
    }

    // Player-specific brush bindings: playerId -> (itemId -> binding)
    private final Map<String, Map<String, BrushBinding>> playerBindings;

    // Global item-to-brush bindings (server-wide defaults)
    private final Map<String, BrushTool> globalBindings;

    // Brush type factories
    private final Map<String, Function<BrushConfig, BrushTool>> brushFactories;

    // Max bindings per player
    private final int maxBindingsPerPlayer;

    /**
     * Creates a new BrushManager with default settings.
     */
    public BrushManager() {
        this(10); // Default: 10 bindings per player
    }

    /**
     * Creates a new BrushManager.
     *
     * @param maxBindingsPerPlayer maximum brush bindings allowed per player
     */
    public BrushManager(int maxBindingsPerPlayer) {
        this.playerBindings = new ConcurrentHashMap<>();
        this.globalBindings = new ConcurrentHashMap<>();
        this.brushFactories = new ConcurrentHashMap<>();
        this.maxBindingsPerPlayer = maxBindingsPerPlayer;

        // Register default brush factories
        registerDefaultBrushes();
    }

    /**
     * Registers default brush type factories.
     */
    private void registerDefaultBrushes() {
        // Sphere brush
        brushFactories.put("sphere", config ->
            new SphereBrush(config.getSize(), config.getMaterial(), false));
        brushFactories.put("hollow_sphere", config ->
            new SphereBrush(config.getSize(), config.getMaterial(), true));

        // Cylinder brush
        brushFactories.put("cylinder", config ->
            new CylinderBrush(config.getSize(), config.getHeight(), config.getMaterial(), false));
        brushFactories.put("hollow_cylinder", config ->
            new CylinderBrush(config.getSize(), config.getHeight(), config.getMaterial(), true));
    }

    /**
     * Registers a brush factory for a custom brush type.
     *
     * @param brushId the brush type identifier
     * @param factory function to create the brush from config
     */
    public void registerBrushFactory(String brushId, Function<BrushConfig, BrushTool> factory) {
        brushFactories.put(brushId, factory);
    }

    // ========================================================================
    // Player Bindings
    // ========================================================================

    /**
     * Binds a brush to an item for a specific player.
     *
     * @param playerId the player's UUID
     * @param itemId the item identifier (e.g., "minecraft:wooden_sword")
     * @param brush the brush tool to bind
     * @return true if binding was successful
     */
    public boolean bindBrush(String playerId, String itemId, BrushTool brush) {
        Map<String, BrushBinding> bindings = playerBindings.computeIfAbsent(
            playerId, k -> new ConcurrentHashMap<>()
        );

        // Check max bindings limit
        if (!bindings.containsKey(itemId) && bindings.size() >= maxBindingsPerPlayer) {
            return false;
        }

        bindings.put(itemId, new BrushBinding(playerId, itemId, brush));
        return true;
    }

    /**
     * Unbinds a brush from an item for a specific player.
     *
     * @param playerId the player's UUID
     * @param itemId the item identifier
     * @return the removed binding, or null if none existed
     */
    public BrushBinding unbindBrush(String playerId, String itemId) {
        Map<String, BrushBinding> bindings = playerBindings.get(playerId);
        if (bindings == null) return null;
        return bindings.remove(itemId);
    }

    /**
     * Gets a player's brush binding for an item.
     *
     * @param playerId the player's UUID
     * @param itemId the item identifier
     * @return the bound brush, or null if no binding exists
     */
    public BrushTool getPlayerBrush(String playerId, String itemId) {
        // Check player-specific binding first
        Map<String, BrushBinding> bindings = playerBindings.get(playerId);
        if (bindings != null) {
            BrushBinding binding = bindings.get(itemId);
            if (binding != null) {
                return binding.getBrush();
            }
        }

        // Fall back to global binding
        return globalBindings.get(itemId);
    }

    /**
     * Gets all brush bindings for a player.
     *
     * @param playerId the player's UUID
     * @return unmodifiable map of item ID to bindings
     */
    public Map<String, BrushBinding> getPlayerBindings(String playerId) {
        Map<String, BrushBinding> bindings = playerBindings.get(playerId);
        return bindings != null ? Collections.unmodifiableMap(bindings) : Collections.emptyMap();
    }

    /**
     * Clears all brush bindings for a player.
     *
     * @param playerId the player's UUID
     */
    public void clearPlayerBindings(String playerId) {
        playerBindings.remove(playerId);
    }

    // ========================================================================
    // Global Bindings
    // ========================================================================

    /**
     * Sets a global brush binding for an item.
     * This applies to all players who don't have a player-specific binding.
     *
     * @param itemId the item identifier
     * @param brush the brush tool
     */
    public void setGlobalBinding(String itemId, BrushTool brush) {
        globalBindings.put(itemId, brush);
    }

    /**
     * Removes a global brush binding.
     *
     * @param itemId the item identifier
     * @return the removed brush, or null if none existed
     */
    public BrushTool removeGlobalBinding(String itemId) {
        return globalBindings.remove(itemId);
    }

    /**
     * Gets all global bindings.
     *
     * @return unmodifiable map of item ID to brush
     */
    public Map<String, BrushTool> getGlobalBindings() {
        return Collections.unmodifiableMap(globalBindings);
    }

    // ========================================================================
    // Brush Creation
    // ========================================================================

    /**
     * Creates a new brush instance from configuration.
     *
     * @param brushId the brush type identifier
     * @param config the brush configuration
     * @return the created brush, or null if brush type is unknown
     */
    public BrushTool createBrush(String brushId, BrushConfig config) {
        Function<BrushConfig, BrushTool> factory = brushFactories.get(brushId);
        if (factory == null) return null;
        return factory.apply(config);
    }

    /**
     * Creates a sphere brush with the given parameters.
     */
    public BrushTool createSphereBrush(int radius, Block material, boolean hollow) {
        return new SphereBrush(radius, material, hollow);
    }

    /**
     * Creates a cylinder brush with the given parameters.
     */
    public BrushTool createCylinderBrush(int radius, int height, Block material, boolean hollow) {
        return new CylinderBrush(radius, height, material, hollow);
    }

    // ========================================================================
    // Interaction Handling
    // ========================================================================

    /**
     * Handles a player interaction event.
     * Should be called from the platform's event listener.
     *
     * @param playerId the player's UUID
     * @param itemId the held item's identifier
     * @param targetPos the target block position (from ray trace)
     * @param hitFace the face that was hit
     * @param isPrimaryAction true for left-click, false for right-click
     * @param contextFactory factory to create the brush context
     * @return true if a brush was applied
     */
    public boolean handleInteraction(
            String playerId,
            String itemId,
            BlockPos3i targetPos,
            RayTraceResult.Direction hitFace,
            boolean isPrimaryAction,
            Function<BrushTool, BrushTool.BrushContext> contextFactory) {

        BrushTool brush = getPlayerBrush(playerId, itemId);
        if (brush == null) {
            return false;
        }

        BrushTool.BrushContext context = contextFactory.apply(brush);
        brush.apply(context);
        return true;
    }

    // ========================================================================
    // Configuration & Info
    // ========================================================================

    /**
     * Gets the maximum number of bindings allowed per player.
     */
    public int getMaxBindingsPerPlayer() {
        return maxBindingsPerPlayer;
    }

    /**
     * Gets all registered brush type IDs.
     */
    public Set<String> getRegisteredBrushTypes() {
        return Collections.unmodifiableSet(brushFactories.keySet());
    }

    /**
     * Checks if a brush type is registered.
     */
    public boolean isBrushTypeRegistered(String brushId) {
        return brushFactories.containsKey(brushId);
    }

    /**
     * Configuration for creating a brush.
     */
    public static final class BrushConfig {
        private int size = 5;
        private int height = 5;
        private Block material;
        private boolean hollow = false;

        public BrushConfig() {}

        public int getSize() { return size; }
        public BrushConfig setSize(int size) { this.size = size; return this; }

        public int getHeight() { return height; }
        public BrushConfig setHeight(int height) { this.height = height; return this; }

        public Block getMaterial() { return material; }
        public BrushConfig setMaterial(Block material) { this.material = material; return this; }

        public boolean isHollow() { return hollow; }
        public BrushConfig setHollow(boolean hollow) { this.hollow = hollow; return this; }
    }

    @Override
    public String toString() {
        return String.format("BrushManager[players=%d, global=%d, types=%d]",
            playerBindings.size(), globalBindings.size(), brushFactories.size());
    }
}

