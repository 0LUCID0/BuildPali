# Phase 10 Quick Start

Phase 10 adds an online learning loop that chooses the best AI strategy from outcome rewards.

## Added components

- `AiOutcomeEvent`: normalized event schema for success, quality, latency, and satisfaction.
- `PolicyBanditOptimizer`: epsilon-greedy strategy selector with reward scoring.
- `Phase10LearningOrchestrator`: online ingest + rolling metrics.
- `Phase10DemoRunner`: tiny CLI runner for local smoke checks.
- `PolicyBanditOptimizerTest`: unit tests for scoring and learning behavior.

## Quick try (verified demo run)

```powershell
Set-Location "c:\Users\kjm28\아무거나\Workspace\projects\buildpali"
.\gradlew.bat :ai:logic:classes --console=plain
java -cp "ai\logic\build\classes\java\main" dev.buildpali.ai.logic.advanced.Phase10DemoRunner
```

## Optional: unit tests

```powershell
Set-Location "c:\Users\kjm28\아무거나\Workspace\projects\buildpali"
.\gradlew.bat :ai:logic:test --tests "*PolicyBanditOptimizerTest" --console=plain
```

Known note from this workspace snapshot:
- `:ai:logic:test` was observed to fail with JUnit class loading (`ClassNotFoundException`) even when test class files are present in `ai/logic/build/classes/java/test`.
- Use the verified demo run above for immediate smoke validation.

## Next integration step

Wire `AiOutcomeEvent` creation into the existing feedback pipeline (Phase 5/7) so outcomes are streamed to `Phase10LearningOrchestrator` in real sessions.
