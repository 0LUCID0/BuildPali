package dev.buildpali.ai.logic.synthesis.schema;

import java.util.ArrayList;
import java.util.List;

/** State-machine part of a synthesized system: states, initial state, transitions, and position-bound triggers. */
public final class LogicSchema {
    private final String initialState;
    private final List<String> states;
    private final List<Transition> transitions;
    private final List<Trigger> triggers;

    public LogicSchema(String initialState, List<String> states, List<Transition> transitions, List<Trigger> triggers) {
        this.initialState = initialState != null ? initialState : "IDLE";
        this.states = states != null ? states : new ArrayList<String>();
        this.transitions = transitions != null ? transitions : new ArrayList<Transition>();
        this.triggers = triggers != null ? triggers : new ArrayList<Trigger>();
    }

    public String getInitialState() { return initialState; }
    public List<String> getStates() { return states; }
    public List<Transition> getTransitions() { return transitions; }
    public List<Trigger> getTriggers() { return triggers; }

    public static final class Transition {
        private final String fromState;
        private final String toState;
        private final String event;
        private final String condition;

        public Transition(String fromState, String toState, String event, String condition) {
            this.fromState = fromState;
            this.toState = toState;
            this.event = event;
            this.condition = condition != null ? condition : "";
        }

        public String getFromState() { return fromState; }
        public String getToState() { return toState; }
        public String getEvent() { return event; }
        public String getCondition() { return condition; }
    }

    public static final class Trigger {
        private final String name;
        private final String triggerType; // e.g. "INTERACTION", "PROXIMITY"
        private final int relX;
        private final int relY;
        private final int relZ;
        private final String targetStateEvent;

        public Trigger(String name, String triggerType, int relX, int relY, int relZ, String targetStateEvent) {
            this.name = name;
            this.triggerType = triggerType;
            this.relX = relX;
            this.relY = relY;
            this.relZ = relZ;
            this.targetStateEvent = targetStateEvent;
        }

        public String getName() { return name; }
        public String getTriggerType() { return triggerType; }
        public int getRelX() { return relX; }
        public int getRelY() { return relY; }
        public int getRelZ() { return relZ; }
        public String getTargetStateEvent() { return targetStateEvent; }
    }
}
