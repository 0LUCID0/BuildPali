# 파일 지도: gradle

> `./gradlew fileMap`이 만든 파일입니다. 손으로 고치지 마세요. 설명의 원본은 각 파일의 머리 설명, package-info.java, FILES.md입니다(AGENTS.md "Docs").

## gradle

- `gradle-daemon-jvm.properties` — Gradle runs on JDK 25 (Fabric Loom 1.19+ needs it); the mods still compile for the Java their Minecraft needs (toolchains)

## gradle/conventions

- `fabric-mod.gradle.kts` — BuildPali Fabric Mod Convention - 공통 Java 설정 (Java 21, UTF-8) - 공통 리포지토리 - 공통 태스크 설정 - 통합 Minecraft 게임 디렉토리 설정
- `forge-mod.gradle.kts` — BuildPali Forge Mod Convention - 공통 Java 설정 (Java 21, UTF-8) - 공통 리포지토리 - 공통 태스크 설정
- `logic-guard.gradle.kts` — BuildPali Logic Guard Convention (Perfectionist + Brigadier-only + No-doc-string false positives) - Java 8 강제 - 금지 의존성 검사(선언된 deps만, resolving 없음) - 금지 소스 패턴 검사(main+test) - 주석/문자열/문자 리터럴 내부는 검사 제외(문서/테스트용 문자열 오탐 방지)...
- `roadmap-numbers.gradle.kts` — Keeps docs/ROADMAP.md item numbers in order after an item is removed or moved, and every reference to an item pointing at the item it meant: ./gradlew roadmapRenumber renumbers the "### N." headings 1, 2, 3...
- `static-audit.gradle.kts` — Static audit: the repeatable checks from the 2026-11-17 review (docs/AUDITS.md), so nobody has to remember them.

## gradle/wrapper

- `gradle-wrapper.jar` — Gradle wrapper bootstrap that downloads the pinned Gradle distribution.
- `gradle-wrapper.properties` — Pins the Gradle distribution the wrapper downloads.
