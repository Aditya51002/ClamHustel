# ClamHustle

Student wellness, study, and focus application.

## Architecture

```mermaid
graph TD
    Android[Android App / Kotlin / Compose] -->|REST / JWT| API[Node.js Express API]
    API -->|HTTP + Service Key| AI[Python FastAPI + Gemini AI]
    API -->|Mongoose| DB[(MongoDB)]
```

---

## How to Run Each Service

### 1. API Service (Node.js)
```bash
cd api
npm install
cp .env.example .env
# Edit .env with your MongoDB URI and secrets
npm run dev
```

### 2. AI Service (Python FastAPI)
```bash
cd ai
python3 -m venv venv
source venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
# Edit .env with your Gemini API key
fastapi dev app/main.py
```

### 3. Android App
Open the `android/` directory in Android Studio. Ensure you create a `local.properties` file with `api.baseUrl="http://10.0.2.2:3000"`. Run the app from Android Studio.

---

## Environment Variables

### API (`api/.env`)
| Variable | Description | Default |
| --- | --- | --- |
| `PORT` | Server port | 3000 |
| `MONGO_URI` | MongoDB connection string | required |
| `JWT_ACCESS_SECRET` | Secret for access tokens | required |
| `JWT_REFRESH_SECRET` | Secret for refresh tokens | required |
| `AI_SERVICE_URL` | URL of FastAPI AI service | http://localhost:8000 |
| `AI_SERVICE_KEY` | Internal shared service key | required |

| `BCRYPT_SALT_ROUNDS` | bcrypt hashing cost factor | `10` |
| `SUPPORT_CACHE_TTL_MS` | Cached helpline lookup TTL (ms) | `86400000` |
| `STUDY_SESSION_MISS_GRACE_MINUTES` | Grace window after scheduled session end before auto-transition to `MISSED` | `60` |

### AI (`ai/.env`)
| Variable | Description | Default |
| --- | --- | --- |
| `GEMINI_API_KEY` | Google Gemini API key | required |
| `GEMINI_MODEL` | Gemini model identifier | gemini-3.5-flash-lite |
| `SERVICE_KEY` | Internal shared service key | required |

---

## Feature List & Modules

| Module / Feature | Component | Description |
| --- | --- | --- |
| **Auth** | API & Android | JWT Authentication, Refresh Rotation, Account Lockout |
| **Users** | API | Profile management and cascading account deletion |
| **Wellness** | API & Android | Mood logging & summary, PSS-10 Stress assessment, Journaling with async AI sentiment & crisis analysis |
| **Support** | API & Android | Helplines directory & OpenStreetMap Overpass nearby support finder |
| **Study Planning** | API & Android | Subjects, Tasks, AI Study Schedule generator, and Daily Goals with Achievement events |
| **Pomodoro & Quizzes** | API & Android | Timer engine with background support & server-scored AI quizzes |
| **Gamification** | API & Android | Shared XP ledger & level curve, Academic/Wellbeing XP split, durable events, achievements, daily/weekly/special quests, timezone streaks |
| **Focus & Blocking** | API & Android | Focus mode, strict mode cooldowns, and distraction attempts tracking |

---

## API Endpoint Table

