package dev.buildpali.ai.platform.fabric.v1_21_1.ai;
import dev.buildpali.ai.logic.pipeline.ModuleInvocation;
import net.minecraft.registry.RegistryWrapper.WrapperLookup;


import net.minecraft.datafixer.DataFixTypes;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtList;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.world.PersistentState;

import java.util.ArrayList;
import java.util.List;

/**
 * Per-world saved AI build plan (goal, text, status, revisions, edit log) so plans survive restarts and can run in steps.
 *
 * <p>Also keeps multi-step progress, mid-run user feedback, and module invocations alongside the older step list.
 */
public final class PlanState extends PersistentState {
    public static final String STATE_ID = "buildpali_ai_plan";
    public static final Type<PlanState> TYPE = new Type<>(PlanState::new, PlanState::fromNbt, DataFixTypes.LEVEL);
    private static final int MAX_EDIT_LOG = 50;

    private String goal = "";
    private String planText = "";
    private String status = "empty";
    private long createdAt = 0L;
    private long updatedAt = 0L;
    private String createdByName = "";
    private String createdByUuid = "";
    private String lastEditedByName = "";
    private String lastEditedByUuid = "";
    private int revision = 0;
    private final List<EditEntry> editLog = new ArrayList<>();

    // Multi-step execution for large structures
    private final List<String> steps = new ArrayList<>();
    private int currentStep = 0;
    private boolean isMultiStep = false;
    private String stepContext = "";
    private String userFeedback = "";  // 사용자의 중간 훈수
    private boolean stepAutoExecute = false;  // 단계별 자동 실행 여부

    // 신규: 모듈 기반 계획. 기존 steps와 병행 저장(dual-read/write).
    private final List<ModuleInvocation> invocations = new ArrayList<>();

    public static PlanState get(ServerWorld world) {
        return world.getPersistentStateManager().getOrCreate(TYPE, STATE_ID);
    }

    public static PlanState fromNbt(NbtCompound nbt, WrapperLookup registryLookup) {
        PlanState state = new PlanState();
        state.readNbt(nbt);
        return state;
    }

    @Override
    public NbtCompound writeNbt(NbtCompound nbt, WrapperLookup registryLookup) {
        nbt.putString("goal", goal);
        nbt.putString("planText", planText);
        nbt.putString("status", status);
        nbt.putLong("createdAt", createdAt);
        nbt.putLong("updatedAt", updatedAt);
        nbt.putString("createdByName", createdByName);
        nbt.putString("createdByUuid", createdByUuid);
        nbt.putString("lastEditedByName", lastEditedByName);
        nbt.putString("lastEditedByUuid", lastEditedByUuid);
        nbt.putInt("revision", revision);
        nbt.put("editLog", writeEditLog());

        // Multi-step execution
        nbt.putBoolean("isMultiStep", isMultiStep);
        nbt.putInt("currentStep", currentStep);
        nbt.putString("stepContext", stepContext);
        nbt.putString("userFeedback", userFeedback);
        nbt.putBoolean("stepAutoExecute", stepAutoExecute);
        NbtList stepsList = new NbtList();
        for (String step : steps) {
            NbtCompound stepTag = new NbtCompound();
            stepTag.putString("step", step);
            stepsList.add(stepTag);
        }
        nbt.put("steps", stepsList);

        return nbt;
    }

    public boolean hasPlan() {
        return !goal.isBlank() || !planText.isBlank();
    }

    public boolean isFinal() {
        return "final".equalsIgnoreCase(status);
    }

    public String getGoal() {
        return goal;
    }

    public String getPlanText() {
        return planText;
    }

    public String getStatus() {
        return status;
    }

    public String getLastEditedByName() {
        return lastEditedByName;
    }

    public int getRevision() {
        return revision;
    }

