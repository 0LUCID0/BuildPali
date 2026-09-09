package dev.buildpali.ai.platform.fabric.v1_21_1.command.support;

import net.minecraft.block.BlockState;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles spatial anchor resolution, offset command transformation, and terrain height detection.
 */
public final class AiSpatialAnchorHelper {
    private static final Logger LOG = LoggerFactory.getLogger(AiSpatialAnchorHelper.class);

    public static final Map<String, String> initialAnchorStrings = new ConcurrentHashMap<>();
    private static final java.util.regex.Pattern WHITESPACE_PATTERN = java.util.regex.Pattern.compile("\\s+");
    private static final java.util.regex.Pattern COMMA_PATTERN = java.util.regex.Pattern.compile(",");

    private static final String[] AERIAL_KEYWORDS = {
        "공중", "하늘", "떠있는", "떠 있는", "floating", "aerial", "sky", "flying",
        "구름", "cloud", "부유", "levitat", "airborne",
        "공중 도시", "하늘 섬", "sky island", "floating island",
        "비행", "flight", "hover"
    };

    private static final String[] GROUND_KEYWORDS = {
        "지상", "땅", "바닥", "ground", "floor", "base",
        "기초", "foundation", "underground", "지하"
    };

    private static final String[] GROUND_STRUCTURES = {
        "집", "house", "home", "건물", "building",
        "성", "castle", "fort", "fortress", "요새",
        "탑", "tower", "타워",
        "궁전", "palace", "저택", "mansion",
        "신전", "temple", "shrine", "사원",
        "피라미드", "pyramid",
        "다리", "bridge", "교량",
        "벽", "wall", "담",
        "문", "gate", "door",
        "마을", "village", "town", "도시", "city"
    };

    private static final String[] POSSIBLE_AERIAL_STRUCTURES = {
        "플랫폼", "platform",
        "전망대", "observatory", "lookout",
        "등대", "lighthouse", "beacon"
    };

    private AiSpatialAnchorHelper() {}

    public static String applyOffsetCommand(String cmd, String playerId) {
        if (cmd == null) return null;
        String trimmed = cmd.trim();
        if (trimmed.isEmpty()) return cmd;

        String lower = trimmed.toLowerCase(java.util.Locale.ROOT);
        if (!lower.startsWith("@offset ")) {
            LOG.warn("Missing @offset, skipping command: {}", cmd);
            return null;
        }

        String[] tokens = WHITESPACE_PATTERN.split(trimmed);
        if (tokens.length < 5) {
            LOG.warn("Invalid @offset format (less than 5 tokens): {}", cmd);
            return cmd;
        }

        int dx, dy, dz;
        try {
            dx = Integer.parseInt(tokens[1]);
            dy = Integer.parseInt(tokens[2]);
            dz = Integer.parseInt(tokens[3]);
        } catch (NumberFormatException e) {
            LOG.warn("Invalid @offset numbers: {}", cmd);
            return cmd;
        }

        String anchorString = initialAnchorStrings.get(playerId);
        if (anchorString == null) {
            LOG.warn("No initial anchor for player {}, skipping @offset injection", playerId);
            return cmd;
        }

        String[] parts = COMMA_PATTERN.split(anchorString);
        if (parts.length != 3) {
            LOG.warn("Invalid anchor format: {}", anchorString);
            return cmd;
        }

        int baseX, baseY, baseZ;
        try {
            baseX = Integer.parseInt(parts[0]);
            baseY = Integer.parseInt(parts[1]);
            baseZ = Integer.parseInt(parts[2]);
        } catch (NumberFormatException e) {
            LOG.warn("Failed to parse anchor coordinates: {}", anchorString);
            return cmd;
        }

        int x = baseX + dx;
        int y = baseY + dy;
        int z = baseZ + dz;

        StringBuilder out = new StringBuilder();
        for (int i = 5; i < tokens.length; i++) {
            if (i > 5) out.append(' ');
            out.append(tokens[i]);
        }

        return "bp " + out + " " + x + " " + y + " " + z;
    }

    public static int detectGroundLevel(ServerWorld world, int x, int z) {
        int topY = world.getTopY();
        int bottomY = world.getBottomY();
        BlockPos.Mutable blockPos = new BlockPos.Mutable(x, topY - 1, z);
        for (int y = topY - 1; y >= bottomY; y--) {
            blockPos.setY(y);
            BlockState blockState = world.getBlockState(blockPos);
            if (!blockState.isAir()) {
                return y + 1;
            }
        }
        return 0;
    }

