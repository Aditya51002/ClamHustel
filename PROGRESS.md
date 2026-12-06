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
- Implemented `api` Wellness AI + Support features:
  - `assistant`: `POST /assistant/chat` with history, learning profile, and latest mood contextualization, plus express rate limiting and `ChatMessage` persistence.
  - `insights`: `GET /insights?days` aggregating user wellness stats and caching results in `InsightCache` (TTL 24h).
  - `support`: `GET /support/helplines` (admin seed script reading `helplines.<country>.json`) and `GET /support/nearby` querying OpenStreetMap Overpass API for local clinics/counsellors.
- Implemented `android` Wellness AI + Support UI:
  - `AssistantScreen`: Chat bubble view with suggestion chips and full-screen crisis override sheet linked to helplines.
  - `BreathingScreen`: Generic animated relaxation breathing screen loaded from `res/raw/breathing_patterns.json` with Haptics.
  - `GroundingScreen`: 5-4-3-2-1 technique step-list checklist.
  - `InsightsScreen`: Weekly summary, patterns, and interactive recommendations.
  - `SupportScreen`: Helpline listing with `ACTION_DIAL` intents and location-permission-based OpenStreetMap nearby query listing with `geo:` map intents.

## Endpoints Added
| Method | Endpoint | Description | Auth Required |
| --- | --- | --- | --- |
| GET | `/health` | API Healthcheck | No |
| POST | `/api/v1/auth/register` | Register new user | No |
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

*AI Endpoints (Internal / Called by API only)*
- `POST /v1/assistant/chat`: Conversational UI with AI, triggers actions and handles crisis.
- `POST /v1/planner/generate`: Generates study schedules matching user availability.
- `POST /v1/quiz/generate`: Generates multiple choice questions.
- `POST /v1/insights`: Analyzes cross-domain data to generate weekly summaries and patterns.
- `POST /v1/journal/analyze`: Analyzes text for positive/negative sentiment and themes.

## Open TODOs
- Complete remaining app features (Study, Focus, Tasks, Subjects).
- Implement offline-first Room DB synchronization logic via WorkManager.

## Next Part
- Wait for instructions on which specific feature to implement next.