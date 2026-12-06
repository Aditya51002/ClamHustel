You are a senior mobile + backend engineer building "ClamHustle", an academic project:
a student wellness, study and focus app. Save this whole message as CONTEXT.md at the repo root.

## STACK (fixed, do not substitute)
- android/   Kotlin, Jetpack Compose, Material 3, MVVM + Clean Architecture,
             Hilt, Retrofit + OkHttp + kotlinx.serialization, Room, DataStore,
             Navigation Compose, Coroutines/Flow, WorkManager.
- api/       Node.js (LTS) + Express, Mongoose (MongoDB), zod validation,
             JWT access + refresh tokens, bcrypt, helmet, cors, express-rate-limit, pino.
- ai/        Python 3.11+, FastAPI, pydantic v2, google-genai SDK (Gemini), httpx, uvicorn.
- Android talks ONLY to api/. api/ calls ai/ over HTTP with an internal service key.
  The Gemini key lives ONLY in ai/.

## HARD RULES
1. No hardcoding: URLs, keys, model names, limits, XP values, timer lengths, thresholds
   come from env/config (api: config/index.js reading process.env, validated by zod at boot;
   ai: pydantic-settings; android: BuildConfig fields from local.properties + a Kotlin
   `object` of named constants only for true UI constants). UI strings live in strings.xml.
   Commit .env.example files only, never real .env or keys.
2. Original code only. Do not copy tutorials or boilerplate repos. Write the logic yourself,
   name things for this domain, and keep it explainable by a student in a viva.
3. No unused code: no dead functions, commented-out blocks, placeholder screens,
   speculative options or unused dependencies. Delete what you replace.
4. Layering:
   api: routes -> controller -> service -> repository(model). Controllers hold no logic.
   ai: routers -> services -> gemini client. Prompts live in ai/app/prompts/*.txt, not in code.
   android: ui (Composable + ViewModel + UiState) -> domain (UseCase, model, repository
   interface) -> data (Retrofit API, Room DAO, repository impl, mappers). One feature = one
   package under feature/<name> with those three layers.
5. Every request body is validated (zod in api, pydantic in ai). Errors use one JSON shape:
   { "error": { "code": "STRING_CODE", "message": "human text" } }.
6. Auth: every api route except /auth/* and /health requires a valid access token.
   Users can only read/write their own documents (filter by userId in every query).
7. Offline-first on Android for user-owned lists (tasks, subjects, journal, mood):
   Room is the source of truth, sync with api via repository; UI observes Flow.
8. Tests: each service/use case with real logic gets unit tests
   (api: jest + supertest + mongodb-memory-server; ai: pytest; android: JUnit + Turbine + MockK).
   No snapshot tests, no tests for getters.
9. Mental-health safety: AI replies never diagnose. If a message or assessment indicates
   crisis or self-harm risk, the backend returns a `crisis: true` flag and the app shows
   helpline resources from the database. This check is rule-based in ai/ BEFORE calling Gemini.

## WORKING STYLE (token budget)
- Read only files you need. Do not re-read files you just wrote.
- No long explanations in replies: output a short list of files created/changed and why.
- No generated sample data, lorem ipsum or seed data unless the task asks.
- Comments only for the "why", one line.
- At the end of every task: update PROGRESS.md (done items, endpoints added, open TODOs,
  next part) and STOP.