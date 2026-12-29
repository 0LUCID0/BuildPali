package dev.buildpali.core.platform.fabric.v1_21_1.client;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SculptActionPayload;
import java.util.Map;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.util.hit.BlockHitResult;


import dev.buildpali.core.platform.fabric.v1_21_1.network.WandActionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.service.WandItems;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.Environment;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.PickaxeItem;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.buildpali.core.platform.fabric.v1_21_1.io.BlueprintThumbnail;
import dev.buildpali.core.platform.fabric.v1_21_1.network.ObjectThumbRequestPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.ObjectThumbUploadPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads;
import dev.buildpali.core.platform.fabric.v1_21_1.network.VisualizerHandshakePayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.NbtViewPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.AiChatEventPayload;
import java.util.List;

/**
 * Client entry point of the core mod: receives the server's editor packets and turns wand clicks into server requests.
 *
 * <p>Parts: server-to-client packet receivers (selection, ghost blocks, lists, thumbnails, permissions) · disconnect
 * reset · wand attack/use callbacks · client tick for air clicks · wand packet sending
 */
@Environment(EnvType.CLIENT)
public class BuildPaliCoreFabricModClient implements ClientModInitializer {

    private static final Logger LOGGER = LoggerFactory.getLogger("buildpali-core-client");

    // Cooldown to prevent spam
    private static int leftClickCooldown = 0;
    private static int rightClickCooldown = 0;
    private static final int COOLDOWN_TICKS = 4; // 200ms cooldown


