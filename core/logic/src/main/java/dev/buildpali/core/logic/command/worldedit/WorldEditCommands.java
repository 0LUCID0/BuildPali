package dev.buildpali.core.logic.command.worldedit;

import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandContext;
import dev.buildpali.core.logic.command.worldedit.selection.SelectionCommandRegistry;
import dev.buildpali.core.logic.command.worldedit.shape.ShapeCommandContext;
import dev.buildpali.core.logic.command.worldedit.shape.ShapeCommandRegistry;

import dev.buildpali.api.command.syntax.QuotedLiteral;
import dev.buildpali.api.history.EditEvents;
import dev.buildpali.api.history.HistoryService;
import dev.buildpali.api.io.WorldAccess;
import dev.buildpali.api.world.Block;
import dev.buildpali.api.world.BlockPos3i;
import dev.buildpali.core.logic.edit.mask.Mask;
import dev.buildpali.core.logic.edit.mask.MaskBinding;
import dev.buildpali.core.logic.edit.mask.ReadDistance;
import dev.buildpali.core.logic.edit.operation.AsyncEditSession;
import dev.buildpali.core.logic.edit.operation.HeldWritesLimitException;
import dev.buildpali.core.logic.edit.operation.WholeAreaException;
import dev.buildpali.core.logic.edit.pattern.PositionRandom;
import dev.buildpali.core.logic.edit.pattern.SessionPatternContext;

import java.util.concurrent.CompletableFuture;
import java.util.regex.Matcher;
import java.util.function.Predicate;

/**
 * BuildPali command parser and executor.
 * Supports commands like: /bp sphere stone 10, /bp cylinder glass 5 20
 * Note: This is NOT WorldEdit - only /bp commands are supported.
 */
public class WorldEditCommands {

    private final AsyncEditSession session;
    private final BlockProvider blockProvider;
    private final WorldAccess worldAccess;
    private HistoryService historyService;
    private final String sourceId;
    private BlockPos3i currentPosition;
    private BlockPos3i selectionPos1;
    private BlockPos3i selectionPos2;
    private Predicate<BlockPos3i> selectionRegion;

    /** A {@code seed=<number>} word anywhere after the command name. */
    private static final java.util.regex.Pattern SEED_WORD =
        java.util.regex.Pattern.compile("\\s+seed=(\\S*)(?=\\s|$)", java.util.regex.Pattern.CASE_INSENSITIVE);

    /** The seed the last {@link #execute} ran with; a result or record keeps it so {@code seed=} can repeat it. */
    private PositionRandom.CommandSeed commandSeed;

    // Per-command mask state (set by platform layer before execute())
    private Mask activeMask = null;
    private Mask globalMask = null;

    // Command pattern: registries for shape and selection commands
    private final ShapeCommandRegistry shapeCommandRegistry;
    private final SelectionCommandRegistry selectionCommandRegistry;

    public WorldEditCommands(AsyncEditSession session, BlockProvider blockProvider, WorldAccess worldAccess) {
        this(session, blockProvider, worldAccess, null, null);
    }

    public WorldEditCommands(AsyncEditSession session, BlockProvider blockProvider, WorldAccess worldAccess, String sourceId, HistoryService historyService) {
        this.session = session;
        this.blockProvider = blockProvider;
        this.worldAccess = worldAccess;
        this.currentPosition = BlockPos3i.ZERO;
        this.selectionPos1 = null;
        this.selectionPos2 = null;
        this.sourceId = sourceId;
        this.historyService = historyService;

        // patterns applied through the session see the block they replace and the player
        if (session != null && worldAccess != null) {
            session.setPatternEnvironment(worldAccess::getBlock,
                SessionPatternContext.of(worldAccess, sourceId));
        }

        // Initialize command registries via initializer
        this.shapeCommandRegistry = WorldEditRegistryInitializer.initializeShapeCommandRegistry();
        this.selectionCommandRegistry = WorldEditRegistryInitializer.initializeSelectionCommandRegistry();
    }

    /**
     * The seed random patterns used in the last {@link #execute}: the command's {@code seed=}, or the one drawn
     * for it. Passing it back as {@code seed=} gives the same blocks for the same cells.
     */
    public long seed() {
        return commandSeed == null ? 0L : commandSeed.value();
    }

    /** The seed to show in a successful job's result when a random operation used an automatically assigned seed. */
    public Long generatedSeedUsed() {
        return commandSeed == null ? null : commandSeed.generatedAndUsed();
    }

    /** Set per-operation mask (applied after each setBlockIfWithin call). */
    public void setActiveMask(Mask mask) {
        this.activeMask = mask;
    }

    /** Set global mask (stacked on top of activeMask). */
    public void setGlobalMask(Mask mask) {
        this.globalMask = mask;
    }

