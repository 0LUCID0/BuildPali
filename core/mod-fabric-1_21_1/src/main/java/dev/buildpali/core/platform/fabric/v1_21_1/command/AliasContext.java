package dev.buildpali.core.platform.fabric.v1_21_1.command;

import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.command.alias.AliasArgs;
import dev.buildpali.core.logic.command.alias.AliasTemplate;
import dev.buildpali.core.logic.type.BuiltinTypes;
import dev.buildpali.core.logic.type.Direction;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.DirectionArgumentType;
import dev.buildpali.core.logic.edit.pattern.PatternParser;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.executor.ShapeBlockResolver;
import net.minecraft.item.BlockItem;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Locale;

/**
 * What an alias takes from the game: the {@code $name} situation values of the player running it, and the type checks only the
 * game can make (a pattern's blocks, an online player).
 *
 * <ul>
 *   <li>{@code $pos} the player's block position, {@code $pos1}/{@code $pos2} the selection's corners ("x y z", as
 *       /bp selection pos1 takes them)</li>
 *   <li>{@code $facing} north/south/east/west/up/down, {@code $hand} the block in the main hand, {@code $player} the
 *       player's name</li>
 * </ul>
 */
public final class AliasContext implements AliasArgs.Context {

    private final ServerCommandSource source;

    public AliasContext(ServerCommandSource source) {
        this.source = source;
    }

    @Override
    public String value(String name) {
        ServerPlayerEntity p = source.getPlayer();
        switch (name) {
            case "pos": {
                if (p == null) return null;
                var b = p.getBlockPos();
                return b.getX() + " " + b.getY() + " " + b.getZ();
            }
            case "pos1":
            case "pos2": {
                if (p == null) return null;
                var sel = BuildPaliCoreFabricMod.getPlayerSelection(p.getUuidAsString());
                BlockPos3i c = sel == null ? null : name.equals("pos1") ? sel.getPos1() : sel.getPos2();
                return c == null ? null : c.getX() + " " + c.getY() + " " + c.getZ();
            }
            case "facing":
                return p == null ? null : p.getHorizontalFacing().asString();
            case "hand": {
                if (p == null) return null;
                var stack = p.getMainHandStack();
                if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem bi)) return null;
                return Registries.BLOCK.getId(bi.getBlock()).toString();
            }
            case "player":
                return p == null ? null : p.getName().getString();
            default:
                return null;
        }
    }

    @Override
    public String check(AliasTemplate.Param param, String value) {
        String basic = AliasArgs.basicCheck(param, value);
        if (basic != null || value.indexOf('$') >= 0) return basic;
        if (param.type.isA(BuiltinTypes.PATTERN)) {
            try {
                PatternParser.parse(value, ShapeBlockResolver::resolveBlock);
                return null;
            } catch (Exception e) {
                return "not a block pattern";
            }
        }
        if (param.type.isA(BuiltinTypes.PLAYER)) {
            var server = source.getServer();
            if (server == null || value.startsWith("@")) return null;
            for (var pl : server.getPlayerManager().getPlayerList()) {
                if (pl.getName().getString().equalsIgnoreCase(value)) return null;
            }
            return "no player online by that name";
        }
        return null;
    }

    @Override
    public Direction resolve(Direction relative) {
        return source.getEntity() == null ? null : DirectionArgumentType.resolve(source, relative);
    }

    static String lower(String s) {
        return s.toLowerCase(Locale.ROOT);
    }
}
