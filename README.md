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

### AI (`ai/.env`)
| Variable | Description | Default |
| --- | --- | --- |
| `GEMINI_API_KEY` | Google Gemini API key | required |
| `GEMINI_MODEL` | Gemini model identifier | gemini-1.5-flash |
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
| **Gamification** | API & Android | XP ledger, Level progression curve, Streaks, Challenges, and Aggregated Progress Overview |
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
| POST/GET | `/api/v1/schedules` | Study session management | Yes |
| POST | `/api/v1/schedules/generate` | Generate AI schedule preview | Yes |
| POST | `/api/v1/schedules/accept` | Accept AI study schedule | Yes |
| GET/PATCH | `/api/v1/daily-goals` | Track daily study goals | Yes |
| POST/GET | `/api/v1/pomodoro/sessions` | Log completed pomodoro blocks | Yes |
| POST | `/api/v1/quizzes/generate` | Generate AI quiz | Yes |
| GET | `/api/v1/quizzes` | List available quizzes | Yes |
| GET | `/api/v1/quizzes/:id` | Get quiz questions (secure) | Yes |
| POST | `/api/v1/quizzes/:id/attempts` | Submit & score quiz attempt | Yes |
| GET | `/api/v1/quizzes/results` | Get quiz attempt history | Yes |
| GET | `/api/v1/progress/overview` | Aggregated gamification stats | Yes |
| POST/PATCH | `/api/v1/focus/sessions` | Focus sessions & stats | Yes |