    /**
     * Sets the current position (player position).
     */
    public void setPosition(BlockPos3i position) {
        this.currentPosition = position;
    }

    /**
     * Membership test for a non-cuboid selection (union/intersection/difference of boxes).
     */
    public void setSelectionRegion(Predicate<BlockPos3i> contains) {
        this.selectionRegion = contains;
    }

    public void setSelection(BlockPos3i pos1, BlockPos3i pos2) {
        this.selectionPos1 = pos1;
        this.selectionPos2 = pos2;
    }

    /**
     * Checks if a selection is available.
     */
    public boolean hasSelection() {
        return selectionPos1 != null && selectionPos2 != null;
    }

    /**
     * Executes a BuildPali command.
     *
     * This is the legacy method kept for backward compatibility.
     * New implementations should use the Command Pattern registries directly.
     *
     * @param command command string (e.g., "/bp sphere stone 10")
     * @return future that completes when command finishes
     * @deprecated This method delegates to Command Pattern registries and legacy commands.
     */
    @Deprecated
    public CompletableFuture<CommandResult> execute(String command) {
        String normalizedCmd = normalizeCommand(command);

        // seed= gives random patterns a seed (the same one repeats a result); without it each command draws its own.
        // A command whose own grammar takes seed= (noise, maze) keeps the word and uses the same number.
        Matcher seedWord = SEED_WORD.matcher(CommandWords.withoutLiterals(normalizedCmd));
        Long given = null;
        if (seedWord.find()) {
            try {
                given = Long.parseLong(seedWord.group(1));
            } catch (NumberFormatException e) {
                return CompletableFuture.completedFuture(
                    CommandResult.refused("msg.engine.bad_seed", "word", seedWord.group(1)));
            }
            if (!takesOwnSeed(normalizedCmd)) {
                normalizedCmd = (normalizedCmd.substring(0, seedWord.start()) + normalizedCmd.substring(seedWord.end())).trim();
            }
        }
        commandSeed = new PositionRandom.CommandSeed(given);
        EditEvents.seeded(sourceId, commandSeed.value());
        // masks and patterns read the world as it was before this edit, even past the session's hold limit
        WorldAccess reads = session != null && worldAccess != null ? session.preEditView(worldAccess) : worldAccess;
        if (session != null && worldAccess != null) {
            session.setPatternEnvironment(reads::getBlock, SessionPatternContext.of(reads, sourceId, commandSeed));
        }

        // Masks that read the world (#surface, >stone, $plains, #region...) see it through the binding
        BlockPos3i maskOrigin = selectionPos1 != null ? selectionPos1 : currentPosition;
        MaskBinding.bind(activeMask, reads, selectionPos1, selectionPos2, maskOrigin,
            session != null ? session.getSourceId() : null, commandSeed);
        MaskBinding.bind(globalMask, reads, selectionPos1, selectionPos2, maskOrigin,
            session != null ? session.getSourceId() : null, commandSeed);

        // a mask that reads neighbours must see the world as it was: the session then holds writes until commit
        if (session != null) {
            session.declareReads(ReadDistance.of(activeMask));
            session.declareReads(ReadDistance.of(globalMask));
        }
        try {
            return dispatch(normalizedCmd, reads);
        } catch (HeldWritesLimitException | WholeAreaException e) {
            return CompletableFuture.completedFuture(CommandResult.refused(e.getKey(), e.getArgs()));
        }
    }

    private CompletableFuture<CommandResult> dispatch(String normalizedCmd, WorldAccess reads) {
        // Try Command Pattern registries first (Shape + Selection commands)
        // dir= / scale= at the end of a shape line turn and stretch it; the shape's own pattern never sees them
        dev.buildpali.core.logic.shape.ShapeTransform.Split shapeSplit =
            dev.buildpali.core.logic.shape.ShapeTransform.split(normalizedCmd);
        ShapeCommandRegistry.CommandMatch shapeMatch = shapeCommandRegistry.findCommandWithMatcher(shapeSplit.line);
        if (shapeMatch != null) {
            if (shapeSplit.error != null) {
                return CompletableFuture.completedFuture(
                    CommandResult.refused("msg.engine.bad_shape_option", "word", shapeSplit.error));
            }
            ShapeCommandContext context = new ShapeCommandContext(
                shapeMatch.matcher, session, blockProvider, worldAccess, currentPosition, activeMask, globalMask
            );
            context.setTransform(shapeSplit.transform);
            return shapeMatch.command.execute(context);
        }

        SelectionCommandRegistry.CommandMatch selectionMatch = selectionCommandRegistry.findCommandWithMatcher(normalizedCmd);
        if (selectionMatch != null) {
            Predicate<BlockPos3i> filter = selectionRegion;
            if (activeMask != null || globalMask != null) {
                final Mask am = activeMask;
                final Mask gm = globalMask;
                final WorldAccess maskReads = reads != null ? reads : worldAccess;
                Predicate<BlockPos3i> inMask = pos -> {
                    Block cur = maskReads != null ? maskReads.getBlock(pos) : null;
                    String curId = cur != null ? cur.getId() : "minecraft:air";
                    return (am == null || am.test(pos, curId)) && (gm == null || gm.test(pos, curId));
                };
                filter = filter == null ? inMask : filter.and(inMask);
            }
            if (filter != null) {
                session.setWriteFilter(filter);
            }
            SelectionCommandContext context = new SelectionCommandContext(
                selectionMatch.matcher, session, blockProvider, worldAccess, selectionPos1, selectionPos2, activeMask, globalMask
            ).withPlacement(currentPosition).withRegion(selectionRegion);
            return selectionMatch.command.execute(context);
        }

        // Handle remaining legacy commands (undo, redo, clearhistory, mask, gmask)
        return executeLegacyCommands(normalizedCmd);
    }

