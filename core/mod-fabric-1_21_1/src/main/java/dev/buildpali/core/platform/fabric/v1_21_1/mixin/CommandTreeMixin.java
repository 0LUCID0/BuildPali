package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.tree.CommandNode;
import dev.buildpali.core.platform.fabric.v1_21_1.command.argument.ArgumentTypeRegistration;
import java.util.Map;
import net.minecraft.command.CommandSource;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The command list a player is sent names only argument types their client knows: one without the mod was disconnected by it. */
@Mixin(CommandManager.class)
public abstract class CommandTreeMixin {

    @ModifyVariable(method = "makeTreeForSource", at = @At("STORE"), ordinal = 0, require = 1)
    private ArgumentBuilder<ServerCommandSource, ?> buildpali$readable(ArgumentBuilder<ServerCommandSource, ?> argument,
                                                                       CommandNode<ServerCommandSource> tree, CommandNode<CommandSource> result,
                                                                       ServerCommandSource source, Map<?, ?> made) {
        return ArgumentTypeRegistration.readable(argument, source);
    }
}
