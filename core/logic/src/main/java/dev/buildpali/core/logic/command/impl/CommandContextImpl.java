package dev.buildpali.core.logic.command.impl;

import dev.buildpali.api.command.model.CommandContext;
import dev.buildpali.api.command.model.CommandSpec;
import dev.buildpali.api.concurrency.Scheduler;
import dev.buildpali.api.identity.Player;
import dev.buildpali.api.world.WorldView;
import java.util.List;
import java.util.Objects;

/**
 * Basic immutable CommandContext implementation.
 */
public class CommandContextImpl implements CommandContext {

    private final CommandSpec spec;
    private final String commandName;
    private final List<String> rawArgs;
    private final java.util.Map<String, Object> arguments;
    private final Player sender;
    private final WorldView world;
    private final Scheduler scheduler;

    public CommandContextImpl(CommandSpec spec,
                              List<String> rawArgs,
                              Player sender,
                              WorldView world,
                              Scheduler scheduler) {
        this(spec, rawArgs, sender, world, scheduler, null);
    }

    public CommandContextImpl(CommandSpec spec,
                              List<String> rawArgs,
                              Player sender,
                              WorldView world,
                              Scheduler scheduler,
                              java.util.Map<String, Object> arguments) {
        this.spec = Objects.requireNonNull(spec, "spec");
        this.commandName = spec.getMeta().getName();
        this.rawArgs = java.util.Collections.unmodifiableList(
            new java.util.ArrayList<>(Objects.requireNonNull(rawArgs, "rawArgs"))
        );
        if (arguments == null) {
            this.arguments = new java.util.HashMap<>();
        } else {
            this.arguments = new java.util.HashMap<>(arguments);
        }
        this.sender = Objects.requireNonNull(sender, "sender");
        this.world = Objects.requireNonNull(world, "world");
        this.scheduler = Objects.requireNonNull(scheduler, "scheduler");
    }

    @Override
    public Player getPlayer() {
        return sender;
    }

    @Override
    public <T> T getArgument(String name, Class<T> type) {
        Object value = arguments.get(name);
        if (value == null) {
            return null;
        }
        return type.cast(value);
    }

    @Override
    public java.util.Map<String, Object> getArguments() {
        return java.util.Collections.unmodifiableMap(arguments);
    }

    @Override
    public String getRawCommand() {
        return commandName + " " + String.join(" ", rawArgs);
    }

    @Override
    public CommandSpec getCommandSpec() {
        return spec;
    }

    // Helper methods for backward compatibility
    public String getCommandName() {
        return commandName;
    }

    public String getRawArg(int index) {
        return rawArgs.get(index);
    }

    public int getInt(int index) {
        return Integer.parseInt(getRawArg(index));
    }

    public double getDouble(int index) {
        return Double.parseDouble(getRawArg(index));
    }

    public boolean getBoolean(int index) {
        return dev.buildpali.core.logic.command.parser.CommandArgumentParsers.parseBoolean(getRawArg(index));
    }

    public int getArgCount() {
        return rawArgs.size();
    }

    public Player getSender() {
        return sender;
    }

    public WorldView getWorld() {
        return world;
    }

    public Scheduler getScheduler() {
        return scheduler;
    }
}
