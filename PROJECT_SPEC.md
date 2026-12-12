# PROJECT_SPEC.md — QueueWise

## 1. Project Name & Tagline
- **Project Name:** QueueWise
- **Tagline:** Take a Token. Track Your Turn.
- **Package Name:** `com.queuewise.app`

## 2. Problem Statement
College students frequently wait in physical lines at the **Canteen**, **Laboratory**, and **College Office** without knowing which token is currently being served, how many people are ahead of them, or when their turn will arrive. Staff also need a quick, reliable way to view waiting tokens and call the next student.

## 3. Approved Features (Strictly 2 Primary Workflows)
1. **Student Token Generation & Queue Status**
   - Select one of 3 services (`Canteen`, `Laboratory`, `College Office`).
   - Generate sequential tokens per service.
   - View own token number, currently serving token, dynamically calculated waiting position (never negative), and token status (`WAITING`, `NOW SERVING`, `COMPLETED`).
2. **Staff Queue Management**
   - Select a service.
   - View currently serving token and waiting tokens list.
   - Press **Call Next** to advance the queue and mark the previous serving token as `COMPLETED`.
   - Prevent advancing an empty queue or skipping waiting tokens.

## 4. Out-of-Scope Features
- Online payments or food ordering
- AI features or recommendations
- GPS tracking or push notifications
- Usage analytics or complex user authentication
- Multi-device real-time cloud synchronization

## 5. Technology Stack
- **Language:** Kotlin (`2.2.10` via AGP `9.1.0` built-in Kotlin)
- **UI:** Jetpack Compose + Material 3 (Compose BOM `2026.03.01`)
- **Navigation:** Navigation Compose (`2.9.0`)
- **Local Database:** Room (`2.7.1`) + KSP (`2.3.6`)
- **Async & State:** Kotlin Coroutines + `StateFlow`
- **Build System:** Gradle `9.3.1` / Android Gradle Plugin `9.1.0`, `compileSdk = 36`, `minSdk = 24`, `targetSdk = 36`

## 6. Architecture
Beginner-friendly MVVM:
`Compose UI (Screens) → ViewModel (StateFlow & Actions) → Repository (Queue Logic) → Room Database (DAO & Entities)`

## 7. Screen Descriptions
1. **Home Screen (`HomeScreen.kt`):** QueueWise logo/title/tagline, `Local Demo Mode` badge, 3 selectable service cards (`Canteen`, `Laboratory`, `College Office`), and entry cards for **Student Section** and **Staff Queue Management**.
2. **Student Token Screen (`StudentTokenScreen.kt`):** Selected service, Generate Token button, large token number, Currently Serving number, dynamic Waiting Position, and token status.
3. **Staff Queue Management (`StaffQueueScreen.kt`):** Selected service, Currently Serving token, next waiting token, waiting queue list, Call Next & Complete Token actions, and empty queue state.

## 8. Database Design (Implemented in Milestone 4)
- `ServiceEntity` (`services`): `serviceId`, `serviceName`, `isActive`
- `QueueSessionEntity` (`queue_sessions`): `sessionId`, `serviceId`, `currentServingToken`, `nextTokenNumber`, `sessionStatus`
- `QueueTokenEntity` (`queue_tokens`): `tokenId`, `serviceId`, `tokenNumber`, `status`, `createdAt`

## 9. Queue Rules
1. Every service maintains an independent queue.
2. Token numbers are sequential within each service.
3. New tokens never overwrite existing tokens.
4. Calling next moves the previous `NOW SERVING` token to `COMPLETED` and promotes the earliest `WAITING` token to `NOW SERVING`.
5. `COMPLETED` tokens cannot return to `WAITING`.
6. Empty queues cannot be advanced.
7. Waiting position is computed from actual queue rows (`>= 0`).
8. Queue data persists locally across app restarts.

## 10. Completed Milestones
- **Milestone 0 — Environment & Project Inspection:** Completed and approved.
- **Milestone 1 — Project Foundation:** Scaffolded Gradle/Android project (`com.queuewise.app`), created Material 3 blue/teal light theme, reusable UI components, `HomeScreen`, initial `StudentTokenScreen` & `StaffQueueScreen` destinations, and `QueueWiseNavGraph`.
- **Milestone 2 — Student Workflow:** Implemented `QueueModels.kt` (`TokenStatus`, `QueueToken`, `QueueSession`, `QueueCalculator`), `QueueRepository.kt` (`InMemoryQueueRepository`), `StudentViewModel.kt`, and full `StudentTokenScreen.kt` (service selector chips, sequential token generation, large token card, currently serving display, dynamic non-negative waiting position, status badge, token switch strip, and empty queue state).
- **Milestone 3 — Staff Workflow:** Added `callNext` and `completeCurrentToken` with empty-queue and forward-transition guards in `QueueRepository.kt`, implemented `StaffViewModel.kt`, refactored shared `ServiceSelectorRow` into `QueueWiseComponents.kt`, built `StaffQueueScreen.kt`, and connected `QueueWiseNavGraph.kt`.
- **Milestone 4 — Local Database:** Configured Room (`2.7.1`) + KSP (`2.3.6`), created `QueueEntities.kt`, `QueueDao.kt`, `QueueWiseDatabase.kt`, `RoomQueueRepository.kt`, and `QueueWiseApplication.kt`, and wired `QueueRepositoryProvider.initialize(this)` at startup so queues persist locally across restarts.
- **Milestone 5 — Integration:** Added `HomeViewModel.kt` so `HomeScreen` displays live per-service queue summaries (`ServiceCard`), expanded `RoomQueuePersistenceTest.kt` to cover all 3 services across SQLite close/reopen, and added end-to-end `QueueIntegrationTest.kt` verifying Student/Staff/Home synchronization, empty-queue & invalid-operation guards, and service isolation across simulated restarts.
- **Milestone 6 — Testing & UI Polish:** Extracted `ScreenSectionHeader`, added `widthIn(max = 640.dp)` responsive centering across all 3 screens, tightened `StaffSummaryRow` overflow handling, added `HomeViewModelTest.kt`, ran `lintDebug` (0 errors) + 22/22 unit tests, and created `TESTING.md` and `BUG_LOG.md`.
- **Milestone 7 — Final Preparation:** Created `README.md`, `AI_USAGE.md`, and `VIVA_AND_DEMO.md` (12-step demonstration flow and 15 beginner-friendly Viva Q&As).

## 11. Pending Tasks
- **On-Device Execution & Screenshots:** Connect a physical Android phone (or create an emulator AVD) to run `connectedDebugAndroidTest`, install `app-debug.apk`, perform the 12-step live walkthrough, and capture genuine screenshots.

## 12. Known Limitations
- **Local Demo Mode:** Single-device offline demonstration only; no multi-phone real-time synchronization.
- No AVD/emulator system image is currently installed in the local Android SDK (`C:\Users\win11\AppData\Local\Android\Sdk`).

## 13. Important Development Decisions
- Used AGP `9.1.0` with Gradle `9.3.1` and AGP's built-in Kotlin support plus `org.jetbrains.kotlin.plugin.compose` (`2.2.10`) to match the locally installed Android Studio 2026.2.3 environment.
- Used `QueueService` enum (`Canteen`, `Laboratory`, `College Office`) with distinct token prefixes (`C`, `L`, `O`) so queues remain clearly identifiable.
