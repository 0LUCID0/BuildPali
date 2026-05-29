package dev.buildpali.ai.logic.pipeline;

/**
 * 계획에 들어 있는 단일 모듈 호출 항목.
 *
 * <p>{@code moduleId}는 {@link ModuleRegistry}의 등록 ID를 가리키며,
 * {@code subGoal}은 해당 단계에서 LLM에 전달할 보조 목표 텍스트다.
 * 신/구 PlanState NBT 모두 이 모델로 읽어들일 수 있도록 단순한 POJO로 유지한다.
 */
public final class ModuleInvocation {

    private final String moduleId;
    private final String subGoal;

    public ModuleInvocation(String moduleId, String subGoal) {
        this.moduleId = moduleId == null ? "" : moduleId;
        this.subGoal = subGoal == null ? "" : subGoal;
    }

    public String moduleId() { return moduleId; }
    public String subGoal() { return subGoal; }

    /** 직렬화용 단순 표현 ({@code moduleId|subGoal}). */
    public String encode() {
        return moduleId + "|" + subGoal;
    }

    public static ModuleInvocation decode(String s) {
        if (s == null || s.isEmpty()) return new ModuleInvocation("", "");
        int i = s.indexOf('|');
        if (i < 0) return new ModuleInvocation(s, "");
        return new ModuleInvocation(s.substring(0, i), s.substring(i + 1));
    }

    @Override
    public String toString() {
        return subGoal.isEmpty() ? moduleId : moduleId + "(" + subGoal + ")";
    }
}

