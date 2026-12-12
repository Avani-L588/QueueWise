# VIVA_AND_DEMO.md — Demonstration Flow & Viva Q&A

## Part 1: 12-Step Final Demonstration Plan

Run QueueWise on an Android phone (or Android Studio emulator) and follow these exact steps:

1. **Open QueueWise:** Point out the **QueueWise** logo, tagline (*"Take a Token. Track Your Turn."*), **Local Demo Mode** badge, and the three service cards (**Canteen**, **Laboratory**, **College Office**) showing *"Queue empty"*.
2. **Select Canteen:** Tap the **Canteen** service card, then tap **Student Section**.
3. **Generate a Student Token:** Tap **Generate Token for Canteen** → verify token **C-01** appears with status **`WAITING`**, Currently Serving `--`, and Waiting Position `#1` (`Next in line (0 ahead)`).
4. **Generate Another Token:** Tap **Generate Token for Canteen** again → verify token **C-02** is generated sequentially with Waiting Position `#2` (`1 ahead of you`).
5. **Open Staff Queue Management:** Press Back to Home → tap **Staff Queue Management**.
6. **View the Waiting Queue:** Show that **Currently Serving** is `--`, **Next Waiting** is `C-01`, and the **Waiting Queue** lists `#1 C-01` and `#2 C-02`.
7. **Press Call Next:** Tap **Call Next (C-01)** → verify **Currently Serving** becomes `C-01`, **Next Waiting** becomes `C-02`, and only `C-02` remains in the waiting list.
8. **Return to the Student Screen:** Press Back to Home (note Canteen card now shows `"Serving C-01 • 1 waiting"`) → tap **Student Section**.
9. **Verify Updated Status & Position:** Tap `C-01` in the token strip to show status **`NOW SERVING`** and Waiting Position `0` (*"It is your turn!"*); tap `C-02` to show status **`WAITING`** and Waiting Position `#1` (`Next in line`).
10. **Demonstrate Another Service:** Tap the **Laboratory** filter chip (or go via Home) → generate `L-01` → verify Laboratory starts independently at `L-01` without affecting Canteen or College Office.
11. **Restart the Application:** Swipe QueueWise away from Android Recents (force close) and reopen the app.
12. **Verify Locally Saved Data:** Confirm Home still displays `"Serving C-01 • 1 waiting"` for Canteen and `"1 waiting • Not started yet"` for Laboratory, and opening Student/Staff screens restores all tokens from Room (`queuewise.db`).

---

## Part 2: Beginner-Friendly Viva Questions & Answers

### 1. What is QueueWise?
QueueWise is a lightweight Android app (*"Take a Token. Track Your Turn."*) that helps college students generate digital queue tokens and track their turn, while helping staff call the next student in order.

### 2. What problem does it solve?
In college canteens, laboratories, and administrative offices, students wait in physical lines without knowing which token is currently being served or how many people are ahead of them. QueueWise makes the queue order clear and organized.

### 3. Why did we select this project?
It solves a real everyday college problem while keeping the scope focused on two clear workflows—Student Token Tracking and Staff Queue Management—which is realistic to build, test, and explain thoroughly.

### 4. Why Kotlin?
Kotlin is Google's official language for Android development. It is concise, readable, reduces null-pointer crashes with built-in null safety, and works natively with Coroutines and Jetpack Compose.

### 5. Why Jetpack Compose?
Jetpack Compose lets us build modern Material 3 Android screens directly in Kotlin functions (`@Composable`) instead of managing separate XML layout files, and the UI automatically updates whenever our `StateFlow` data changes.

### 6. What is MVVM?
MVVM stands for **Model–View–ViewModel**.
- **View (Compose Screens):** Displays the UI and forwards button taps.
- **ViewModel:** Holds screen state (`StateFlow`) across rotations and calls the Repository.
- **Model / Repository / Room:** Stores data and enforces queue rules (`QueueCalculator`, `RoomQueueRepository`).

### 7. Why use Room?
Room is Android's official Jetpack library built on top of SQLite. It stores our services, queue sessions, and tokens locally on the phone so data persists after closing and reopening the app, and checks SQL queries at compile time.

### 8. What is a DAO?
DAO stands for **Data Access Object** (`QueueDao.kt`). It is an interface where we define methods with `@Query`, `@Insert`, and `@Update` annotations, and Room generates the SQLite database code for us automatically.

### 9. How are tokens generated?
Each service has a `QueueSessionEntity` row storing `nextTokenNumber` (starting at `1`). When a student taps **Generate Token**, `RoomQueueRepository` runs a database transaction that creates a new `QueueTokenEntity` in `WAITING` status with `nextTokenNumber` and increments `nextTokenNumber` by 1.

### 10. How is waiting position calculated?
`QueueCalculator.calculateWaitingPosition` counts how many `WAITING` tokens for the **same service** have `tokenNumber <= yourTokenNumber`. If your token is `NOW SERVING` or `COMPLETED`, it returns `0`, so the waiting position is always dynamic and never negative.

### 11. How does staff queue advancement work?
When staff tap **Call Next**, `RoomQueueRepository.callNext` runs inside a transaction: it finds the lowest-numbered `WAITING` token for that service, marks any `NOW_SERVING` token as `COMPLETED`, promotes the next waiting token to `NOW_SERVING`, and updates `currentServingToken`. If no waiting tokens exist, it returns `QueueEmpty` without advancing.

### 12. How are different services separated?
Every token and session row stores a `serviceId` (`"canteen"`, `"laboratory"`, or `"college_office"`). Every Room query, repository transaction, and `QueueCalculator` calculation filters strictly by `serviceId`, so advancing one counter never affects the others.

### 13. What is Local Demo Mode?
Local Demo Mode means QueueWise stores everything locally on a single Android phone using Room SQLite, requiring no internet connection and allowing both Student and Staff workflows to be demonstrated on one device.

### 14. What are the current limitations?
Because it runs offline on one device, queues are **not** synchronized in real time across multiple students' and staff members' phones. Also, in this development environment, automated tests were run on JVM while live phone/emulator UI verification awaits connecting an Android device.

### 15. What could be improved in a future version?
A future production version could add a cloud backend (such as REST API + WebSockets or Firestore), role-based staff login, and push notifications when a student's token is next in line.
