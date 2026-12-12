# TESTING.md — QueueWise

## 1. Automated Verification Summary
- **Command Executed:** `.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest --no-daemon`
- **Build Result:** `BUILD SUCCESSFUL in 1m 19s` (83 actionable tasks executed/up-to-date, exit code `0`)
- **JVM Unit Tests:** **22 tests run, 22 passed, 0 skipped, 0 failures, 0 errors**
- **Android Lint (`lintDebug`):** **0 errors, 17 version-update advisories** (no code, accessibility, manifest, or resource errors)
- **Instrumented Android Tests (`connectedDebugAndroidTest`):** Compiled into `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk`, **not yet executed on a phone/emulator** because no Android device is attached to ADB (`adb devices -l` returned empty) and no AVD system image is installed.

---

## 2. Executed JVM Unit Test Suites (22/22 Passed)

| Suite | Tests | Result | What It Verifies |
| :--- | :---: | :--- | :--- |
| `QueueServiceTest` | 2 | Passed | Exactly 3 services (`Canteen`, `Laboratory`, `College Office`) and `fromId` fallback |
| `QueueCalculatorTest` | 5 | Passed | Dynamic waiting positions, non-negative bounds (`>= 0`), cross-service isolation, forward-only `TokenStatus` transitions, `College Office` calculation |
| `InMemoryQueueRepositoryTest` | 3 | Passed | Sequential token numbering, 3-service isolation, `callNext` / `completeCurrentToken`, empty-queue guard |
| `RoomQueueRepositoryTest` | 2 | Passed | `RoomQueueRepository` transactions, idempotent seeding, empty-queue guard, and simulated restart continuity via `PersistedFakeQueueDao` |
| `HomeViewModelTest` | 1 | Passed | Live Home summary lines across empty, waiting, serving, and completed states |
| `StudentViewModelTest` | 4 | Passed | Initial empty state, sequential token generation, service switching isolation, rapid double-tap `isGenerating` guard |
| `StaffViewModelTest` | 4 | Passed | Empty-queue button disabling, `Call Next` + `Complete Token` sync with `StudentViewModel`, rapid tap guard, service isolation |
| `QueueIntegrationTest` | 1 | Passed | Full Home + Student + Staff + `RoomQueueRepository` flow, invalid-operation guards, and simulated restart continuity |

---

## 3. Acceptance Criteria Checklist (Master Prompt Section 14)

### Student Workflow Tests
- [x] Can a student select a service? *(Verified at ViewModel/Repository level; Compose screen compiled, pending live device tap check)*
- [x] Can a student generate a token? *(Verified in `StudentViewModelTest`, `InMemoryQueueRepositoryTest`, `RoomQueueRepositoryTest`)*
- [x] Is the token number sequential? *(Verified for Canteen, Laboratory, College Office)*
- [x] Is the waiting position correct? *(Verified in `QueueCalculatorTest`, `StudentViewModelTest`, `QueueIntegrationTest`)*
- [x] Is the current token displayed correctly in state? *(Verified in `StudentViewModelTest`, `StaffViewModelTest`, `QueueIntegrationTest`)*
- [x] Does the status change correctly (`WAITING -> NOW SERVING -> COMPLETED`)? *(Verified in `StaffViewModelTest`, `QueueIntegrationTest`)*

### Staff Workflow Tests
- [x] Can staff select a service? *(Verified in `StaffViewModelTest`)*
- [x] Can staff view waiting tokens? *(Verified in `StaffViewModelTest`)*
- [x] Does Call Next advance the correct token? *(Verified in `InMemoryQueueRepositoryTest`, `RoomQueueRepositoryTest`, `StaffViewModelTest`)*
- [x] Does the completed token update correctly? *(Verified in `StaffViewModelTest`, `RoomQueueRepositoryTest`)*
- [x] Does an empty queue prevent invalid advancement? *(Verified in `InMemoryQueueRepositoryTest`, `RoomQueueRepositoryTest`, `StaffViewModelTest`, `QueueIntegrationTest`)*

### Integration & On-Device Verification
- [x] Does the student state reflect queue changes? *(Verified in `StaffViewModelTest` & `QueueIntegrationTest`)*
- [x] Are separate service queues independent? *(Verified in all repository/ViewModel tests; on-device SQLite test written in `RoomQueuePersistenceTest`)*
- [x] Are duplicate actions handled correctly? *(Verified in `StudentViewModelTest` & `StaffViewModelTest`)*
- [ ] **On-device SQLite persistence & manual UI walkthrough on physical phone/emulator** — Pending execution of `.\gradlew.bat connectedDebugAndroidTest --no-daemon` and `.\gradlew.bat installDebug --no-daemon` once a phone is connected via USB Debugging (or an emulator AVD is created).
