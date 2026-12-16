# Chopper & Buggy - Repository AGENTS.md

Repo-specific contract for **Chopper & Buggy** (`com.happypuppy.chopperandbuggy`). Workspace rules in `/Users/guy/dev/android/AGENTS.md` and `/Users/guy/dev/android/games/AGENTS.md` also apply; this file takes precedence for Chopper & Buggy decisions.

## Identity & Stack
- **Package ID:** `com.happypuppy.chopperandbuggy`
- **Engine:** libGDX `1.14.2` (Kotlin, JVM `17` target), AGP `9.5.2` (built-in Kotlin; never apply `org.jetbrains.kotlin.android`), Gradle `9.9.2` (daemon pinned to JDK 21 in `gradle/gradle-daemon-jvm.properties`)
- **SDK Floor:** `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`
- **Viewport & Orientation:** `sensorLandscape` with `ExtendViewport(960f, 540f)` (Y-up world coordinates; cover-aspect parallax backdrops)
- **Permissions:** Zero `INTERNET` permission. 100% offline-first, no ads, no analytics, no telemetry.

## Architecture & Pure-Kotlin Rules
- `app/src/main/java/com/happypuppy/chopperandbuggy/sim/` and `ui/StartupSplashController.kt` MUST have zero `android.*` or `com.badlogic.gdx.*` imports so `./gradlew :app:testDebugUnitTest` executes deterministically on the JVM.
- `SpriteBatch.end()` disables `GL_BLEND`. Always call `GameUiPrimitives.enableAlphaBlend()` before blended `ShapeRenderer` passes.
- Keep `render()` allocation-free using pre-allocated scratch objects and pooled particles/projectiles, and dispose every `Texture`, `BitmapFont`, `SpriteBatch`, `ShapeRenderer`, `Sound`, and `Music` in `dispose()`.
- Always stop looping `rotor_loop.wav` and music cleanly on `PAUSED`, `STAGE_CLEAR`, `GAME_OVER`, `READY`, and Android `onPause()`.

## Build, Test & Emulator Commands
- Run Gradle with Android Studio JBR:
  ```bash
  JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
    ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
  ```
- Target `Pixel_10` explicitly on port `5564` (`-s emulator-5564`), never bare `adb`, never physical phones.
- Verify 16 KB ELF alignment (`align 2**14` or `2**16`) on `lib/arm64-v8a/*.so` and `x86_64` inside release APK/AABs.
- Never use emojis or em dashes (U+2014) in code, comments, commit messages, or docs. Never push to remote or publish to Play without explicit approval.

## Agent Execution

- Use subagents (`invoke_subagent`, `run_workflow`, `/swarm`) and/or Rex panes running separate `agy` instances (`rex split` / `rex window new ... -- agy -i "..."` or `agy -p "..."`) as needed when parallelism, context isolation, or a live monitorable session makes sense. Skip delegation for trivial edits; isolate concurrent writers via `workspace: "share"` or `git worktree add`, and follow `/Users/guy/dev/android/AGENTS.md` (Section 4) and `android-orchestration`.
- Prompt the user **one decision or action at a time** (multiple choice via `ask_question` when available, with `(Recommended)` first and a brief reason; see `/Users/guy/dev/android/AGENTS.md` Section 5).
- **UI Controls:** Prefer clear, recognizable icons over text labels in buttons, toolbars, and compact controls whenever the meaning is obvious (pair icon-only controls with localized `contentDescription`, tooltips where helpful, and `>= 48.dp` touch targets; keep concise text only when an icon alone would be ambiguous).