    public static int[] resolveAnchor(ServerCommandSource source) {
        try {
            ServerPlayerEntity player = source.getPlayer();
            ServerWorld world = source.getWorld();
            if (player == null || world == null) return null;

            int[] selectionBounds = getSelectionBounds(player);
            if (selectionBounds != null) {
                int minX = selectionBounds[0];
                int minY = selectionBounds[1];
                int maxX = selectionBounds[3];
                int maxZ = selectionBounds[5];

                int centerX = (minX + maxX) / 2;
                int centerZ = (selectionBounds[2] + maxZ) / 2;
                int groundY = detectGroundLevel(world, centerX, centerZ);
                int baseY = Math.max(minY, groundY);
                return new int[] {centerX, baseY, centerZ};
            }

            HitResult hit = player.raycast(128.0, 0.0f, false);
            if (hit instanceof BlockHitResult blockHit) {
                BlockPos hitPos = blockHit.getBlockPos();
                int groundY = detectGroundLevel(world, hitPos.getX(), hitPos.getZ());
                return new int[] {hitPos.getX(), groundY, hitPos.getZ()};
            }

            BlockPos pos = player.getBlockPos();
            int groundY = detectGroundLevel(world, pos.getX(), pos.getZ());
            return new int[] {pos.getX(), groundY, pos.getZ()};
        } catch (Exception e) {
            return null;
        }
    }

    public static int[] getSelectionBounds(ServerPlayerEntity player) {
        try {
            Class<?> coreModClass = Class.forName("dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod");
            Object selService = coreModClass.getMethod("getPlayerSelection", String.class)
                    .invoke(null, player.getUuidAsString());

            if (selService != null) {
                boolean isComplete = (boolean) selService.getClass().getMethod("isComplete").invoke(selService);
                if (isComplete) {
                    Object min = selService.getClass().getMethod("getMin").invoke(selService);
                    Object max = selService.getClass().getMethod("getMax").invoke(selService);
                    if (min != null && max != null) {
                        int minX = (int) min.getClass().getMethod("getX").invoke(min);
                        int minY = (int) min.getClass().getMethod("getY").invoke(min);
                        int minZ = (int) min.getClass().getMethod("getZ").invoke(min);
                        int maxX = (int) max.getClass().getMethod("getX").invoke(max);
                        int maxY = (int) max.getClass().getMethod("getY").invoke(max);
                        int maxZ = (int) max.getClass().getMethod("getZ").invoke(max);
                        return new int[] {minX, minY, minZ, maxX, maxY, maxZ};
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    public static boolean isAerialStructure(String prompt) {
        if (prompt == null) return false;
        String lower = prompt.toLowerCase(java.util.Locale.ROOT);

        for (String keyword : AERIAL_KEYWORDS) {
            if (lower.contains(keyword)) return true;
        }

        for (String keyword : GROUND_KEYWORDS) {
            if (lower.contains(keyword)) return false;
        }

        for (String s : GROUND_STRUCTURES) {
            if (lower.contains(s)) return false;
        }

        for (String s : POSSIBLE_AERIAL_STRUCTURES) {
            if (lower.contains(s)) return false;
        }
        return false;
    }

    public static int[] adjustAnchorForStructureType(ServerCommandSource source,
                                                     int[] anchor,
                                                     boolean shouldBeAerial,
                                                     String prompt) {
        if (anchor == null || anchor.length != 3) return anchor;
        try {
            ServerPlayerEntity player = source.getPlayer();
            ServerWorld world = source.getWorld();
            if (player == null || world == null) return anchor;

            int x = anchor[0];
            int y = anchor[1];
            int z = anchor[2];

            int groundY = detectGroundLevel(world, x, z);
            int heightAboveGround = y - groundY;

            if (shouldBeAerial) {
                if (heightAboveGround >= 5) {
                    LOG.info("[AI ANCHOR] Aerial structure detected - keeping aerial Y={} (ground+{})", y, heightAboveGround);
                    source.sendFeedback(() -> Text.translatable("ai.anchor.aerial_keep"), false);
                    return anchor;
                } else {
                    int aerialY = groundY + 20;
                    LOG.info("[AI ANCHOR] Aerial structure but near ground - adjusting height: Y={} -> Y={}", y, aerialY);
                    source.sendFeedback(() -> Text.translatable("ai.anchor.aerial_lift"), false);
                    return new int[] {x, aerialY, z};
                }
            } else {
                if (heightAboveGround < 10) {
                    if (y != groundY) {
                        LOG.info("[AI ANCHOR] Ground structure - adjusting to ground: Y={} -> Y={}", y, groundY);
                        source.sendFeedback(() -> Text.translatable("ai.anchor.ground_adjust"), false);
                    }
                    return new int[] {x, groundY, z};
                } else {
                    final int delta = heightAboveGround;
                    LOG.info("[AI ANCHOR] Ground structure but in air - adjusting to ground: Y={} -> Y={} (-{} blocks)",
                            y, groundY, heightAboveGround);
                    source.sendFeedback(() -> Text.translatable("ai.anchor.ground_lower", delta), false);
                    return new int[] {x, groundY, z};
                }
            }
        } catch (Exception e) {
            LOG.warn("[AI ANCHOR] Coordinate adjustment failed: {}", e.getMessage());
            return anchor;
        }
    }
}