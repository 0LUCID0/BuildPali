# AGENT GUIDELINES & CONSTRAINTS

## Process & Environment Rules
- **NEVER kill `language_server.exe` or IDE Language Server processes.**
  - IDE language servers and background indexing processes must remain running at all times.
  - To work around Windows file locks on `build/` directories without killing `language_server.exe`:
    1. Stop stale Gradle daemons via `java -cp gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain --stop`.
    2. Use PowerShell force-removal on build outputs if necessary: `powershell -Command "Get-ChildItem -Recurse -Filter build -Directory | ForEach-Object { Remove-Item -Recurse -Force $_.FullName -ErrorAction SilentlyContinue }"`.
    3. Run Gradle builds with `--no-build-cache` to avoid cache extraction lock collisions.

## Audits
- After a review or assessment (do the docs match the code, are tests meaningful, progress against the goals), record it in `docs/AUDITS.md`: scope, method, findings, and **what was not checked**. Read its latest entry before starting a new review.
- A check that can be repeated mechanically goes into `./gradlew staticAudit` (`gradle/conventions/static-audit.gradle.kts`), not into the record.