| Method | Endpoint | Description | Auth Required |
| --- | --- | --- | --- |
| POST | `/api/v1/auth/register` | Register user | No |
| POST | `/api/v1/auth/login` | Login user | No |
| POST | `/api/v1/auth/refresh` | Refresh access token | No |
| POST | `/api/v1/auth/logout` | Revoke refresh token | No |
| GET | `/api/v1/users/me` | Get current user profile | Yes |
| PATCH | `/api/v1/users/me` | Update user profile | Yes |
| DELETE | `/api/v1/users/me` | Delete account and data | Yes |
| POST | `/api/v1/mood` | Log mood entry | Yes |
| GET | `/api/v1/mood` | Get mood history | Yes |
| GET | `/api/v1/mood/summary` | Get mood stats summary | Yes |
| GET | `/api/v1/stress/assessment` | Get PSS-10 questions | Yes |
| POST | `/api/v1/stress/assessment` | Submit PSS-10 answers | Yes |
| POST | `/api/v1/journal` | Create journal entry | Yes |
| GET | `/api/v1/journal` | Paginated journal entries | Yes |
| GET | `/api/v1/learning-profile` | Get learning profile | Yes |
| PUT | `/api/v1/learning-profile` | Update learning profile | Yes |
| POST | `/api/v1/assistant/chat` | AI wellness & study chat | Yes |
| GET | `/api/v1/insights` | Weekly AI wellness insights | Yes |
| GET | `/api/v1/support/helplines` | Get country helplines | Yes |
| GET | `/api/v1/support/nearby` | Find nearby support (OSM) | Yes |
| POST/GET | `/api/v1/subjects` | Subjects CRUD | Yes |
| POST/GET | `/api/v1/tasks` | Tasks CRUD & filters | Yes |
| POST/GET | `/api/v1/schedules` | Study session management (manual + AI) | Yes |
| GET | `/api/v1/schedules/accountability/today` | Reconcile overdue sessions & fetch today's accountability summary | Yes |
| POST | `/api/v1/schedules/:id/start` | Start planned session (`IN_PROGRESS`), record timestamp & lateness | Yes |
| POST | `/api/v1/schedules/:id/complete` | Complete session (`COMPLETED`) & idempotently award scaled XP | Yes |
| POST | `/api/v1/schedules/:id/miss` | Mark session `MISSED` (0 XP) | Yes |
| POST | `/api/v1/schedules/:id/cancel` | Cancel session (`CANCELLED`) | Yes |
| POST | `/api/v1/schedules/:id/reschedule` | Reschedule active/missed session to a new non-overlapping slot | Yes |
| POST | `/api/v1/schedules/:id/extend` | Extend study session duration & shift overlapping upcoming sessions | Yes |
| GET | `/api/v1/schedules/:id/reward` | Inspect session base XP, lateness, potential XP, and earned XP | Yes |
| POST | `/api/v1/schedules/generate` | Generate AI schedule preview | Yes |
| POST | `/api/v1/schedules/accept` | Accept AI study schedule | Yes |
| GET/PATCH | `/api/v1/daily-goals` | Track daily study goals | Yes |
| POST/GET | `/api/v1/pomodoro/sessions` | Log completed pomodoro blocks | Yes |
| POST | `/api/v1/quizzes/generate` | Generate AI quiz | Yes |
| GET | `/api/v1/quizzes` | List available quizzes | Yes |
| GET | `/api/v1/quizzes/:id` | Get quiz questions (secure) | Yes |
| POST | `/api/v1/quizzes/:id/attempts` | Submit & score quiz attempt | Yes |
| GET | `/api/v1/quizzes/results` | Get quiz attempt history | Yes |
| GET | `/api/v1/progress/overview` | Aggregated progress & gamification stats | Yes |
| GET | `/api/v1/gamification/profile` | Shared player level, total/academic/wellbeing XP, streak & badge summary | Yes |
| GET | `/api/v1/gamification/history` | Paginated `XpLedger` transaction history | Yes |
| GET | `/api/v1/gamification/achievements` | Full badge catalog with tier, category, progress & unlock state | Yes |
| GET | `/api/v1/gamification/quests` | Daily, weekly, and special quests in user's configured timezone | Yes |
| GET | `/api/v1/gamification/streaks` | User streaks with daily activity history | Yes |
| GET | `/api/v1/gamification/unlocks` | Level-based feature unlocks (Level 3–30, including Smart Focus Continuity at Lv 10) | Yes |
| POST | `/api/v1/wellness/exercises/complete` | Record breathing/grounding exercise completion (awards XP only when completed) | Yes |
| POST/PATCH | `/api/v1/focus/sessions` | Focus sessions, `plannedSessionId` link, distraction batches & stats | Yes |

---

## Gamification Engine & UI Modernization

