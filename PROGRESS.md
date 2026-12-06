# ClamHustle Progress

## Done Items
- Saved project rules and context.
- Scaffolded monorepo structure (`android`, `api`, `ai`).
- Added dependencies and Hilt setup for Android.
- Created Express API with middleware, config, and `/health` route.
- Created FastAPI AI service with security checks and `/health` route.
- Verified basic health check tests for API and AI services.
- Implemented `api` core modules (`auth` and `users`).
- Added zod schema validation and JWT authentication middleware.
- Implemented deletion registry for cascading deletes across user collections.
- Wrote and passed tests for auth and users endpoints.
- Implemented `ai` Gemini client integration (`google-genai` aio client).
- Created AI prompt templates for `assistant`, `planner`, `quiz`, `insights`, and `journal`.
- Implemented AI rule-based safety checks (Crisis keyword short-circuit).
- Implemented all 5 AI routers (`/chat`, `/planner/generate`, `/quiz/generate`, `/insights`, `/journal/analyze`).
- Created robust unit tests for AI service (mocked Gemini, validated safety logic and payload filtering).
- Added `aiClient` to `api` via `axios`, with a request interceptor to properly map AI backend 503/timeout errors into valid API AppErrors.
- Implemented `android` core modules (`network`, `database`, `datastore`, `designsystem`, `util`).
- Implemented `android` Retrofit network layer with OkHttp `AuthInterceptor` and synchronous token-refresh `AuthAuthenticator` (mapping to the CONTEXT.md error payload).
- Built Android user preference tracking with `DataStore` (Theme, FocusTheme, DailyGoalMinutes).
- Added testable `Clock` and `DispatcherProvider` to `core/util`.
- Implemented `feature/auth` with `AuthRepositoryImpl`, `AuthViewModel` (UiState/Event pattern), and Compose `LoginScreen` and `RegisterScreen`.
- Designed main `AppNavHost` resolving start destination by checking if the user `isLoggedIn()`.
- Wrote unit tests for `AuthViewModel` using Turbine and `AuthAuthenticator` using MockK.
- Implemented `api` modules for Wellness features (`mood`, `stress`, `journal`, `learningProfile`) with logic tests.
- Implemented `android` Room DAOs and Entities for `Mood` and `Journal`.
- Implemented `WellnessApiService` and `WellnessRepository` covering local DB and remote API logic.
- Implemented fully functional Jetpack Compose screens and ViewModels for Mood, Stress (PSS-10), Journal, and Learning Profile Onboarding.
- Implemented `api` Wellness AI + Support features (Assistant chat, Insights with 24h cache, Support helplines & OSM Overpass nearby search).
- Implemented `android` Wellness AI + Support UI (Assistant chat screen, Breathing screen, Grounding screen, Insights screen, Support screen).
- Implemented `api` Study Planning modules (`subjects`, `tasks`, `schedules`, `daily-goals`), complete with event bus singleton and event subscriptions (`POMODORO_COMPLETED` automatically updating daily goals).
- Implemented `api` Pomodoro + Quizzes modules (`pomodoro` sessions, secure `quizzes` generation via AI, and server-scored quiz attempts).
- Implemented `api` Gamification module (XP ledger, level curve calculations, consecutive day streaks, period-based challenges, event bus listeners, and `GET /progress/overview` aggregation pipeline).
- Implemented `api` Focus + Blocking modules (`FocusSession`, `DistractionAttempt`, statistics endpoints).
- **PART 9 (Review & Cleanup)**:
  - Performed hardcoding sweep (moved thresholds, XP values, and rules to configuration files and JSON data stores).
  - Cleaned up dead code and unused files across `api`, `ai`, and `android`.
  - Audited security posture: verified `auth` middleware across all user-owned routes, enforced tenant data isolation (`userId` filter on all queries), helmet, and payload size limitations.
  - Documented MongoDB indexes for frequent queries.
  - Ran all test suites (`npm test` for API, `pytest` for AI) with 100% passing results.
  - Created a comprehensive `README.md` with architecture diagram, execution guide, env table, feature mapping, and complete endpoint table.

