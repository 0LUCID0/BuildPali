package dev.buildpali.gui.platform.fabric.v1_21_1.client.state;

import dev.buildpali.core.logic.edit.operation.EditTickBudget;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Checks that the editor's settings show and restore the same edit tick budget default the server starts from.
 */
class EditorSettingsTickBudgetTest {

    @Test
    void startsAndResetsToTheSingleDefault() {
        EditorSettingsState st = new EditorSettingsState();
        assertEquals(EditTickBudget.DEFAULT_MS, st.tickTimeBudgetMs);
        st.tickTimeBudgetMs = EditTickBudget.MIN_MS;
        st.resetDefaults();
        assertEquals(EditTickBudget.DEFAULT_MS, st.tickTimeBudgetMs);
    }
}
