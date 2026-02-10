package dev.buildpali.core.logic.command;

import dev.buildpali.api.command.spi.CommandHandler;
import dev.buildpali.api.command.model.CommandContext;

/**
 * Lightweight stub for terrain generate tree command to satisfy platform modules during build.
 * Real implementation may live elsewhere; this stub simply throws UnsupportedOperationException
 * if executed at runtime.
 */
public final class GenerateTreeCommand implements CommandHandler {

    @Override
    public int execute(CommandContext context) throws Exception {
        throw new UnsupportedOperationException("GenerateTreeCommand is a build-time stub. Provide runtime implementation in core or platform module.");
    }
}
