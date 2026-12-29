package dev.buildpali.core.platform.fabric.v1_21_1.service.macro;

import dev.buildpali.core.logic.command.macro.MacroStep;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentSkipListMap;

/**
 * Every macro there is: each player's own, saved with every change, those the enabled preset packs share, and the
 * recordings going on. Commands and the editor both change them here.
 */
public final class MacroService {

    /** The steps a macro can have, and the macros a player can have. */
    public static final int MAX_STEPS = 256;
    public static final int MAX_MACROS = 256;
    /** The letters of all its steps together: a macro goes to the editor in one packet. */
    private static final int MAX_LETTERS = 200_000;

    private static final MacroService INSTANCE = new MacroService();

    /** A recording going on: what it will be called and what it holds so far. */
    public record Recording(String name, List<MacroStep> steps) {}

    private final Map<String, SortedMap<String, List<MacroStep>>> own = new ConcurrentHashMap<>();
    private final Map<String, Recording> recordings = new ConcurrentHashMap<>();
    private volatile SortedMap<String, List<MacroStep>> shared = new TreeMap<>();
    private Path file;

    MacroService() {}

    public static MacroService getInstance() {
        return INSTANCE;
    }

    /** The macros saved in {@code from}, which every change goes to from now on. */
    public void initStorage(Path from) {
        file = from;
        own.clear();
        MacroStorage.load(from).forEach((player, macros) -> macros.forEach((name, steps) -> ownOf(player).put(name, MacroStep.all(steps))));
    }

    private void save() {
        if (file == null) return;
        Map<String, Map<String, List<String>>> all = new TreeMap<>();
        own.keySet().forEach(player -> all.put(player, writtenOf(player)));
        MacroStorage.save(file, all);
    }

    void setShared(Map<String, List<String>> macros) {
        SortedMap<String, List<MacroStep>> now = new TreeMap<>();
        macros.forEach((name, steps) -> now.put(name, MacroStep.all(steps)));
        shared = now;
    }

    private SortedMap<String, List<MacroStep>> ownOf(String player) {
        return own.computeIfAbsent(player, id -> new ConcurrentSkipListMap<>());
    }

    /** The player's own macros by name. */
    public SortedMap<String, List<MacroStep>> own(String player) {
        return new TreeMap<>(ownOf(player));
    }

    /** The macros of the enabled preset packs that the player has none of the same name of. */
    public SortedMap<String, List<MacroStep>> shared(String player) {
        SortedMap<String, List<MacroStep>> out = new TreeMap<>(shared);
        out.keySet().removeAll(ownOf(player).keySet());
        return out;
    }

    /** The player's own macros as a file writes them. */
    Map<String, List<String>> writtenOf(String player) {
        Map<String, List<String>> out = new TreeMap<>();
        ownOf(player).forEach((name, steps) -> out.put(name, MacroStep.written(steps)));
        return out;
    }

    /** The steps of the player's macro of that name, or of a shared one; null without either. */
    public List<MacroStep> steps(String player, String name) {
        List<MacroStep> steps = ownOf(player).get(name);
        return steps != null ? steps : shared.get(name);
    }

    public boolean isOwn(String player, String name) {
        return ownOf(player).containsKey(name);
    }

    /** Gives the player's macro {@code name} these steps, new or not; false when there is no room. */
    public boolean set(String player, String name, List<MacroStep> steps) {
        SortedMap<String, List<MacroStep>> macros = ownOf(player);
        if (steps.size() > MAX_STEPS || letters(steps) > MAX_LETTERS || !macros.containsKey(name) && macros.size() >= MAX_MACROS) return false;
        macros.put(name, List.copyOf(steps));
        save();
        return true;
    }

    private static int letters(List<MacroStep> steps) {
        return steps.stream().mapToInt(s -> s.command().length()).sum();
    }

    public boolean delete(String player, String name) {
        if (ownOf(player).remove(name) == null) return false;
        save();
        return true;
    }

    /** False when {@code from} is not the player's or {@code to} is taken. */
    public boolean rename(String player, String from, String to) {
        SortedMap<String, List<MacroStep>> macros = ownOf(player);
        if (!macros.containsKey(from) || macros.containsKey(to)) return false;
        macros.put(to, macros.remove(from));
        save();
        return true;
    }

    // ---- recording ----

    /** The recording the player has going on; null without one. */
    public Recording recording(String player) {
        return recordings.get(player);
    }

    public void startRecording(String player, String name) {
        recordings.put(player, new Recording(name, new ArrayList<>()));
    }

    /** Puts {@code step} behind the recording going on; false without one or when it is full. */
    public boolean record(String player, MacroStep step) {
        Recording now = recordings.get(player);
        if (now == null || now.steps().size() >= MAX_STEPS || letters(now.steps()) + step.command().length() > MAX_LETTERS) return false;
        now.steps().add(step);
        return true;
    }

    /** Ends the recording and returns it, not saved yet; null without one. */
    public Recording endRecording(String player) {
        return recordings.remove(player);
    }
}
