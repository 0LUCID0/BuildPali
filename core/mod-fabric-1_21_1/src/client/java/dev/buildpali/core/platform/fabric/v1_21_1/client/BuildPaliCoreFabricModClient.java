package dev.buildpali.core.platform.fabric.v1_21_1.client;

import dev.buildpali.core.platform.fabric.v1_21_1.network.WandActionPayload;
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

/**
 * BuildPali Core Fabric Client Mod Initializer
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
        LOGGER.info("================================");
        LOGGER.info("BuildPali Core Client Initializing");
        LOGGER.info("================================");

        // Note: PayloadTypeRegistry.playC2S() is registered on the server side (main entrypoint)

        // ── Register ghost-block (clipboard preview) S2C receiver ──
        try {
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.registerGlobalReceiver(
                dev.buildpali.core.platform.fabric.v1_21_1.network.SelectionCustomPayloads.GHOST_ID,
                (payload, context) -> {
                    java.util.Map<net.minecraft.util.math.BlockPos, Integer> blocks = payload.blocks();
                    // Forward to GUI module's ClipboardGhostStore via reflection
                    // (GUI mod is in a separate module; avoid compile-time dependency)
                    try {
                        Class<?> storeClass = Class.forName(
                            "dev.buildpali.gui.platform.fabric.v1_21_1.client.ClipboardGhostStore");
                        storeClass.getMethod("setBlocks", java.util.Map.class).invoke(null, blocks);
                    } catch (Exception ignored) {
                        // GUI mod not loaded or class not found — silently skip
                    }
                }
            );
        } catch (Exception e) {
            LOGGER.warn("Could not register ghost-block receiver: {}", e.getMessage());
        }

        // Register client-side attack block callback for Shift+Left click
        AttackBlockCallback.EVENT.register(BuildPaliCoreFabricModClient::onAttackBlock);

        // Register client-side use item callback for Shift+Right click on air
        UseItemCallback.EVENT.register(BuildPaliCoreFabricModClient::onUseItem);

        // Register wand input handler for air clicks (tick-based for edge cases)
        ClientTickEvents.END_CLIENT_TICK.register(BuildPaliCoreFabricModClient::onClientTick);

        LOGGER.info("BuildPali Core Client initialized successfully!");
    }

    /**
     * Client-side attack block callback for wand left-click to set pos1.
     * - Normal left click: set pos1 to clicked block
     * - Shift + left click: hpos1 (long-range raycast on server)
     */
    private static ActionResult onAttackBlock(PlayerEntity player, World world, Hand hand, BlockPos pos, Direction direction) {
        if (!world.isClient()) return ActionResult.PASS;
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
        if (!world.isClient()) return TypedActionResult.pass(stack);

        // If holding compass, perform raycast: if pointing at block, send 'thru' action, otherwise toggle compass
        if (stack.isOf(Items.COMPASS) && !player.isSneaking()) {
            // perform client-side raycast to detect target block
            var hit = player.raycast(256, 0, false);
            if (hit instanceof net.minecraft.util.hit.BlockHitResult blockHit) {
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

        ItemStack main = player.getMainHandStack();
        ItemStack off = player.getOffHandStack();
        boolean holdingCompass = main.isOf(Items.COMPASS) || off.isOf(Items.COMPASS);
        if (holdingCompass) {
            // Left click (attack) handling for compass: if clicking a block, let server handle via AttackBlockCallback.
            // If clicking air, toggle compass (send compass action).
            if (leftJustPressed && leftClickCooldown == 0) {
                leftClickCooldown = COOLDOWN_TICKS;
                var hit = player.raycast(256, 0, false);
                if (hit instanceof net.minecraft.util.hit.BlockHitResult) {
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

        // Handle Left Click (Attack key) - Only hpos uses raytracing
        if (leftJustPressed && leftClickCooldown == 0) {
            leftClickCooldown = COOLDOWN_TICKS;

            if (isSneaking) {
                // Shift + Left Click = hpos1 (long-range raytrace on server)
                sendWandPacket("hpos1");
            }
            // Normal left click on block is handled by AttackBlockCallback (WorldEdit-style)
            // Left click on air does nothing for pos1 (must click a block)
        }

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
        return player.getMainHandStack().isOf(Items.WOODEN_AXE) || player.getOffHandStack().isOf(Items.WOODEN_AXE);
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
