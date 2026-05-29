# ai/logic

## Build Evaluation (Anti-Bias)

이 모듈에는 점수 편향 완화를 위한 평가기가 포함됩니다.

- `dev.buildpali.ai.logic.analysis.evaluation.AntiBiasBuildEvaluator`
- `dev.buildpali.ai.logic.analysis.evaluation.ResourcePackColorVarianceDetector`

## Quick Smoke Run

아래 순서로 컴파일 후 스모크 하네스를 실행할 수 있습니다.

```powershell
.\gradlew :ai:logic:compileJava :ai:logic:compileTestJava --no-daemon
java -cp "ai\logic\build\classes\java\main;ai\logic\build\classes\java\test" dev.buildpali.ai.logic.analysis.evaluation.EvaluationSmokeHarness
```

