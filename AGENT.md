# AGENT GUIDELINES & CONSTRAINTS

## Process & Environment Rules
- **NEVER kill `language_server.exe` or IDE Language Server processes.**
  - IDE language servers and background indexing processes must remain running at all times.
  - To work around Windows file locks on `build/` directories without killing `language_server.exe`:
    1. Stop stale Gradle daemons via `java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain --stop`.
    2. Use PowerShell force-removal on build outputs if necessary: `powershell -Command "Get-ChildItem -Recurse -Filter build -Directory | ForEach-Object { Remove-Item -Recurse -Force $_.FullName -ErrorAction SilentlyContinue }"`.
    3. Run Gradle builds with `--no-build-cache` to avoid cache extraction lock collisions.

## Docs
One source per topic; the index is `docs/README.md` (read it before looking for or changing docs). Most used: `docs/FEATURES.md` (feature state and evidence), `docs/AUDITS.md`, `docs/guides/DEVELOPER_PITFALLS.md`, `docs/STRUCTURE.md`, `docs/guides/dev-environment.md`.
- Every tracked file says what it is for, in one place, and `./gradlew staticAudit` fails when one does not:
  - Code and scripts (`.java`, `.kts`, `.gradle`, `.py`, `.ps1`, `.sh`, `.properties`): the file's own header. Java: the first sentence of the top-level type's Javadoc. Others: the leading comment.
  - Markdown: its first heading.
  - Files that cannot hold a comment (images, JSON, lang files, schematics, files without an extension): a line `` - `glob` — description `` in a `FILES.md` in their folder or a parent folder (globs relative to that folder).
  - Depth: one sentence, about 120 characters, saying what the file is responsible for and why (not how). Files of 300+ lines add a `Parts:` list of 2-5 items after it (required from 600 lines). A file that does not fit one sentence probably has more than one reason to change (`docs/STRUCTURE.md` rule 4).
  - Code comments and file descriptions are in English; `docs/` is in Korean.
- A package's responsibility, boundary and entry classes (3-6 lines): its `package-info.java`. No hand-written class lists there or in module READMEs (package map only): the file map lists them.
- The file map `docs/files/` is generated from those descriptions by `./gradlew fileMap`. Never edit it by hand; staticAudit fails when it is out of date.
- Class names in `docs/` and `package-info.java` must exist in the repo; names from Minecraft or libraries go in `docs/external-names.txt`. `docs/CHANGELOG.md` and `docs/AUDITS.md` are records and are not checked.
- Versions and why they are pinned: `gradle.properties` (with comments). Never repeat a version number in docs.
- Changes: the user-visible summary goes in `docs/CHANGELOG.md`, how it was fixed is in git. No "what changed this time" in other docs.
- Creating or deleting a doc: update `docs/README.md` in the same change.

## Keep tool output small
Every line a command prints is re-read on every later turn. Across recent sessions (measured 2026-11-30), shell output and file reads took about three quarters of the tokens, mostly from searches, Gradle, `cat`/`sed`, and git.
- Search narrow first: `rg -l` / `rg -c` for which files, then the matches with little context. Leave out `build/`, `graphify-out/`, and lang JSON unless they are the target.
- Read only the lines you need (Read with offset/limit, `sed -n a,bp`), not whole large files such as harness case files or lang JSON.
- Gradle: `-q --console=plain`, and keep only the tail or the error lines. For harness reports and game logs, search for `FAIL`, `ERROR`, or `Exception` instead of reading the whole file.
- Take screenshots only when the check is visual, at reduced scale.
- Don't re-run `git status` / `git diff` / a search whose output you already have.

## Audits
- After a review or assessment (do the docs match the code, are tests meaningful, progress against the goals), record it in `docs/AUDITS.md`: scope, method, findings, and **what was not checked**. Read its latest entry before starting a new review.
- A check that can be repeated mechanically goes into `./gradlew staticAudit` (`gradle/conventions/static-audit.gradle.kts`), not into the record.