    public void startPlan(String newGoal, String newPlanText, ServerPlayerEntity player) {
        long now = System.currentTimeMillis();
        goal = newGoal == null ? "" : newGoal.trim();
        planText = newPlanText == null ? "" : newPlanText.trim();
        status = "draft";
        createdAt = now;
        updatedAt = now;
        createdByName = player.getName().getString();
        createdByUuid = player.getUuidAsString();
        lastEditedByName = createdByName;
        lastEditedByUuid = createdByUuid;
        revision = 1;
        editLog.clear();
        addEdit("start", goal, player, now);
        markDirty();
    }

    public void refinePlan(String newPlanText, String note, ServerPlayerEntity player) {
        long now = System.currentTimeMillis();
        planText = newPlanText == null ? "" : newPlanText.trim();
        status = "draft";
        updatedAt = now;
        lastEditedByName = player.getName().getString();
        lastEditedByUuid = player.getUuidAsString();
        revision = Math.max(1, revision + 1);
        addEdit("refine", note, player, now);
        markDirty();
    }

    public void finalizePlan(ServerPlayerEntity player) {
        long now = System.currentTimeMillis();
        status = "final";
        updatedAt = now;
        lastEditedByName = player.getName().getString();
        lastEditedByUuid = player.getUuidAsString();
        revision = Math.max(1, revision + 1);
        addEdit("finalize", "", player, now);
        markDirty();
    }

    // Multi-step execution methods
    public void initializeMultiStep(List<String> stepList, ServerPlayerEntity player) {
        steps.clear();
        steps.addAll(stepList);
        currentStep = 0;
        isMultiStep = true;
        stepContext = "";
        lastEditedByName = player.getName().getString();
        lastEditedByUuid = player.getUuidAsString();
        updatedAt = System.currentTimeMillis();
        addEdit("multi-step-init", "Initialized " + steps.size() + " steps", player, updatedAt);
        markDirty();
    }

    public boolean hasNextStep() {
        return isMultiStep && currentStep < steps.size();
    }

    public String getCurrentStepDescription() {
        if (!isMultiStep || currentStep >= steps.size()) {
            return "";
        }
        return steps.get(currentStep);
    }

    public int getCurrentStepNumber() {
        return currentStep + 1;
    }

    public int getTotalSteps() {
        return steps.size();
    }

    public void advanceStep(ServerPlayerEntity player) {
        if (!isMultiStep) return;
        currentStep++;
        updatedAt = System.currentTimeMillis();
        lastEditedByName = player.getName().getString();
        lastEditedByUuid = player.getUuidAsString();
        addEdit("step-advance", "Step " + currentStep + "/" + steps.size(), player, updatedAt);
        markDirty();
    }

    public void setStepContext(String context) {
        this.stepContext = context;
        markDirty();
    }

    public String getStepContext() {
        return stepContext;
    }

    public boolean isMultiStepMode() {
        return isMultiStep;
    }

    public void resetMultiStep() {
        isMultiStep = false;
        currentStep = 0;
        steps.clear();
        stepContext = "";
        markDirty();
    }

    public List<String> getAllSteps() {
        return new ArrayList<>(steps);
    }

    /** 신규: 모듈 기반 호출 시퀀스. */
    public List<ModuleInvocation> getInvocations() {
        return new ArrayList<>(invocations);
    }

    /** 신규: 모듈 기반 멀티스텝 초기화. legacy steps도 동시에 채워 dual-write 한다. */
    public void initializeModuleInvocations(List<ModuleInvocation> invs,
                                            ServerPlayerEntity player) {
        invocations.clear();
        steps.clear();
        if (invs != null) {
            for (ModuleInvocation inv : invs) {
                if (inv == null) continue;
                invocations.add(inv);
                steps.add(inv.toString());
            }
        }
        currentStep = 0;
        isMultiStep = !invocations.isEmpty();
        stepContext = "";
        lastEditedByName = player.getName().getString();
        lastEditedByUuid = player.getUuidAsString();
        updatedAt = System.currentTimeMillis();
        addEdit("module-invocations-init", "Initialized " + invocations.size() + " modules", player, updatedAt);
        markDirty();
    }

