# 파일 지도: root

> `./gradlew fileMap`이 만든 파일입니다. 손으로 고치지 마세요. 설명의 원본은 각 파일의 머리 설명, package-info.java, FILES.md입니다(AGENTS.md "Docs").

## (루트)

- `.git-blame-ignore-revs` — Commits `git blame` skips (bulk reformatting), so blame points at real changes.
- `.gitattributes` — Line-ending and diff rules git applies per file type.
- `.gitignore` — Files and folders git does not track (build output, run dirs, logs, local tooling).
- `AGENTS.md` — BuildPali agent rules
- `CLAUDE.md` — CLAUDE.md
- `CONTRIBUTING.md` — Contributing to BuildPali (빌드빨리)
- `COPYING` — The GNU GPL v3.0 text the LGPL builds on, shipped beside LICENSE and packed into each mod jar.
- `FILES.md` — Descriptions of files that cannot describe themselves (repo-wide patterns)
- `LICENSE` — The GNU LGPL v3.0 text BuildPali is licensed under (every module except api); packed into each mod jar.
- `README.en.md` — BuildPali
- `README.md` — 빌드빨리 (BuildPali)
- `THIRD_PARTY_NOTICES.md` — Third-party libraries bundled in the BuildPali jars and their licenses
- `build.gradle.kts` — Root build.gradle.kts
- `gradle.properties` — Gradle Properties Gradle itself runs on the JDK in gradle/gradle-daemon-jvm.properties (25); the mods compile with their own toolchains
- `gradlew` — Gradle wrapper launcher for Unix shells; runs the Gradle version pinned in gradle/wrapper.
- `gradlew.bat` — Gradle wrapper launcher for Windows; runs the Gradle version pinned in gradle/wrapper.
- `mkdocs.en.yml` — MkDocs Material site configuration for BuildPali's English GitHub Pages documentation (/en/).
- `mkdocs.yml` — MkDocs Material site configuration for BuildPali's GitHub Pages user documentation.
- `settings.gradle.kts` — Declares the Gradle projects (api, the logic and platform modules per Minecraft version and loader) and plugin repositories.
- `skills-lock.json` — Pins the agent skills installed by `npx skills` (source and version), so updates are reproducible.
- `sodium-dev-mappings.tiny` — Extra mappings that let the dev client remap the Sodium jar it runs with.
