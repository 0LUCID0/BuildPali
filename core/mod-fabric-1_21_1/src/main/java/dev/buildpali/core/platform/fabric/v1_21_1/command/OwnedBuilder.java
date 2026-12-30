package dev.buildpali.core.platform.fabric.v1_21_1.command;

import com.mojang.authlib.GameProfile;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Builds for a player who let it in, without being one (an outside program): it has a name, a selection, a clipboard
 * and an undo of its own, but no rights of its own.
 *
 * <p>Every permission and land claim is asked of its owner at that moment, so it never may do more than the owner, and
 * nothing at all while the owner is not in the game. {@link KnownBuilders.Reach} narrows where it may write further.
 */
public final class OwnedBuilder extends FakePlayer {

    private final KnownBuilders.Known known;
    private final int ownerLevel;
    private final List<String> told = new ArrayList<>();

    private OwnedBuilder(ServerWorld world, KnownBuilders.Known known, int ownerLevel) {
        super(world, new GameProfile(known.id(), known.name()));
        this.known = known;
        this.ownerLevel = ownerLevel;
    }

    /** The builder {@code id}, standing where its owner stands; null when there is none or the owner is not in the game. */
    public static OwnedBuilder of(MinecraftServer server, UUID id) {
        KnownBuilders.Known known = KnownBuilders.known(id);
        ServerPlayerEntity owner = known == null || server == null ? null : server.getPlayerManager().getPlayer(known.owner());
        if (owner == null) return null;
        OwnedBuilder b = new OwnedBuilder(owner.getServerWorld(), known, server.getPermissionLevel(owner.getGameProfile()));
        b.refreshPositionAndAngles(owner.getX(), owner.getY(), owner.getZ(), owner.getYaw(), owner.getPitch());
        return b;
    }

    /** The player with this id: one in the game, or a builder whose owner is. */
    public static ServerPlayerEntity playerOrBuilder(MinecraftServer server, UUID id) {
        ServerPlayerEntity player = server.getPlayerManager().getPlayer(id);
        return player != null ? player : of(server, id);
    }

    /** Whose limits count for {@code player}: the owner's for a builder. */
    public static String answersFor(ServerPlayerEntity player) {
        return player instanceof OwnedBuilder b ? b.known.owner().toString() : player.getUuidAsString();
    }

    /** The owner while in the game, else null. */
    public ServerPlayerEntity owner() {
        return getServer() == null ? null : getServer().getPlayerManager().getPlayer(known.owner());
    }

    /** {@code source}, asked as the owner when a builder gives the command; null when the owner is not in the game. */
    public static ServerCommandSource asOwner(ServerCommandSource source) {
        if (source == null || !(source.getPlayer() instanceof OwnedBuilder b)) return source;
        ServerPlayerEntity owner = KnownBuilders.known(b.known.id()) == null ? null : b.owner();
        return owner == null ? null : owner.getCommandSource();
    }

    /** Whether this builder may write at the block, land claims aside. */
    public boolean reaches(int x, int y, int z) {
        return switch (reach()) {
            case NOWHERE -> false;
            case EVERYWHERE -> true;
            case OWNERS_SELECTION -> inOwnersSelection(x, y, z);
        };
    }

    public KnownBuilders.Reach reach() {
        return KnownBuilders.reach(known.id());
    }

    private boolean inOwnersSelection(int x, int y, int z) {
        ServerPlayerEntity owner = owner();
        if (owner == null || owner.getServerWorld() != getServerWorld()) return false;
        var selection = BuildPaliCoreFabricMod.getPlayerSelection(known.owner().toString());
        return selection != null && selection.isComplete() && selection.containsPos(BlockPos3i.of(x, y, z));
    }

    /** What the game told the builder so far (there is no screen to show it on). */
    public List<String> told() {
        synchronized (told) {
            return new ArrayList<>(told);
        }
    }

    @Override
    public void sendMessage(Text message, boolean overlay) {
        synchronized (told) {
            if (told.size() < 200) told.add(message.getString());
        }
    }

    @Override
    protected int getPermissionLevel() {
        return ownerLevel;
    }
}