## Endpoints Added
| Method | Endpoint | Description | Auth Required |
| --- | --- | --- | --- |
| GET | `/health` | API Healthcheck | No |
| POST | `/api/v1/auth/register` | Register user | No |
| POST | `/api/v1/auth/login` | Login user (with lockout) | No |
| POST | `/api/v1/auth/refresh` | Rotate refresh token | No |
| POST | `/api/v1/auth/logout` | Revoke refresh token | No |
| GET | `/api/v1/users/me` | Get current user profile | Yes |
| PATCH | `/api/v1/users/me` | Update current user profile | Yes |
| DELETE | `/api/v1/users/me` | Delete user and all associated data | Yes |
| POST | `/api/v1/mood` | Log a mood | Yes |
| GET | `/api/v1/mood` | Get mood history | Yes |
| GET | `/api/v1/mood/summary` | Get summary math | Yes |
| GET | `/api/v1/stress/assessment` | PSS-10 Items | Yes |
| POST | `/api/v1/stress/assessment` | Score PSS-10 | Yes |
| POST | `/api/v1/journal` | Create journal (AI async) | Yes |
| PATCH | `/api/v1/journal/:id` | Update journal | Yes |
| GET | `/api/v1/journal` | Cursor pagination journals| Yes |
| GET | `/api/v1/learning-profile/questions` | Get onboarding questions | Yes |
| GET | `/api/v1/learning-profile` | Get learning profile | Yes |
| PUT | `/api/v1/learning-profile` | Update learning profile | Yes |
| POST | `/api/v1/assistant/chat` | Contextual AI chat with rate-limit | Yes |
| GET | `/api/v1/insights` | Aggregated stats + 24h cache | Yes |
| GET | `/api/v1/support/helplines` | Get helplines by country | Yes |
| GET | `/api/v1/support/nearby` | OpenStreetMap Overpass query | Yes |
| POST / GET | `/api/v1/subjects` | Subjects CRUD | Yes |
| PATCH / DELETE | `/api/v1/subjects/:id` | Subjects update/delete | Yes |
| POST / GET | `/api/v1/tasks` | Tasks CRUD + filters | Yes |
| PATCH / DELETE | `/api/v1/tasks/:id` | Tasks update/delete (emits TASK_COMPLETED) | Yes |
| POST / GET | `/api/v1/schedules` | Study Sessions CRUD + overlap check | Yes |
| POST | `/api/v1/schedules/generate` | Generate AI schedule preview | Yes |
| POST | `/api/v1/schedules/accept` | Accept and save AI schedule preview | Yes |
| GET / PATCH | `/api/v1/daily-goals` | Get/Update today's study goal | Yes |
| POST / GET | `/api/v1/pomodoro/sessions` | Log & get Pomodoro completion sessions | Yes |
| POST | `/api/v1/quizzes/generate` | Generate AI Quiz via Gemini | Yes |
| GET | `/api/v1/quizzes` | List available quizzes | Yes |
| GET | `/api/v1/quizzes/:id` | Get quiz (without exposing correctIndex) | Yes |
| POST | `/api/v1/quizzes/:id/attempts` | Server-side scored quiz attempt submission | Yes |
| GET | `/api/v1/quizzes/results` | Get historical quiz attempts & averages | Yes |
| GET | `/api/v1/progress/overview` | Get aggregated XP, level, streaks, and stats | Yes |
| POST | `/api/v1/focus/sessions` | Start focus session | Yes |
| PATCH | `/api/v1/focus/sessions/:id/end` | End focus session (emits FOCUS_COMPLETED / FOCUS_BROKEN) | Yes |
| POST | `/api/v1/focus/sessions/:id/distractions` | Batch submit distraction attempts | Yes |
| GET | `/api/v1/focus/stats` | Get aggregated focus minutes, completion rates & distractions | Yes |

*AI Endpoints (Internal / Called by API only)*
- `POST /v1/assistant/chat`: Conversational UI with AI, triggers actions and handles crisis.
- `POST /v1/planner/generate`: Generates study schedules matching user availability.
- `POST /v1/quiz/generate`: Generates multiple choice questions.
- `POST /v1/insights`: Analyzes cross-domain data to generate weekly summaries and patterns.
- `POST /v1/journal/analyze`: Analyzes text for positive/negative sentiment and themes.

## Open TODOs
- None. Project is complete.

## Next Part
- Completed.