    @Override
    public void onInitializeClient() {

        // Note: All custom payload types (C2S, S2C, play, configuration) are already registered
        // in BuildPaliCoreFabricMod's common initializer which runs on both client and server.
        // Doing it again here would result in duplicate registration warnings.

        // ── Register ghost-block (clipboard preview) S2C receiver ──
        try {
            ClientPlayNetworking.registerGlobalReceiver(
                SelectionCustomPayloads.GHOST_ID,
                (payload, context) -> {
                    Map<BlockPos, Integer> blocks = payload.blocks();
                    // Forward to GUI module's ClipboardGhostStore via reflection; the flag keeps
                    // a move/clone drag snapshot from replacing the paste preview.
                    try {
                        Class<?> storeClass = Class.forName(
                            "dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardGhostStore");
                        storeClass.getMethod("setBlocks", Map.class, boolean.class)
                            .invoke(null, blocks, payload.clipboard());
                    } catch (Exception failure) {
                        LOGGER.debug("Could not hand a server payload to the editor (is the GUI mod there?)", failure);
                    }
                }
            );
        } catch (Exception e) {
            LOGGER.warn("Could not register ghost-block receiver", e);
        }

        // ── Register selection S2C receiver ──
        // Updates both the core VisualizerClientInit.STATE and the GUI EditorState (via reflection)
        try {
            ClientPlayNetworking.registerGlobalReceiver(
                SelectionCustomPayloads.SELECTION_ID,
                (payload, context) -> {
                    BlockPos p1 = payload.pos1();
                    BlockPos p2 = payload.pos2();

                    // Update core renderer state
                    VisualizerClientInit.STATE.updateSelection(p1, p2);

                    // Update GUI EditorState via reflection (GUI mod may not be loaded)
                    try {
                        Class<?> stateClass = Class.forName(
                            "dev.buildpali.gui.platform.fabric.v1_21_1.client.state.EditorState");
                        Object instance = stateClass.getMethod("get").invoke(null);
                        stateClass.getMethod("updatePos1", BlockPos.class)
                            .invoke(instance, p1);
                        stateClass.getMethod("updatePos2", BlockPos.class)
                            .invoke(instance, p2);
                    } catch (Exception failure) {
                        LOGGER.debug("Could not hand a server payload to the editor (is the GUI mod there?)", failure);
                    }
                }
            );
        } catch (Exception e) {
            LOGGER.warn("Could not register selection receiver", e);
        }

        // ── Registry ids (features, structures) for the pickers ──
        try {
            ClientPlayNetworking.registerGlobalReceiver(
                SelectionCustomPayloads.REGISTRY_IDS_ID,
                (payload, context) -> {
                    try {
                        Class<?> storeClass = Class.forName(
                            "dev.buildpali.gui.platform.fabric.v1_21_1.client.state.RegistryIdStore");
                        storeClass.getMethod("set", String.class, List.class).invoke(null, payload.kind(), payload.ids());
                    } catch (Exception failure) {
                        LOGGER.debug("Could not hand a server payload to the editor (is the GUI mod there?)", failure);
                    }
                }
            );
        } catch (Exception e) {
            LOGGER.warn("Could not register registry-ids receiver", e);
        }

        // ── Aliases the player can run, for the command palette ──
        try {
            ClientPlayNetworking.registerGlobalReceiver(SelectionCustomPayloads.ALIAS_LIST_ID, (payload, context) -> {
                try {
                    Class.forName("dev.buildpali.gui.platform.fabric.v1_21_1.client.state.AliasListStore")
                        .getMethod("set", List.class).invoke(null, payload.rows());
                } catch (Exception failure) {
                    LOGGER.debug("Could not hand a server payload to the editor (is the GUI mod there?)", failure);
                }
            });
        } catch (Exception e) {
            LOGGER.warn("Could not register alias-list receiver", e);
        }

        // ── Register schematic (blueprint) list S2C receiver ──
        try {
            ClientPlayNetworking.registerGlobalReceiver(
                SelectionCustomPayloads.SCHEM_LIST_ID,
                (payload, context) -> {
                    List<String> entries = payload.entries();
                    try {
                        Class<?> storeClass = Class.forName(
                            "dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore");
                        storeClass.getMethod("setEntries", List.class).invoke(null, entries);
                    } catch (Exception failure) {
                        LOGGER.debug("Could not hand a server payload to the editor (is the GUI mod there?)", failure);
                    }
                }
            );
        } catch (Exception e) {
            LOGGER.warn("Could not register schematic-list receiver", e);
        }

        // ── History timeline S2C receiver ──
        try {
            ClientPlayNetworking.registerGlobalReceiver(
                SelectionCustomPayloads.HISTORY_LIST_ID,
                (payload, context) -> {
                    try {
                        Class<?> storeClass = Class.forName(
                            "dev.buildpali.gui.platform.fabric.v1_21_1.client.state.HistoryListStore");
                        storeClass.getMethod("set", List.class, int.class)
                            .invoke(null, payload.entries(), payload.undoCount());
                    } catch (Exception failure) {
                        LOGGER.debug("Could not hand a server payload to the editor (is the GUI mod there?)", failure);
                    }
                }
            );
        } catch (Exception e) {
            LOGGER.warn("Could not register history-list receiver", e);
        }

        // ── NBT view S2C receiver (the NBT editor) ──
        try {
            ClientPlayNetworking.registerGlobalReceiver(
                NbtViewPayload.ID,
                (payload, context) -> {
                    try {
                        Class<?> storeClass = Class.forName(
                            "dev.buildpali.gui.platform.fabric.v1_21_1.client.state.NbtViewStore");
                        storeClass.getMethod("set", String.class, String.class)
                            .invoke(null, payload.target(), payload.snbt());
                    } catch (Exception failure) {
                        LOGGER.debug("Could not hand a server payload to the editor (is the GUI mod there?)", failure);
                    }
                }
            );
        } catch (Exception e) {
            LOGGER.warn("Could not register nbt-view receiver", e);
        }

        // ── Clipboard history S2C receiver ──
        try {
            ClientPlayNetworking.registerGlobalReceiver(
                SelectionCustomPayloads.CLIP_HISTORY_ID,
                (payload, context) -> {
                    try {
                        Class<?> storeClass = Class.forName(
                            "dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClipboardHistoryStore");
                        storeClass.getMethod("set", List.class, int.class)
                            .invoke(null, payload.rows(), payload.cursor());
                    } catch (Exception failure) {
                        LOGGER.debug("Could not hand a server payload to the editor (is the GUI mod there?)", failure);
                    }
                }
            );
        } catch (Exception e) {
            LOGGER.warn("Could not register clipboard-history receiver", e);
        }

        // ── Jobs S2C receiver (the job monitor) ──
        try {
            ClientPlayNetworking.registerGlobalReceiver(
                SelectionCustomPayloads.JOBS_ID,
                (payload, context) -> {
                    try {
                        Class<?> storeClass = Class.forName(
                            "dev.buildpali.gui.platform.fabric.v1_21_1.client.state.JobListStore");
                        storeClass.getMethod("set", List.class, int.class, int.class, List.class)
                            .invoke(null, payload.rows(), payload.waiting(), payload.msptHundredths(), payload.queued());
                    } catch (Exception failure) {
                        LOGGER.debug("Could not hand a server payload to the editor (is the GUI mod there?)", failure);
                    }
                }
            );
        } catch (Exception e) {
            LOGGER.warn("Could not register jobs receiver", e);
        }

        // ── World rules S2C receiver (the world panel's levers) ──
        try {
            ClientPlayNetworking.registerGlobalReceiver(
                SelectionCustomPayloads.WORLD_RULES_ID,
                (payload, context) -> {
                    try {
                        Class<?> storeClass = Class.forName(
                            "dev.buildpali.gui.platform.fabric.v1_21_1.client.state.WorldRuleStore");
                        storeClass.getMethod("set", List.class).invoke(null, payload.rules());
                    } catch (Exception failure) {
                        LOGGER.debug("Could not hand a server payload to the editor (is the GUI mod there?)", failure);
                    }
                }
            );
        } catch (Exception e) {
            LOGGER.warn("Could not register world-rules receiver", e);
        }

        // ── Selection shape S2C receiver (a selection that is not a plain box) ──
        try {
            ClientPlayNetworking.registerGlobalReceiver(
                SelectionCustomPayloads.SELECTION_SHAPE_ID,
                (payload, context) -> {
                    try {
                        Class<?> storeClass = Class.forName(
                            "dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SelectionShapeStore");
                        storeClass.getMethod("setPart", long[].class, int.class, int.class)
                            .invoke(null, (Object) payload.packed(), payload.part(), payload.parts());
                    } catch (Exception failure) {
                        LOGGER.debug("Could not hand a server payload to the editor (is the GUI mod there?)", failure);
                    }
                }
            );
        } catch (Exception e) {
            LOGGER.warn("Could not register selection-shape receiver", e);
        }

        // ── Blueprint thumbnail S2C receiver ──
        try {
            ClientPlayNetworking.registerGlobalReceiver(
                SelectionCustomPayloads.SCHEM_THUMB_ID,
                (payload, context) -> {
                    try {
                        Class<?> storeClass = Class.forName(
                            "dev.buildpali.gui.platform.fabric.v1_21_1.client.state.SchematicListStore");
                        storeClass.getMethod("setThumbnail", String.class, int.class, int[].class, boolean.class)
                            .invoke(null, payload.name(), payload.size(), payload.pixels(), payload.previewComplete());
                    } catch (Exception failure) {
                        LOGGER.debug("Could not hand a server payload to the editor (is the GUI mod there?)", failure);
                    }
                }
            );
        } catch (Exception e) {
            LOGGER.warn("Could not register blueprint-thumbnail receiver", e);
        }

        // ── Hybrid object-archive textured thumbnail S2C -> render -> C2S upload ──
        try {
            ClientPlayNetworking.registerGlobalReceiver(
                ObjectThumbRequestPayload.ID,
                (payload, context) -> {
                    try {
                        Map<BlockPos, Integer> blocks = ObjectThumbRequestPayload.unpackBlocks(payload.lz4Blocks());
                        if (blocks.isEmpty()) return;
                        MinecraftClient mc = context.client();
                        int size = Math.max(16, Math.min(BlueprintThumbnail.MAX_THUMBNAIL_DIM, payload.size()));
                        String archiveName = payload.archiveName();
                        mc.execute(() -> {
                            try {
                                Class<?> rendererClass = Class.forName(
                                    "dev.buildpali.gui.platform.fabric.v1_21_1.client.render.BlueprintTextureRenderer");
                                int[] pixels = (int[]) rendererClass
                                    .getMethod("render", Map.class, int.class)
                                    .invoke(null, blocks, size);
                                byte[] bpt1 = BlueprintThumbnail.encodeAbgrThumbnail(size, size, pixels);
                                if (bpt1 != null && ClientPlayNetworking.canSend(ObjectThumbUploadPayload.ID)) {
                                    ClientPlayNetworking.send(new ObjectThumbUploadPayload(archiveName, bpt1));
                                }
                            } catch (Exception failure) {
                                LOGGER.debug("Could not render textured object-archive thumbnail (is the GUI mod there?)", failure);
                            }
                        });
                    } catch (Exception failure) {
                        LOGGER.debug("Could not decode object-archive thumbnail request", failure);
                    }
                }
            );
        } catch (Exception e) {
            LOGGER.warn("Could not register object-archive thumbnail request receiver", e);
        }

        // ── Register schematic verification S2C receiver ──
        try {
            ClientPlayNetworking.registerGlobalReceiver(
                SelectionCustomPayloads.VERIFY_ID,
                (payload, context) -> {
                    if (payload.clear()) {
                        // Clear via reflection (GUI mod may not be loaded)
                        try {
                            Class<?> storeClass = Class.forName(
                                "dev.buildpali.gui.platform.fabric.v1_21_1.client.state.VerificationStore");
                            storeClass.getMethod("clear").invoke(null);
                        } catch (Exception failure) {
                            LOGGER.debug("Could not hand a server payload to the editor (is the GUI mod there?)", failure);
                        }
                    } else {
                        // Set verification data
                        try {
                            Class<?> storeClass = Class.forName(
                                "dev.buildpali.gui.platform.fabric.v1_21_1.client.state.VerificationStore");
                            storeClass.getMethod("setVerification",
                                BlockPos.class, Map.class)
                                .invoke(null, payload.anchor(), payload.blocks());
                        } catch (Exception failure) {
                            LOGGER.debug("Could not hand a server payload to the editor (is the GUI mod there?)", failure);
                        }
                    }
                }
            );
        } catch (Exception e) {
            LOGGER.warn("Could not register verification receiver", e);
        }

        // ── AI chat structured S2C receiver (separates LLM replies from logs) ──
        try {
            ClientPlayNetworking.registerGlobalReceiver(
                AiChatEventPayload.ID,
                (payload, context) -> context.client().execute(() -> {
                    try {
                        Class<?> mgrClass = Class.forName(
                            "dev.buildpali.gui.platform.fabric.v1_21_1.client.ai.AiSessionManager");
                        mgrClass.getMethod("onStructuredEvent",
                            String.class, String.class, String.class, List.class,
                            int.class, int.class, boolean.class, String.class)
                            .invoke(null,
                                payload.turnId(),
                                payload.kind(),
                                payload.text(),
                                payload.commands(),
                                payload.current(),
                                payload.total(),
                                payload.pendingApproval(),
                                payload.jobId());
                    } catch (Exception failure) {
                        LOGGER.debug("Could not hand an AI event payload to the editor (is the GUI mod there?)", failure);
                    }
                })
            );
        } catch (Exception e) {
            LOGGER.warn("Could not register AI chat event receiver", e);
        }

        // Register client-side attack block callback for Shift+Left click
        AttackBlockCallback.EVENT.register(BuildPaliCoreFabricModClient::onAttackBlock);

        // ── Permission summary S2C receiver (§9.5) ──
        try {
            ClientPlayNetworking.registerGlobalReceiver(
                SelectionCustomPayloads.PERMISSIONS_SUMMARY_ID,
                (payload, context) -> {
                    survivalTools = Boolean.TRUE.equals(payload.permissions().get(PermissionService.SURVIVAL_NODE));
                    try {
                        Class<?> storeClass = Class.forName(
                            "dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore");
                        storeClass.getMethod("set", Map.class, boolean.class, boolean.class)
                            .invoke(null, payload.permissions(), payload.landProtectionActive(), payload.singleplayerHost());
                    } catch (Exception failure) {
                        LOGGER.debug("Could not hand permission summary to the editor (is the GUI mod there?)", failure);
                    }
                }
            );
        } catch (Exception e) {
            LOGGER.warn("Could not register permission-summary receiver", e);
        }

        // ── Land protection preview S2C receiver (§7 / §9.5) ──
        try {
            ClientPlayNetworking.registerGlobalReceiver(
                SelectionCustomPayloads.PROTECTION_PREVIEW_ID,
                (payload, context) -> {
                    try {
                        Class<?> storeClass = Class.forName(
                            "dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientProtectionStore");
                        storeClass.getMethod("set", BlockPos.class, int.class, int.class, int.class, byte[].class)
                            .invoke(null, payload.origin(), payload.sizeX(), payload.sizeY(), payload.sizeZ(),
                                payload.blockedBits());
                    } catch (Exception failure) {
                        LOGGER.debug("Could not hand protection preview to the editor (is the GUI mod there?)", failure);
                    }
                }
            );
        } catch (Exception e) {
            LOGGER.warn("Could not register protection-preview receiver", e);
        }

        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            survivalTools = false;
            try {
                Class.forName("dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientPermissionStore")
                    .getMethod("reset").invoke(null);
                Class.forName("dev.buildpali.gui.platform.fabric.v1_21_1.client.state.ClientProtectionStore")
                    .getMethod("clear").invoke(null);
            } catch (Exception ignored) {
            }
        });

        // Register client-side use item callback for Shift+Right click on air
        UseItemCallback.EVENT.register(BuildPaliCoreFabricModClient::onUseItem);

        // Register wand input handler for air clicks (tick-based for edge cases)
        ClientTickEvents.END_CLIENT_TICK.register(BuildPaliCoreFabricModClient::onClientTick);

        LOGGER.info("BuildPali Core client ready");
    }

    /**
     * Client-side attack block callback for wand left-click to set pos1.
     * - Normal left click: set pos1 to clicked block
     * - Shift + left click: hpos1 (long-range raycast on server)
     */
    private static ActionResult onAttackBlock(PlayerEntity player, World world, Hand hand, BlockPos pos, Direction direction) {
        if (!world.isClient() || !modeAllowsTools()) return ActionResult.PASS;
        ItemStack stack = player.getStackInHand(hand);
        // Super-pick: if holding any pickaxe and sneaking, send super action
        if (stack.getItem() instanceof PickaxeItem) {
            if (player.isSneaking()) {
                sendWandPacket("super:" + pos.getX() + "," + pos.getY() + "," + pos.getZ());
                return ActionResult.SUCCESS;
            }
            return ActionResult.PASS;
        }
        // Wand behavior
        if (!isHoldingWand(player)) return ActionResult.PASS;

        if (player.isSneaking()) {
            // Shift + Left Click = hpos1 (long-range raytrace on server)
            sendWandPacket("hpos1");
        } else {
            // Normal Left Click = set pos1 to clicked block
            sendWandPacket("pos1:" + pos.getX() + "," + pos.getY() + "," + pos.getZ());
        }
        return ActionResult.SUCCESS; // Consume the event to prevent block breaking
    }

    /**
     * Client-side use item callback for Shift+Right click on air to trigger hpos2.
     */
    private static TypedActionResult<ItemStack> onUseItem(PlayerEntity player, World world, Hand hand) {
        ItemStack stack = player.getStackInHand(hand);
        if (!world.isClient() || !modeAllowsTools()) return TypedActionResult.pass(stack);

        // If holding nav wand, perform raycast: if pointing at block, send 'thru' action, otherwise toggle compass
        if (WandItems.isConfiguredNavWand(stack) && !player.isSneaking()) {
            // perform client-side raycast to detect target block
            var hit = player.raycast(256, 0, false);
            if (hit instanceof BlockHitResult blockHit) {
                BlockPos pos = blockHit.getBlockPos();
                sendWandPacket("thru:" + pos.getX() + "," + pos.getY() + "," + pos.getZ());
            } else {
                // no block in sight -> toggle compass mode
                sendWandPacket("compass");
            }
            return TypedActionResult.success(stack);
        }

        if (!isHoldingWand(player)) return TypedActionResult.pass(stack);

        if (player.isSneaking()) {
            sendWandPacket("hpos2");
            return TypedActionResult.success(stack);
        }

        return TypedActionResult.pass(stack);
    }

    /** The server lets this player use the tools in survival mode (its permission summary). */
    private static volatile boolean survivalTools = false;

    /** The server's rule (PermissionService.modeAllowsTools), so that a wooden axe or pickaxe stays one in survival. */
    private static boolean modeAllowsTools() {
        var manager = MinecraftClient.getInstance().interactionManager;
        return survivalTools || manager == null || !manager.getCurrentGameMode().isSurvivalLike();
    }

    // Track previous key states for edge detection
    private static boolean wasLeftPressed = false;
    private static boolean wasRightPressed = false;

    /**
     * Called every client tick to detect wand input that vanilla doesn't handle.
     * Specifically: left-click on air and shift+click for long-range selection.
     */
    private static void onClientTick(MinecraftClient client) {
        // Decrease cooldowns
        if (leftClickCooldown > 0) leftClickCooldown--;
        if (rightClickCooldown > 0) rightClickCooldown--;

        ClientPlayerEntity player = client.player;
        if (player == null) return;
        if (client.currentScreen != null) return; // Don't process when GUI is open
        if (client.getNetworkHandler() == null) return; // Not connected to server

        // First, handle compass left/right clicks on air (jumpto/thru)
        // Detect rising edge of key press using isPressed() (current pressed, previous not pressed)
        boolean isSneaking = player.isSneaking();
        boolean leftCurrentlyPressed = client.options.attackKey.isPressed();
        boolean rightCurrentlyPressed = client.options.useKey.isPressed();

        boolean leftJustPressed = leftCurrentlyPressed && !wasLeftPressed;
        boolean rightJustPressed = rightCurrentlyPressed && !wasRightPressed;

        // Update previous states early so other handlers see consistent state
        wasLeftPressed = leftCurrentlyPressed;
        wasRightPressed = rightCurrentlyPressed;

        if (!modeAllowsTools()) return;
        ItemStack main = player.getMainHandStack();
        ItemStack off = player.getOffHandStack();
        boolean holdingCompass = WandItems.isConfiguredNavWand(main) || WandItems.isConfiguredNavWand(off);
        if (holdingCompass) {
            // Left click (attack) handling for compass: if clicking a block, let server handle via AttackBlockCallback.
            // If clicking air, toggle compass (send compass action).
            if (leftJustPressed && leftClickCooldown == 0) {
                leftClickCooldown = COOLDOWN_TICKS;
                var hit = player.raycast(256, 0, false);
                if (hit instanceof BlockHitResult) {
                    // do nothing here - server will handle jumpto for block clicks
                    return;
                } else {
                    // toggle compass when clicking air
                    sendWandPacket("compass");
                    return;
                }
            }
            // Right click (use) handling for compass is handled in onUseItem
        }

        // Check if player is holding a wooden axe (wand)
        if (!isHoldingWand(player)) return;

        // Left click: on a block, AttackBlockCallback; sneaking into the air, the server sees the
        // arm swing and sets pos1 at the far block (LongRangeClickHandler) — sending "hpos1" too
        // counted the click twice (an interactive sphere took its centre and radius from one click)

        // Handle Right Click (Use key) - Only hpos uses raytracing
        if (rightJustPressed && rightClickCooldown == 0) {
            rightClickCooldown = COOLDOWN_TICKS;

            if (isSneaking) {
                // Shift + Right Click = hpos2 (long-range raytrace on server)
                sendWandPacket("hpos2");
            }
            // Normal right click on block is handled by UseBlockCallback (WorldEdit-style)
            // Right click on air does nothing for pos2 (must click a block)
        }
    }

    /**
     * Checks if the player is holding a wooden axe (wand item).
     */
    private static boolean isHoldingWand(PlayerEntity player) {
        if (player == null) return false;
        return WandItems.isConfiguredSelWand(player.getMainHandStack())
            || WandItems.isConfiguredSelWand(player.getOffHandStack());
    }

    /**
     * Sends a wand action packet to the server.
     */
    private static void sendWandPacket(String action) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.getNetworkHandler() != null) {
            ClientPlayNetworking.send(new WandActionPayload(action));
        }
    }
}

