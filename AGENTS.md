# Repository Guidelines

## Project Structure & Module Organization

ScopAi is an Android-only Kotlin app using Jetpack Compose, Circuit, and kotlin-inject.

- `app/`: Android application, activity, root DI components, and integration tests.
- `ui/core/`: shared Compose dependencies and theme.
- `ui/main/`: injectable UI entry point, main state, presenter, UI factories, and Circuit configuration.
- `ui/navigation/`: serializable screen definitions; extend `AppScreen` for destinations.
- `data/core/`: shared dependencies and `Singleton`/`ActivityScope` annotations.
- `gradle/build-logic/`: convention plugins; dependency versions live in `gradle/libs.versions.toml`.

Production Kotlin lives in `src/main/kotlin/`; Android resources belong in `src/main/res/`. JVM tests currently use `app/src/test/java/`; emulator tests use `app/src/androidTest/java/`.

## Build, Test, and Development Commands

Local development commands, run from the repository root:

- `rtk proxy ./gradlew :app:assembleDebug`: build the debug APK.
- `rtk proxy ./gradlew :app:installDebug`: install on a connected device or emulator.
- `rtk proxy ./gradlew :app:testDebugUnitTest`: run JVM unit tests.
- `rtk proxy ./gradlew :app:connectedDebugAndroidTest`: run Android, Compose, DI, and presenter tests.
- `rtk proxy ./gradlew :app:lintDebug`: run Android Lint.

The Gradle daemon uses JDK 25; convention plugins configure Java 17 compilation. Compilation targets Android API 37.1, with minimum API 24.

## Coding Style & Naming Conventions

Follow official Kotlin style with four-space indentation. Use `PascalCase` for types/composables, `camelCase` for functions/properties, and lowercase packages under `dev.nesyou.scopai`. Follow existing names such as `MainState`, `MainEvent`, `MainPresenter`, and `MainUiFactory`.

Reuse `com.nesyou.android.app`, `com.nesyou.android.library`, and `com.nesyou.compose`; keep common configuration in build logic. Prefer `projects.ui.main` accessors. No dedicated formatter is configured.

## Testing Guidelines

Use JUnit 4, AndroidJUnitRunner, Compose tests, and Circuit's `FakeNavigator`. Name files `*Test.kt` and methods after observable behavior. Presenter tests currently run on Android to use the real Compose runtime. Verify navigation, DI scopes, and activity recreation when changing those boundaries. No coverage threshold is configured; inspect test reports as well as Gradle exit status.

## Commit & Pull Request Guidelines

History uses short descriptive subjects, such as `Gradle conventions` and `Setup circuit entry point`. Keep commits focused. PR descriptions should explain behavior changes, affected modules, and verification; link relevant issues and include screenshots for visible UI changes.

## Agent Workflow & Local Configuration

Prefix shell commands with `rtk`. Agents must follow `.agents/skills/gradle-run/SKILL.md` and its managed `create`/`run`/`finish` workflow for Gradle execution. Keep SDK paths in ignored `local.properties`; preserve unrelated workspace changes.
