package dev.buildpali.core.platform.fabric.v1_21_1.service.system;

import com.mojang.authlib.GameProfile;
import dev.buildpali.core.logic.network.ProtectionPreviewLimit;
import dev.buildpali.core.logic.protection.LandProtectionChecker;
import dev.buildpali.core.platform.fabric.v1_21_1.command.ServerBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.KnownBuilders;
import dev.buildpali.core.platform.fabric.v1_21_1.command.OwnedBuilder;
import dev.buildpali.core.platform.fabric.v1_21_1.config.BuildPaliConfig;
import eu.pb4.common.protection.api.CommonProtection;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.entity.Entity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Whose land an edit would write on: Patbox's Common Protection API ({@code eu.pb4:common-protection-api}), which most
 * claim mods answer, and {@link OpacClaims} for the one that does not.
 * When a protection provider is present (and {@code landProtection} was not turned off), edits clip away blocks the
 * player cannot break/place instead of failing the entire command.
 */
public final class FabricLandProtectionService {

    public static final String NODE_BYPASS_PROTECTION = "buildpali.bypass.protection";

    private static final Logger LOG = LoggerFactory.getLogger("buildpali-protection");
    private static final ThreadLocal<BlockPos.Mutable> POS = ThreadLocal.withInitial(BlockPos.Mutable::new);

    private FabricLandProtectionService() {}

    public static void onServerStarted(MinecraftServer server) {
        try {
            Collection<Identifier> ids = CommonProtection.getProviderIds();
            if (ids == null || ids.isEmpty()) {
                LOG.info("Land protection check: no protection providers connected (땅 보호 검사: 연결된 곳 없음)");
            } else {
                LOG.info("Land protection check: {} provider(s) connected ({})", ids.size(), ids);
            }
            if (OpacClaims.connected()) LOG.info("Land protection check: Open Parties and Claims connected");
            String problem = problem();
            if (problem != null) LOG.warn(BuildPaliCoreFabricMod.getLocalizedString(problem));
        } catch (Throwable t) {
            LOG.info("Land protection check: no protection providers connected (땅 보호 검사: 연결된 곳 없음)", t);
        }
    }

    /**
     * Why claims are open to edits although a protection mod is installed: the key of the message for whoever manages the
     * server, or null when nothing is wrong.
     */
    static String problem(boolean enabled, Collection<Identifier> providers, boolean opacInstalled, boolean opacConnected) {
        boolean answers = providers.stream().anyMatch(id -> id.toString().contains("opac") || id.toString().contains("openpartiesandclaims"));
        if (opacInstalled && !opacConnected && !answers) return "msg.protection.opac_unconnected";
        return !enabled && (opacConnected || !providers.isEmpty()) ? "msg.protection.turned_off" : null;
    }

    private static String problem() {
        Collection<Identifier> ids = CommonProtection.getProviderIds();
        return problem(isConfigEnabled(), ids == null ? List.of() : ids,
            FabricLoader.getInstance().isModLoaded("openpartiesandclaims"), OpacClaims.connected());
    }

    /** Tells a player who manages the server that claims are open to edits, when they are. */
    public static void warnManager(ServerPlayerEntity player) {
        if (!PermissionService.managesServer(player.getCommandSource())) return;
        String problem = problem();
        if (problem != null) player.sendMessage(BuildPaliCoreFabricMod.msg(problem), false);
    }

    /** Whether {@code player} may change the one block at {@code pos} (a write outside an edit, like a glass foothold). */
    public static boolean mayChange(ServerWorld world, ServerPlayerEntity player, BlockPos pos) {
        return checkerFor(world, player).canModify(pos.getX(), pos.getY(), pos.getZ());
    }

    /** Those of {@code found} that stand where {@code player} may change blocks; the player is told how many don't. */
    public static <E extends Entity> List<E> open(ServerPlayerEntity player, Collection<E> found) {
        LandProtectionChecker checker = checkerFor(player.getServerWorld(), player);
        if (!checker.isActive()) return List.copyOf(found);
        List<E> open = new ArrayList<>();
        for (E e : found) {
            if (checker.canModify(e.getBlockX(), e.getBlockY(), e.getBlockZ())) open.add(e);
        }
        tellSkipped(player, found.size() - open.size());
        return open;
    }

    /** Whether {@code player} may put an entity at {@code pos}; the player is told when not. */
    public static boolean mayPlace(ServerPlayerEntity player, BlockPos pos) {
        boolean may = mayChange(player.getServerWorld(), player, pos);
        if (!may) tellSkipped(player, 1);
        return may;
    }

    /** Tells the player how many entities were left alone because of somebody else's land. */
    public static void tellSkipped(ServerPlayerEntity player, int entities) {
        if (entities > 0) player.sendMessage(BuildPaliCoreFabricMod.msg("msg.protection.skipped_entities", "count", entities), false);
    }

