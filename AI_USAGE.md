# AI_USAGE.md — Responsible AI-Assisted Development Log

## 1. How AI Was Used
QueueWise was built incrementally across **Milestones 0–7** using **Google Antigravity** as a coding mentor and implementation assistant—never as a runtime dependency inside the Android app itself.

- **Milestone 0 (Inspection):** Inspected the local Windows environment, Android Studio (`AI-262.10968.63.2623.17128235`), Android SDK (`android-36`), Gradle cache (`9.3.1`), and ADB status before writing any code.
- **Milestone 1 (Foundation):** Planned MVVM layers, generated the Material 3 blue/teal theme, Home Screen, and Navigation Compose routes, and verified the initial build.
- **Milestone 2 (Student Workflow):** Designed `QueueCalculator`, `QueueRepository`, and `StudentViewModel`, then added JVM tests for dynamic waiting positions, service switching, and double-tap guards.
- **Milestone 3 (Staff Workflow):** Implemented `callNext`, `completeCurrentToken`, `StaffViewModel`, and `StaffQueueScreen` with empty-queue protection and live synchronization.
- **Milestone 4 (Room Database):** Configured Room (`2.7.1`) and KSP (`2.3.6`), resolved the AGP `9.1.0` built-in Kotlin KSP compatibility error (`BUG-02`), and wired `RoomQueueRepository` at startup.
- **Milestone 5 (Integration):** Added `HomeViewModel` live service summaries and wrote `QueueIntegrationTest` plus the 3-service `RoomQueuePersistenceTest`.
- **Milestone 6 (Testing & Polish):** Audited screen responsiveness (`BUG-03`), ran `lintDebug`, and recorded verified results in `TESTING.md` and `BUG_LOG.md`.
- **Milestone 7 (Documentation & Viva Prep):** Prepared `README.md`, `AI_USAGE.md`, and `VIVA_AND_DEMO.md`.

---

## 2. What Students Reviewed & Verified
- Inspected the Milestone 1 project structure (`settings.gradle.kts`, `libs.versions.toml`, `AndroidManifest.xml`, `MainActivity.kt`, theme, components, screens, and navigation graph).
- Reviewed Milestone 2 validation reports and requested extra tests (`StudentViewModelTest` and explicit `College Office` sequential & position tests) before advancing to Milestone 3.
- Reviewed Milestone 4 persistence status and verified ADB device readiness before advancing to Milestone 5.
- Confirmed that no unverified test claims, fake screenshots, or out-of-scope features were introduced.

---

## 3. Key Concepts Learned
- **Android Build System:** Gradle Version Catalogs (`libs.versions.toml`), AGP `9.1.0` built-in Kotlin, and KSP annotation processing.
- **Jetpack Compose & Material 3:** `@Composable` UI, `StateFlow` collection (`collectAsStateWithLifecycle`), responsive modifiers (`weight`, `widthIn`), and Navigation Compose.
- **MVVM Architecture:** Keeping UI screens stateless, holding UI state in `ViewModel`, keeping queue logic pure in `QueueCalculator`, and abstracting storage behind `QueueRepository`.
- **Local Persistence with Room:** `@Entity` tables, `@Dao` queries returning `Flow`, `@Database`, and atomic SQLite transactions (`withTransaction`).
- **Testing & Debugging:** Writing JVM unit tests (`JUnit 4`, `kotlinx-coroutines-test`), reading full Gradle/Lint errors, and separating verified JVM tests from pending on-device tests.