- **XP Rules & Wellbeing Safeguards (`api/src/data/gamification.json`, `api/src/modules/gamification/`):**
  - Academic rules: `TASK_COMPLETED` (50 × low/med/high priority multiplier, skipped when linked to a planned `StudySession`), `STUDY_SESSION_COMPLETED` (20 base, 4 quarter lateness intervals), `POMODORO_COMPLETED` (2/min), `FOCUS_COMPLETED` (2/min × 1.5 strict, skipped when `plannedSessionId` is set), `QUIZ_SUBMITTED` (10/correct + 25 perfect bonus), `DAILY_GOAL_MET` (100 base), `FOCUS_BROKEN` (-10 penalty).
  - Wellbeing rules (with daily caps and safeguards): `MOOD_LOGGED` (10 base, 30/day cap), `JOURNAL_WRITTEN` (15 base, 30/day cap), `BREATHING_COMPLETED` (10 base, 30/day cap), `GROUNDING_COMPLETED` (10 base, 30/day cap), `ASSESSMENT_COMPLETED` (15 base, 15/day cap). Mood score, journal sentiment/length, and PSS-10 stress band never alter XP, incomplete relaxation exercises award 0 XP, and streaks never compel wellbeing activities or deduct XP when broken.
  - Durable event processing (`GamificationEvent` + `GamificationProfile` + `UserAchievement` + `UserChallenge` + `Streak`) with idempotent `(userId, eventType, sourceId)` ledger keys, timezone-aware daily/weekly period boundaries, and `PENDING -> PROCESSING -> COMPLETED/FAILED` retry tracking.
  - **Deferred Scope:** Reward Shop, tokens, virtual currency, and cosmetic inventory remain explicitly deferred.
- **Android UI Modernization:** Refactored `BreathingScreen` (synchronized 4-4-4-4 visual phases + pause/resume + completion-only XP), `FocusRunningScreen` (animated progress ring, Strict Mode indicator, distractions badge), `StressScreen` (PSS-10 radio/card selection + Previous/Next retention + submit confirmation), unified `backdropGlass` light refraction rim across `GlassNavDock` and `ModalDrawerSheet`, plus Achievements & XP History cards in `ProgressScreen` and filtered Daily/Weekly/Special Quests in `ChallengesScreen`.

---

## Migrations, Compatibility & Android Permissions

- **MongoDB `StudySession` & `FocusSession`:** New accountability fields (`status`, `timezone`, `scheduledStartAt`, `scheduledEndAt`, `actualStartedAt`, `completedAt`, `missedAt`, `cancelledAt`, `lateStartMinutes`, `xpEarned`, `xpAwarded`, `requiresAttention`, `rescheduledCount`, `focusSessionId`) default backward-compatibly (`SCHEDULED`, `done` synced to `status === 'COMPLETED'`, legacy `done: true` records treated as `COMPLETED`). `FocusSession` adds optional `plannedSessionId`; `DistractionAttempt` adds optional `eventId` with a unique sparse index `(userId, sessionId, eventId)` for idempotent batch retries.
- **Android Room (`v2 -> v3 -> v4`):** `MIGRATION_2_3` alters `study_sessions` with accountability/XP columns and creates `focus_distraction_events`; `MIGRATION_3_4` adds `originalDate`, `originalStartMin`, `originalDurationMin`, `extensionMinutes`, `extensionCount`, and `adjustmentReason`.
- **Notification Channels & Audio:** Dedicated v2 channels (`focus_timer_silent_v2`, `focus_completion_v2`, `study_reminders_v2`, `progress_updates_v2`, `general_reminders_v2`) with bundled `res/raw/` audio chimes (`focus_complete_chime.wav`, `study_reminder_tone.wav`, `progress_reward_chime.wav`) and DataStore-backed notification/continuity preferences.
- **Android Notifications & Exact Alarms:** `AndroidManifest.xml` declares `POST_NOTIFICATIONS` (runtime on Android 13+) and `SCHEDULE_EXACT_ALARM` (exact alarm permission on Android 12+). If exact alarms or notifications are denied, `StudyReminderScheduler` falls back to inexact `AlarmManager.setAndAllowWhileIdle` + `WorkManager` reconciliation (`StudySessionReconcileWorker`), while `PlanScreen` displays an actionable in-app prompt.
