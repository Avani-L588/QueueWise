# QueueWise

**Take a Token. Track Your Turn.**

QueueWise is a lightweight, offline-first Android application built in Kotlin and Jetpack Compose for college queue management. It lets students generate tokens and track their live waiting position across three college counters (**Canteen**, **Laboratory**, and **College Office**), while staff manage each queue from the same device in **Local Demo Mode**.

---

## Key Features (Two Approved Workflows)

### 1. Student Token Generation & Queue Status
- Select one of three independent college services: **Canteen** (`C-xx`), **Laboratory** (`L-xx`), or **College Office** (`O-xx`).
- Generate sequential tokens without overwriting existing tokens.
- View your prominent token number, **Currently Serving** token, dynamically calculated **Waiting Position** (never hardcoded, never negative), and token status (`WAITING`, `NOW SERVING`, `COMPLETED`).
- Switch between active tokens in a service and see clear empty-queue guidance when no tokens exist.

### 2. Staff Queue Management
- Select a college service counter (`Canteen`, `Laboratory`, or `College Office`).
- View the **Currently Serving** token, **Next Waiting** token, and numbered **Waiting Queue** list.
- Press **Call Next** to mark the current serving token `COMPLETED` and promote the next waiting token to `NOW SERVING` without skipping tokens.
- Press **Complete Token** to finish the currently serving token even when no waiting tokens remain.
- Safely prevents advancing an empty queue (`Call Next` disabled + repository guard).

---

## Local Demo Mode & Known Limitations
- QueueWise runs in **Local Demo Mode**: all data is stored locally on the device using **Room (SQLite)**, so tokens and statuses survive app restarts without an internet connection.
- **Limitation:** This workshop MVP does **not** synchronize queues across multiple phones in real time. Multi-device sync would require a backend server, authentication, and cloud database in a future production release.
- Out-of-scope features (payments, food ordering, AI recommendations, GPS, push notifications, analytics, authentication) are intentionally excluded.

---

## Technology Stack
- **Language:** Kotlin (`2.2.10` via AGP `9.1.0` built-in Kotlin)
- **UI & Design System:** Jetpack Compose + Material 3 (Compose BOM `2026.03.01`)
- **Navigation:** Navigation Compose (`2.9.0`)
- **Local Persistence:** Room (`2.7.1`) + KSP (`2.3.6`)
- **Async & State:** Kotlin Coroutines + `StateFlow`
- **Architecture:** MVVM (`Compose UI → ViewModel → Repository → Room Database`)
- **SDK Targets:** `compileSdk = 36`, `targetSdk = 36`, `minSdk = 24`

---

## Project Architecture & Files

```text
app/src/main/java/com/queuewise/app/
├── MainActivity.kt                      # Single Activity hosting Compose UI
├── QueueWiseApplication.kt              # Initializes RoomQueueRepository at startup
├── model/
│   ├── QueueService.kt                  # Canteen, Laboratory, College Office metadata
│   └── QueueModels.kt                   # TokenStatus, QueueToken, QueueSession, QueueCalculator
├── data/
│   ├── QueueRepository.kt               # Repository contract, InMemoryQueueRepository, provider
│   ├── RoomQueueRepository.kt           # Transactional Room-backed implementation
│   └── local/
│       ├── QueueEntities.kt             # ServiceEntity, QueueSessionEntity, QueueTokenEntity
│       ├── QueueDao.kt                  # SQLite queries & Flow observers
│       └── QueueWiseDatabase.kt         # RoomDatabase singleton ("queuewise.db")
└── ui/
    ├── theme/                           # Color.kt, Type.kt, Theme.kt
    ├── components/                      # QueueWiseComponents.kt (shared UI cards & badges)
    ├── navigation/                      # QueueWiseNavGraph.kt
    ├── viewmodel/                       # HomeViewModel, StudentViewModel, StaffViewModel
    └── screens/                         # HomeScreen, StudentTokenScreen, StaffQueueScreen
```

---

## Setup & Execution Instructions

### Prerequisites
- Android Studio (`2026.2.3` or compatible with AGP `9.1.0` / Gradle `9.3.1`)
- Android SDK Platform `36` & Build-Tools `36.0.0`
- JDK 17+ (or Android Studio bundled JBR)

### Build & Run Tests (PowerShell / Terminal)
1. **Run all JVM unit tests & build Debug APK:**
   ```powershell
   .\gradlew.bat testDebugUnitTest assembleDebug --no-daemon
   ```
2. **Run Android Lint:**
   ```powershell
   .\gradlew.bat lintDebug --no-daemon
   ```
3. **Install & run on a connected Android phone (USB Debugging enabled):**
   ```powershell
   .\gradlew.bat installDebug --no-daemon
   .\gradlew.bat connectedDebugAndroidTest --no-daemon
   ```

### Capturing Genuine Screenshots (When Device/Emulator Is Connected)
No fabricated screenshots are included in this repo. Once you connect an Android phone or start an Android Studio emulator:
1. Open **Android Studio → Logcat / Running Devices** and click the **Take Screenshot** camera icon on **Home**, **Student Token**, and **Staff Queue Management**, OR run:
   ```powershell
   & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" exec-out screencap -p > docs\home.png
   ```

---

## Related Documentation
- [PROJECT_SPEC.md](file:///D:/QueueWise/PROJECT_SPEC.md) — Requirements, data model, queue rules, and milestone log
- [TESTING.md](file:///D:/QueueWise/TESTING.md) — Unit test suite results, acceptance criteria, and on-device checklist
- [BUG_LOG.md](file:///D:/QueueWise/BUG_LOG.md) — Bugs encountered during development, root causes, and fixes
- [AI_USAGE.md](file:///D:/QueueWise/AI_USAGE.md) — How AI-assisted development was used responsibly
- [VIVA_AND_DEMO.md](file:///D:/QueueWise/VIVA_AND_DEMO.md) — 12-step demo script and 15 Viva Q&As
