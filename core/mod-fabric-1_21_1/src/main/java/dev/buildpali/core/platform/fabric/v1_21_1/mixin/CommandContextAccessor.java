package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import net.minecraft.command.CommandExecutionContext;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The command run in progress: a command issued inside another one only runs after it, unless this is set aside. */
@Mixin(CommandManager.class)
public interface CommandContextAccessor {

    @Accessor("CURRENT_CONTEXT")
    static ThreadLocal<CommandExecutionContext<ServerCommandSource>> buildpali$current() {
        throw new AssertionError("mixin accessor");
    }
}