    public static boolean hasProviders() {
        try {
            Collection<Identifier> ids = CommonProtection.getProviderIds();
            return OpacClaims.connected() || ids != null && !ids.isEmpty();
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isConfigEnabled() {
        try {
            BuildPaliConfig cfg = BuildPaliCoreFabricMod.getConfig();
            return cfg != null && cfg.isLandProtection();
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isEnforcedFor(ServerPlayerEntity player) {
        if (player == null || !isConfigEnabled() || !hasProviders()) {
            return false;
        }
        return !PermissionService.hasPermission(player.getCommandSource(), NODE_BYPASS_PROTECTION, 4);
    }

    public static LandProtectionChecker checkerFor(ServerWorld world, ServerPlayerEntity player) {
        if (player instanceof OwnedBuilder builder) return checkerFor(world, builder);
        // the server's stand-in (command block, console) is no player whose land or claims could be asked about
        if (world == null || ServerBuilder.is(player) || !isEnforcedFor(player)) {
            return LandProtectionChecker.ALLOW_ALL;
        }
        final GameProfile profile = player.getGameProfile();
        final OpacClaims.Claims opac = OpacClaims.of(world, player);
        final boolean asksEachBlock = !CommonProtection.getProviderIds().isEmpty();
        return new LandProtectionChecker() {
            @Override
            public boolean canModify(int x, int y, int z) {
                BlockPos.Mutable bp = POS.get().set(x, y, z);
                return CommonProtection.canBreakBlock(world, bp, profile, player)
                    && CommonProtection.canPlaceBlock(world, bp, profile, player)
                    && (opac == null || opac.canModify(bp));
            }

            @Override
            public boolean mayProtectBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
                // not CommonProtection.isAreaProtected: Flan 1.12.9 says no for a box with somebody's claim in it, and
                // whole sections were written over the claim; only its answer for a single block holds
                return asksEachBlock || opac != null && opac.mayProtect(minX, minZ, maxX, maxZ);
            }
        };
    }

    /** An outside program's: the owner's claims, and only as far as the owner lets it reach. */
    private static LandProtectionChecker checkerFor(ServerWorld world, OwnedBuilder builder) {
        ServerPlayerEntity owner = builder.owner();
        LandProtectionChecker owners = owner == null ? LandProtectionChecker.ALLOW_ALL : checkerFor(world, owner);
        return new LandProtectionChecker() {
            @Override
            public boolean canModify(int x, int y, int z) {
                return owner != null && builder.reaches(x, y, z) && owners.canModify(x, y, z);
            }

            @Override
            public boolean mayProtectBox(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
                return owner == null || builder.reach() != KnownBuilders.Reach.EVERYWHERE
                    || owners.isActive() && owners.mayProtectBox(minX, minY, minZ, maxX, maxY, maxZ);
            }
        };
    }

    /**
     * Samples a compact bitset (LSB-first, x-major -> z -> y) of blocks denied by land protection inside the box.
     * Returns an empty byte array when protection is inactive, uncontested, or no blocks are blocked.
     */
    public static byte[] sampleBlockedBitset(ServerWorld world, ServerPlayerEntity player,
                                             BlockPos origin, int sizeX, int sizeY, int sizeZ) {
        if (world == null || origin == null || sizeX <= 0 || sizeY <= 0 || sizeZ <= 0) {
            return new byte[0];
        }
        if (Math.max(sizeX, Math.max(sizeY, sizeZ)) > ProtectionPreviewLimit.MAX_SIDE) {
            throw new IllegalArgumentException("a box over the preview's limit has no answer, and none would read as free");
        }
        int total = sizeX * sizeY * sizeZ;
        LandProtectionChecker checker = checkerFor(world, player);
        if (!checker.isActive()) {
            return new byte[0];
        }
        int ox = origin.getX();
        int oy = origin.getY();
        int oz = origin.getZ();
        if (!checker.mayProtectBox(ox, oy, oz, ox + sizeX - 1, oy + sizeY - 1, oz + sizeZ - 1)) {
            return new byte[0];
        }
        byte[] bits = new byte[(total + 7) >>> 3];
        boolean anyBlocked = false;
        int idx = 0;
        for (int y = 0; y < sizeY; y++) {
            for (int z = 0; z < sizeZ; z++) {
                for (int x = 0; x < sizeX; x++) {
                    if (!checker.canModify(ox + x, oy + y, oz + z)) {
                        bits[idx >>> 3] |= (byte) (1 << (idx & 7));
                        anyBlocked = true;
                    }
                    idx++;
                }
            }
        }
        return anyBlocked ? bits : new byte[0];
    }
}
