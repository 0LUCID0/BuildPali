package dev.buildpali.core.platform.fabric.v1_21_1.client;
import dev.buildpali.core.platform.fabric.v1_21_1.network.VersionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.service.system.PermissionService;
import java.util.Map;
import net.minecraft.util.hit.BlockHitResult;


import dev.buildpali.core.platform.fabric.v1_21_1.network.WandActionPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.service.WandItems;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.Environment;
import net.fabricmc.api.EnvType;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.CustomPayload;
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
import dev.buildpali.core.platform.fabric.v1_21_1.network.NbtViewPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.OpenEditorPayload;
import dev.buildpali.core.platform.fabric.v1_21_1.network.AiChatEventPayload;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Client entry point of the core mod: receives the server's editor packets and turns wand clicks into server requests.
 *
 * <p>Parts: server-to-client packet receivers, handed to the editor ({@link EditorView}) · object thumbnails drawn for
 * the server · wand attack/use callbacks · client tick for air clicks · wand packet sending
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

        toEditor(VersionPayload.ID, (editor, p) -> editor.serverVersion(p.wire(), p.mod()));
        toEditor(SelectionCustomPayloads.GHOST_ID, (editor, p) -> editor.ghostBlocks(p.blocks(), p.clipboard(), p.whole()));
        register(SelectionCustomPayloads.SELECTION_ID, (p, context) -> {
            VisualizerClientInit.STATE.updateSelection(p.pos1(), p.pos2());   // the core's own box
            withEditor(editor -> editor.selection(p.pos1(), p.pos2()));
        });
        toEditor(SelectionCustomPayloads.SELECTION_SHAPE_ID, (editor, p) -> editor.selectionShape(p.packed(), p.part(), p.parts()));
        toEditor(SelectionCustomPayloads.REGISTRY_IDS_ID, (editor, p) -> editor.registryIds(p.kind(), p.ids()));
        toEditor(SelectionCustomPayloads.ALIAS_LIST_ID, (editor, p) -> editor.aliases(p.rows()));
        toEditor(SelectionCustomPayloads.MACRO_LIST_ID, (editor, p) -> editor.macros(p.rows()));
        toEditor(SelectionCustomPayloads.MACRO_STEPS_ID, (editor, p) -> editor.macroSteps(p.name(), p.steps()));
        toEditor(SelectionCustomPayloads.SCHEM_LIST_ID, (editor, p) -> editor.schematics(p.entries()));
        toEditor(SelectionCustomPayloads.SCHEM_THUMB_ID,
            (editor, p) -> editor.schematicThumbnail(p.name(), p.size(), p.pixels(), p.previewComplete()));
        toEditor(SelectionCustomPayloads.HISTORY_LIST_ID, (editor, p) -> editor.history(p.entries(), p.undoCount()));
        toEditor(SelectionCustomPayloads.CLIP_HISTORY_ID, (editor, p) -> editor.clipboardHistory(p.rows(), p.cursor(), p.received(), p.receivedCursor()));
        toEditor(SelectionCustomPayloads.JOBS_ID,
            (editor, p) -> editor.jobs(p.rows(), p.waiting(), p.msptHundredths(), p.queued()));
        toEditor(SelectionCustomPayloads.WORLD_RULES_ID, (editor, p) -> editor.worldRules(p.rules()));
        toEditor(NbtViewPayload.ID, (editor, p) -> editor.nbt(p.target(), p.snbt()));
        toEditor(OpenEditorPayload.ID, (editor, p) -> editor.openScreen(p.screen()));
        toEditor(SelectionCustomPayloads.VERIFY_ID, (editor, p) -> {
            if (p.clear()) editor.clearVerification();
            else editor.verification(p.anchor(), p.blocks());
        });
        toEditor(AiChatEventPayload.ID, EditorView::aiEvent);
        register(SelectionCustomPayloads.PERMISSIONS_SUMMARY_ID, (p, context) -> {
            survivalTools = Boolean.TRUE.equals(p.permissions().get(PermissionService.SURVIVAL_NODE));
            mayNavigate = Boolean.TRUE.equals(p.permissions().get(PermissionService.NAVIGATE_NODE));
            maySelect = Boolean.TRUE.equals(p.permissions().get("buildpali.selection"));
            withEditor(editor -> editor.permissions(p.permissions(), p.landProtectionActive(), p.singleplayerHost()));
        });
        toEditor(SelectionCustomPayloads.PROTECTION_PREVIEW_ID,
            (editor, p) -> editor.protectionPreview(p.origin(), p.sizeX(), p.sizeY(), p.sizeZ(), p.blockedBits()));
        register(ObjectThumbRequestPayload.ID,
            (p, context) -> context.client().execute(() -> withEditor(editor -> uploadThumbnail(editor, p))));

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            survivalTools = false;
            mayNavigate = false;
            maySelect = false;
            withEditor(EditorView::disconnected);
        });

        // Register client-side attack block callback for Shift+Left click
        AttackBlockCallback.EVENT.register(BuildPaliCoreFabricModClient::onAttackBlock);

        // Register client-side use item callback for Shift+Right click on air
        UseItemCallback.EVENT.register(BuildPaliCoreFabricModClient::onUseItem);

        // Register wand input handler for air clicks (tick-based for edge cases)
        ClientTickEvents.END_CLIENT_TICK.register(BuildPaliCoreFabricModClient::onClientTick);

        LOGGER.info("BuildPali Core client ready");
    }

    private static volatile EditorView editor;

    /** Called once by the GUI module when it starts (before any server is joined). */
    public static void setEditor(EditorView view) {
        editor = view;
    }

    private static void withEditor(Consumer<EditorView> action) {
        EditorView e = editor;
        if (e == null) return;   // the GUI module is not installed
        try {
            action.accept(e);
        } catch (RuntimeException failure) {   // thrown on, it would disconnect the client
            LOGGER.warn("The editor could not take a server packet", failure);
        }
    }

    private static <T extends CustomPayload> void toEditor(CustomPayload.Id<T> id, BiConsumer<EditorView, T> hand) {
        register(id, (payload, context) -> withEditor(e -> hand.accept(e, payload)));
    }

    /** One channel that cannot be registered must not stop the others. */
    private static <T extends CustomPayload> void register(CustomPayload.Id<T> id,
                                                           ClientPlayNetworking.PlayPayloadHandler<T> handler) {
        try {
            ClientPlayNetworking.registerGlobalReceiver(id, handler);
        } catch (RuntimeException e) {
            LOGGER.warn("Could not register the receiver of {}", id.id(), e);
        }
    }

    /** Draws an object archive's blocks with this player's textures, which a server cannot do, and sends the picture back. */
    private static void uploadThumbnail(EditorView editor, ObjectThumbRequestPayload request) {
        Map<BlockPos, Integer> blocks;
        try {
            blocks = ObjectThumbRequestPayload.unpackBlocks(request.lz4Blocks());
        } catch (Exception e) {
            LOGGER.warn("Could not read an object thumbnail request", e);
            return;
        }
        if (blocks.isEmpty()) return;
        int size = Math.max(16, Math.min(BlueprintThumbnail.MAX_THUMBNAIL_DIM, request.size()));
        byte[] picture = BlueprintThumbnail.encodeAbgrThumbnail(size, size, editor.renderBlocks(blocks, size));
        if (picture != null && ClientPlayNetworking.canSend(ObjectThumbUploadPayload.ID)) {
            ClientPlayNetworking.send(new ObjectThumbUploadPayload(request.archiveName(), picture));
        }
    }

    /**
     * Client-side attack block callback for wand left-click to set pos1.
     * - Normal left click: set pos1 to clicked block
     * - Shift + left click: hpos1 (long-range raycast on server)
     */
    private static ActionResult onAttackBlock(PlayerEntity player, World world, Hand hand, BlockPos pos, Direction direction) {
        if (!world.isClient() || !modeAllowsTools()) return ActionResult.PASS;
        // Wand behavior
        if (!maySelect || !isHoldingWand(player)) return ActionResult.PASS;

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
        if (mayNavigate && WandItems.isConfiguredNavWand(stack) && !player.isSneaking()) {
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

        if (!maySelect || !isHoldingWand(player)) return TypedActionResult.pass(stack);

        if (player.isSneaking()) {
            sendWandPacket("hpos2");
            return TypedActionResult.success(stack);
        }

        return TypedActionResult.pass(stack);
    }

    /** The server lets this player use the tools in survival mode (its permission summary). */
    private static volatile boolean survivalTools = false;
    /** The server lets this player use the compass, and the wooden axe as a wand; without it they are plain items. */
    private static volatile boolean mayNavigate = false, maySelect = false;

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
        boolean holdingCompass = mayNavigate && (WandItems.isConfiguredNavWand(main) || WandItems.isConfiguredNavWand(off));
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
        if (!maySelect || !isHoldingWand(player)) return;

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

