package dev.buildpali.core.platform.fabric.v1_21_1.mixin;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.ParseResults;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.buildpali.api.msg.InputException;
import dev.buildpali.core.platform.fabric.v1_21_1.BuildPaliCoreFabricMod;
import dev.buildpali.core.platform.fabric.v1_21_1.command.LineRuns;
import dev.buildpali.core.platform.fabric.v1_21_1.command.LineVariables;
import dev.buildpali.core.platform.fabric.v1_21_1.command.MacroRecorder;
import dev.buildpali.core.platform.fabric.v1_21_1.command.ModeRefusal;
import dev.buildpali.core.platform.fabric.v1_21_1.command.NestedCommands;
import dev.buildpali.core.platform.fabric.v1_21_1.service.brush.BrushRecipes;
import java.util.List;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Every command (chat, the GUI's command packet, tool and macro commands) passes here: a {@code /bp} line with
 * {@code $name}s is filled and run in its place (with {@code for=(...)} once per number), and a {@code /bp tool brush} line that binds a brush is remembered for
 * saved brushes; a macro being recorded gets it as written. One mixin, because the brush line has to be the filled one.
 */
@Mixin(CommandManager.class)
public abstract class CommandLineMixin {

    @Shadow
    public abstract CommandDispatcher<ServerCommandSource> getDispatcher();

    @Shadow
    public abstract void execute(ParseResults<ServerCommandSource> parse, String command);

    @Inject(method = "execute", at = @At("HEAD"), cancellable = true, require = 1)
    private void buildpali$beforeCommand(ParseResults<ServerCommandSource> parse, String command, CallbackInfo ci) {
        ServerCommandSource source = parse.getContext().getSource();
        if (ModeRefusal.refused(source, command)) {
            ci.cancel();
            return;
        }
        if (!LineVariables.takeFilled(command)) {
            List<String> lines;
            try {
                lines = LineVariables.lines(source, command);
            } catch (InputException refused) {
                source.sendError(BuildPaliCoreFabricMod.msg("msg.error", "message", refused));
                ci.cancel();
                return;
            }
            boolean filled = !lines.equals(List.of(command));
            // one a player gave, not one that another command runs, and no line the game cannot read
            if (!NestedCommands.inside() && (filled || parse.getExceptions().isEmpty() && !parse.getReader().canRead())) {
                MacroRecorder.given(source, command);
            }
            if (filled) {
                try {
                    LineRuns.run(source, command, lines, line -> {
                        LineVariables.passFilled(line);
                        this.execute(this.getDispatcher().parse(line, source), line);
                        return 1;
                    });
                } catch (CommandSyntaxException impossible) {   // execute() reports what a line throws itself
                    throw new IllegalStateException(impossible);
                }
                ci.cancel();
                return;
            }
        }
        BrushRecipes.before(source, command);
    }

    @Inject(method = "execute", at = @At("RETURN"), require = 1)
    private void buildpali$afterCommand(ParseResults<ServerCommandSource> parse, String command, CallbackInfo ci) {
        BrushRecipes.after();
    }
}