    public void setUserFeedback(String feedback) {
        this.userFeedback = feedback;
        markDirty();
    }

    public String getUserFeedback() {
        return userFeedback;
    }

    public void clearUserFeedback() {
        this.userFeedback = "";
        markDirty();
    }

    public void setStepAutoExecute(boolean auto) {
        this.stepAutoExecute = auto;
        markDirty();
    }

    public boolean isStepAutoExecute() {
        return stepAutoExecute;
    }


    private void readNbt(NbtCompound nbt) {
        goal = nbt.getString("goal");
        planText = nbt.getString("planText");
        status = nbt.getString("status");
        createdAt = nbt.getLong("createdAt");
        updatedAt = nbt.getLong("updatedAt");
        createdByName = nbt.getString("createdByName");
        createdByUuid = nbt.getString("createdByUuid");
        lastEditedByName = nbt.getString("lastEditedByName");
        lastEditedByUuid = nbt.getString("lastEditedByUuid");
        revision = nbt.getInt("revision");
        readEditLog(nbt.getList("editLog", 10));

        // Multi-step execution
        isMultiStep = nbt.getBoolean("isMultiStep");
        currentStep = nbt.getInt("currentStep");
        stepContext = nbt.getString("stepContext");
        userFeedback = nbt.getString("userFeedback");
        stepAutoExecute = nbt.getBoolean("stepAutoExecute");
        steps.clear();
        NbtList stepsList = nbt.getList("steps", 10);
        for (int i = 0; i < stepsList.size(); i++) {
            NbtCompound stepTag = stepsList.getCompound(i);
            steps.add(stepTag.getString("step"));
        }

        // 신규(dual-read): 모듈 기반 invocations. 없으면 steps에서 추론.
        invocations.clear();
        NbtList invList = nbt.getList("invocations", 10);
        if (invList != null && !invList.isEmpty()) {
            for (int i = 0; i < invList.size(); i++) {
                NbtCompound t = invList.getCompound(i);
                invocations.add(new ModuleInvocation(
                        t.getString("moduleId"),
                        t.getString("subGoal")));
            }
        } else {
            // 구버전 호환: 기존 steps 텍스트를 building 모듈 호출로 변환
            for (String s : steps) {
                if (s != null && !s.isEmpty()) {
                    invocations.add(new ModuleInvocation("building", s));
                }
            }
        }
    }

    private void addEdit(String action, String note, ServerPlayerEntity player, long at) {
        if (editLog.size() >= MAX_EDIT_LOG) {
            editLog.remove(0);
        }
        editLog.add(new EditEntry(player.getName().getString(), player.getUuidAsString(), at, action, note));
    }

    private NbtList writeEditLog() {
        NbtList list = new NbtList();
        for (EditEntry entry : editLog) {
            NbtCompound tag = new NbtCompound();
            tag.putString("name", entry.name);
            tag.putString("uuid", entry.uuid);
            tag.putLong("at", entry.at);
            tag.putString("action", entry.action);
            tag.putString("note", entry.note == null ? "" : entry.note);
            list.add(tag);
        }
        return list;
    }

    private void readEditLog(NbtList list) {
        editLog.clear();
        for (int i = 0; i < list.size(); i++) {
            NbtCompound tag = list.getCompound(i);
            editLog.add(new EditEntry(
                tag.getString("name"),
                tag.getString("uuid"),
                tag.getLong("at"),
                tag.getString("action"),
                tag.getString("note")
            ));
        }
    }

    private static final class EditEntry {
        private final String name;
        private final String uuid;
        private final long at;
        private final String action;
        private final String note;

        private EditEntry(String name, String uuid, long at, String action, String note) {
            this.name = name;
            this.uuid = uuid;
            this.at = at;
            this.action = action;
            this.note = note;
        }
    }
}
