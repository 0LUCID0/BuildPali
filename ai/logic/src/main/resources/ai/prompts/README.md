# BuildPali AI Prompts

이 디렉토리는 모듈별 시스템 프롬프트를 외부화한다.

각 파일명은 모듈 ID(`terrain.md`, `road.md`, `plotLayout.md`, `building.md`,
`interior.md`, `decoration.md`, `nature.md`, `validation.md`)와 일치해야 하며,
존재할 경우 모듈의 기본 인라인 프롬프트보다 우선 적용된다.

런타임에 덮어쓰려면 `dev.buildpali.ai.logic.pipeline.PromptLoader#overridePrompt`
를 호출한다. 게임 안에서 덮어쓰는 명령은 아직 없다(`/bp ai prompts` 처리 코드는 있으나 명령 트리에 연결되지 않음).

