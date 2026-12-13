package dev.buildpali.core.platform.fabric.v1_21_1.util;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What a player's edits set off in the world: WorldEdit's {@code //perf} side effects, the five
 * WorldEdit supports on Fabric. Each maps onto vanilla's block write (see {@code FabricWorldAccess}):
 * <ul>
 *   <li>{@code lighting}: the light engine rechecks the block. {@code delayed} checks every block an
 *       edit wrote once the edit stops writing (see {@link DeferredLighting}).</li>
 *   <li>{@code neighbors}: nearby blocks are told of the change (a lamp next to a new redstone block lights).</li>
 *   <li>{@code update}: the changed block reacts itself: the ticks it schedules for its own cell
 *       (sand falls, water flows, scaffolding works out its distance).</li>
 *   <li>{@code validation}: nearby blocks refit their shape (a fence connects, stairs corner).</li>
 *   <li>{@code entity_ai}: mobs re-path around the change. Off, clients still get the block.</li>
 * </ul>
 *
 * <p>BuildPali's defaults differ from WorldEdit's the way Axiom does: neighbors, update and validation
 * start off, so every block keeps exactly the state it was placed with and an edit touches no cell it
 * didn't write, which is what keeps it undoable ({@code /bp system physics on} turns the three on at once).
 * Lighting and entity AI start on.</p>
 */
public final class SideEffects {

    public enum State {
        ON, OFF, DELAYED;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static State parse(String s) {
            if (s == null) return null;
            for (State st : values()) if (st.id().equalsIgnoreCase(s.trim())) return st;
            return null;
        }
    }

    public enum Effect {
        LIGHTING(State.ON, true),
        NEIGHBORS(State.OFF, false),
        UPDATE(State.OFF, false),
        VALIDATION(State.OFF, false),
        ENTITY_AI(State.ON, false);

        final State defaultState;
        /** Only lighting has a delayed form: the others react to the block as it is placed. */
        public final boolean canDelay;

        Effect(State defaultState, boolean canDelay) {
            this.defaultState = defaultState;
            this.canDelay = canDelay;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Effect parse(String s) {
            if (s == null) return null;
            String k = s.trim().toLowerCase(Locale.ROOT).replace('-', '_');
            if (k.equals("neighbours")) k = "neighbors";
            if (k.equals("entityai") || k.equals("ai")) k = "entity_ai";
            for (Effect e : values()) if (e.id().equals(k)) return e;
            return null;
        }
    }

    /** One immutable set of states: what a write session was made with. */
    public static final class Settings {
        private final State[] states;

        private Settings(State[] states) {
            this.states = states;
        }

        public State get(Effect e) {
            return states[e.ordinal()];
        }

        public boolean on(Effect e) {
            return states[e.ordinal()] == State.ON;
        }

        public Settings with(Effect e, State s) {
            State[] next = Arrays.copyOf(states, states.length);
            next[e.ordinal()] = s;
            return new Settings(next);
        }

        /** Neighbors, update and validation all on: WorldEdit-style placement ({@code /bp system physics}). */
        public boolean physics() {
            return on(Effect.NEIGHBORS) && on(Effect.UPDATE) && on(Effect.VALIDATION);
        }

        /** "lighting=on neighbors=off ...", for reports. */
        public String describe() {
            StringBuilder b = new StringBuilder();
            for (Effect e : Effect.values()) {
                if (b.length() > 0) b.append(' ');
                b.append(e.id()).append('=').append(get(e).id());
            }
            return b.toString();
        }
    }

    /** BuildPali's defaults: see the class comment. */
    public static final Settings DEFAULTS;
    /** Everything on: writers with no player to ask (the legacy server queue, physics-on readers). */
    public static final Settings ALL_ON;

    static {
        State[] d = new State[Effect.values().length];
        for (Effect e : Effect.values()) d[e.ordinal()] = e.defaultState;
        DEFAULTS = new Settings(d);
        State[] on = new State[Effect.values().length];
        Arrays.fill(on, State.ON);
        ALL_ON = new Settings(on);
    }

    private static final Map<String, Settings> BY_PLAYER = new ConcurrentHashMap<>();

    private SideEffects() {}

    public static Settings of(String playerId) {
        return playerId == null ? DEFAULTS : BY_PLAYER.getOrDefault(playerId, DEFAULTS);
    }

    public static void set(String playerId, Effect e, State s) {
        if (playerId == null || e == null || s == null) return;
        BY_PLAYER.compute(playerId, (k, v) -> (v == null ? DEFAULTS : v).with(e, s));
    }

    /** Every effect to {@code s}; delayed only reaches the effects that have it, the rest go on. */
    public static void setAll(String playerId, State s) {
        if (playerId == null || s == null) return;
        BY_PLAYER.compute(playerId, (k, v) -> {
            Settings next = v == null ? DEFAULTS : v;
            for (Effect e : Effect.values()) {
                next = next.with(e, s == State.DELAYED && !e.canDelay ? State.ON : s);
            }
            return next;
        });
    }

    /** {@code /bp system physics on|off}: neighbors, update and validation together. */
    public static void setPhysics(String playerId, boolean on) {
        if (playerId == null) return;
        State s = on ? State.ON : State.OFF;
        BY_PLAYER.compute(playerId, (k, v) -> (v == null ? DEFAULTS : v)
            .with(Effect.NEIGHBORS, s).with(Effect.UPDATE, s).with(Effect.VALIDATION, s));
    }
}
