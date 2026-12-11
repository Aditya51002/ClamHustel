# Progress Report

## Phase 1: Urgent Fixes

### 1.1 Account isolation
- **Fixed:** Added `userId` fields to `MoodEntity`, `JournalEntity`, `SubjectEntity`, `TaskEntity`, `StudySessionEntity`, `OfflineCacheEntity`, `PendingSyncOpEntity`, `FocusDistractionEventEntity`. Created `MIGRATION_4_5` assigning existing rows to the current `userId`.
- **Fixed:** Implemented `SessionCleaner` to clear all tables for different users on login, wipe Focus Datastore, and cancel scheduled workers. Updated `AuthRepositoryImpl` to invoke `SessionCleaner` properly on `login()`, `register()`, and `logout()`. Also implemented unsynced change warnings on logout via `hasUnsyncedChanges()` detection in `SessionCleaner` and displaying in `ProfileScreen`.

### 1.2 syncWithServer error isolation
- **Fixed:** Wrapped each item synchronization inside a `runItemSync` `try/catch` in `StudyRepository.kt` to catch transient failures and `HttpException` correctly per item, protecting the sync loop from completely crashing unless it's a `401`.

### 1.3 OfflineSyncCoordinator drops ops on 4xx
- **Fixed:** Modified `executeOutboxOp()` in `OfflineSyncCoordinator.kt` to rethrow `401` to trigger an immediate token refresh, treat `400`/`404`/`409` as `FAILED` (rather than successfully dropping them) to let UI prompt Retry/Discard later, and preserve all other errors properly.
- **Tests Updated:** `OfflineCacheAndSyncTest.kt` -> `syncAll replays deletes first then focus session and keeps permanent 4xx errors as failed`.

### 1.4 Token refresh deadlock
- **Fixed:** Configured `AuthAuthenticator.kt` to use an isolated lightweight `OkHttpClient` (`refreshClient`) built independently of `Retrofit` and `authenticator(authAuthenticator)`, performing synchronous HTTP calls to `/api/v1/auth/refresh` correctly. 

### 1.5 API rate limit
- **Fixed:** Updated `app.js` to define `app.set('trust proxy', 1);`. Configured `/api` limiter to track IP and authenticated verified user ID correctly. Created strict endpoint rate limiter `authLimiter` strictly scoped to `/login` and `/register`.

### 1.6 Backup exclusion
- **Fixed:** Set exact exclusion scopes in `backup_rules.xml` and `data_extraction_rules.xml` excluding `clamhustle.db*`, `auth_prefs.xml`, and `datastore/user_prefs.preferences_pb`. 
- **Fixed:** Wrapped `EncryptedSharedPreferences.create()` inside a `try/catch` block that forcefully recreates the encrypted credentials file if corrupted (e.g. following a device transfer).

### 1.7 PATCH /schedules/:id schema validation
- **Fixed:** Added `updateSessionSchema` in `schedule.schema.js` combining strict payload properties utilizing `.strict()` mapping (banning manual injections of `userId`, `xp`, etc.) and mapped `PATCH /schedules/:id` endpoint properly to its validation scope.

## Actual Test Results
- Android (`./gradlew testDebugUnitTest lintDebug assembleDebug`): **BUILD SUCCESSFUL**.
- API (`npm test --runInBand`): **PASS** across all domains including Gamification, Quizzes, Auth, and Schedules.

## Findings That Weren't Real
- The token refresh `deadlock` finding was indeed real due to cyclic dependency of Retrofit and OkHttp inside the Authenticator.
- No findings turned out to be completely false in Phase 1. 

## What Must Be Tested By Hand
- **Account isolation edge cases:** 
  1. Login as User A, start a task, enter Airplane Mode.
  2. Kill app, log out from A, login as User B. 
  3. Validate database clears and User A's task does not leak into User B's profile.
- **Token Refresh Concurrency:**
  - Need to simulate simultaneous requests failing with 401 locally (or simulating poor connection), to guarantee `AuthAuthenticator` correctly halts thread execution while generating one single new refresh token.

## Remaining Risks
- The current implementation handles `OVERLAP_ERROR` and `MISSED` passively by skipping and leaving them in the queue. We may still need conflict resolution UX handling for these specifically in the UI (as per `Retry/Discard`).

### 1.8 Code Review Fixes
- **AuthAuthenticator decoding**: `AuthAuthenticator` now explicitly decodes a `RefreshResponseDto` which only expects `accessToken` and `refreshToken`, and reuses `tokenManager.getUserId()` rather than trying to read `user._id` off the `/auth/refresh` endpoint. Also added `AuthAuthenticatorTest` testing the 10 simultaneous 401s concurrency block lock behavior.
- **SessionCleaner scope**: `AuthRepositoryImpl.register()` now calls `sessionCleaner.clearSession()` matching the `login()` behavior. `SessionCleaner` now calls `wm.cancelUniqueWork("offline_sync_work")` and `studyReminderScheduler.cancelAllSessions()` instead of completely dropping all WorkManager tasks across the application.
- **Outbox Retries & Database**: `OfflineSyncCoordinator` now checks `if (op.retryCount >= 10)` and permanently skips failed items to prevent infinite retry loops.
- **API Fixes & Tooling**: Deleted overlapping dummy `api/overlapRes.json` resources. Configured `.github/workflows/ci.yml` to run CI pipelines directly mimicking the local testing routines (`npm test` / `gradlew testDebugUnitTest`).

Waiting for `continue` before proceeding to Phase 2.
