# BuildPali AI Prompts

이 디렉토리는 모듈별 시스템 프롬프트를 외부화한다.

각 파일명은 모듈 ID(`terrain.md`, `road.md`, `plotLayout.md`, `building.md`,
`interior.md`, `decoration.md`, `nature.md`, `validation.md`)와 일치해야 하며,
존재할 경우 모듈의 기본 인라인 프롬프트보다 우선 적용된다.

런타임에 덮어쓰려면 `dev.buildpali.ai.logic.pipeline.PromptLoader#overridePrompt`
를 호출한다. 게임 안에서는 `/bp ai prompts list|reload|show <id>|reset <id>`로 보고, 다시 읽고, 메모리 안 덮어쓰기를 지운다(덮어쓰기를 새로 넣는 명령은 없음).