    /**
     * Whether a shape or selection command's grammar takes {@code seed=} itself (noise, maze): its pattern names the
     * word. A catch-all argument that merely swallowed it (generate's expression, layers' bands) does not count, so
     * there the word is taken out and seeds the patterns instead.
     */
    private boolean takesOwnSeed(String cmd) {
        ShapeCommandRegistry.CommandMatch shape = shapeCommandRegistry.findCommandWithMatcher(
            dev.buildpali.core.logic.shape.ShapeTransform.split(cmd).line);
        if (shape != null) return namesSeed(shape.matcher);
        SelectionCommandRegistry.CommandMatch selection = selectionCommandRegistry.findCommandWithMatcher(cmd);
        return selection != null && namesSeed(selection.matcher);
    }

    private static boolean namesSeed(Matcher m) {
        return m.pattern().pattern().contains("seed");
    }

    /**
     * Execute legacy commands that haven't been migrated to Command Pattern yet.
     */
    public CompletableFuture<CommandResult> executeLegacyCommands(String cmd) {
        return WorldEditLegacyHandler.executeLegacyCommands(
            cmd, session, blockProvider, worldAccess, sourceId, currentPosition, historyService,
            this::setActiveMask, this::setGlobalMask
        );
    }

    /**
     * Normalize a command string by removing common prefixes.
     * Converts "/bp sphere stone 10" → "sphere stone 10"
     */
    private String normalizeCommand(String command) {
        String cmd = lowerOutsideLiterals(command.trim());

        if (cmd.startsWith("bp ")) {
            cmd = cmd.substring(3).trim();
        } else if (cmd.startsWith("/bp ")) {
            cmd = cmd.substring(4).trim();
        } else if (cmd.startsWith("/")) {
            cmd = cmd.substring(1).trim();
        }

        if (cmd.startsWith("shape ")) {
            cmd = cmd.substring(6).trim();
        }

        return cmd;
    }

    /**
     * Lower-cases the case-insensitive parts of a command (command words, block ids, keywords) and keeps block-entity
     * SNBT ({@code {...}}, nested, with the strings in it), double-quoted text and quoted literals ({@code sign(...,'Text')})
     * exactly as typed: NBT keys such as {@code Command} and the text in them are case-sensitive.
     * Spaces between brackets ({@code weight(3, stone)}) are dropped: they do not end a word.
     */
    static String lowerOutsideLiterals(String text) {
        StringBuilder out = new StringBuilder(text.length());
        int depth = 0;
        int round = 0;
        char quote = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quote != 0) {
                out.append(c);
                if (c == '\\' && i + 1 < text.length()) {
                    out.append(text.charAt(++i));
                } else if (c == quote) {
                    quote = 0;
                }
                continue;
            }
            int literalEnd = depth == 0 ? QuotedLiteral.end(text, i) : i;
            if (literalEnd > i) {
                out.append(text, i, literalEnd);
                i = literalEnd - 1;
            } else if (c == '"' || (c == '\'' && depth > 0)) {
                // a single quote is a string only inside SNBT; outside it may be an apostrophe
                quote = c;
                out.append(c);
            } else if (c == '{') {
                depth++;
                out.append(c);
            } else if (c == '}' && depth > 0) {
                depth--;
                out.append(c);
            } else if (depth > 0) {
                out.append(c);
            } else {
                if (c == '(' || c == '[') round++;
                else if ((c == ')' || c == ']') && round > 0) round--;
                if (round == 0 || !Character.isWhitespace(c)) out.append(Character.toLowerCase(c));
            }
        }
        return out.toString();
    }
}
