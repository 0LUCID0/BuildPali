package dev.buildpali.ai.logic.synthesis;

import dev.buildpali.ai.logic.synthesis.schema.LogicSchema;
import dev.buildpali.ai.logic.synthesis.schema.SpatialSchema;
import java.util.ArrayList;
import java.util.List;

/** Turns a state-machine schema into /bp logic commands, binding each trigger to an absolute position from the spatial anchor. */
public final class LogicLayer {

    public List<String> generateLogicCommands(LogicSchema logicSchema, SpatialSchema spatialSchema) {
        List<String> commands = new ArrayList<String>();
        if (logicSchema == null) return commands;

        // 1. Register states
        for (String state : logicSchema.getStates()) {
            commands.add("/bp logic state register " + state);
        }

        // 2. Set initial state
        if (logicSchema.getInitialState() != null && !logicSchema.getInitialState().isEmpty()) {
            commands.add("/bp logic state set_initial " + logicSchema.getInitialState());
        }

        // 3. Register transitions
        for (LogicSchema.Transition transition : logicSchema.getTransitions()) {
            commands.add(String.format("/bp logic transition register %s %s %s %s",
                    transition.getFromState(), transition.getToState(),
                    transition.getEvent(), transition.getCondition()));
        }

        // 4. Register triggers and bind to absolute coordinates (Reference Integrity)
        int ax = spatialSchema != null ? spatialSchema.getAnchorX() : 0;
        int ay = spatialSchema != null ? spatialSchema.getAnchorY() : 0;
        int az = spatialSchema != null ? spatialSchema.getAnchorZ() : 0;

        for (LogicSchema.Trigger trigger : logicSchema.getTriggers()) {
            int absX = ax + trigger.getRelX();
            int absY = ay + trigger.getRelY();
            int absZ = az + trigger.getRelZ();
            commands.add(String.format("/bp logic trigger register %s %s @%d,%d,%d %s",
                    trigger.getName(), trigger.getTriggerType(),
                    absX, absY, absZ, trigger.getTargetStateEvent()));
        }

        return commands;
    }
}
