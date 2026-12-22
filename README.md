# Krikbuzz Live

Real-time cricket match centre built with **Java Spring Boot 3**, **raw WebSockets**, **Flyway + PostgreSQL** *(with zero-install H2 PostgreSQL-mode `local` profile)*, **grounded AI** *(Gemini / Groq / OpenRouter + deterministic fallbacks)*, and a **mobile-first React + Vite + TypeScript + Tailwind PWA**.

## Features Completed

- **M1 Auth & Roles:** Signup/login with BCrypt + JWT Bearer tokens; roles `fan` and `admin` strictly enforced on the server (public signup always assigns `fan`).
- **M2 Live Feed & Scorecard:** Sequenced deliveries with `UNIQUE(match_id, seq)` and `PESSIMISTIC_WRITE` row locking; accurate overs/run-rate math (legal balls only); auto-looping `demo` ball simulator every 2.5s (strictly increasing `seq` across cycles).
- **M3 Realtime WebSocket Hub:** Raw JSON WebSocket at `/ws?matchId=<id>&since=<seq>` (no STOMP); subscribe-first replay buffer guarantees missed balls arrive in order before live ones with zero duplicates; **50 concurrent clients measured at 52 ms max latency** (`< 1s` target).
- **M4 Predictions & Leaderboard:** Over run buckets (`0-5`, `6-10`, `11+`), locked when the over starts (`409`), no duplicate predictions (`409`), automatic scoring (`10` exact / `3` adjacent / `0` opposite), live WebSocket leaderboard pushes.
- **M5 Fan Chat:** Realtime match chat, sliding-window **5 messages / 10 seconds** rate limiter (`429`), two-stage moderation returning **`422`** on abuse before persisting or broadcasting.
- **M6 Grounded AI:**
  - Async non-blocking 1-line commentary per ball (`aiExecutor` never blocks live feed) with deterministic factual fallback.
  - `MatchFactsBuilder` computes exact batting/bowling/extras/boundary/wicket aggregates in Java; `POST /api/matches/{id}/ask` answers strictly from stored facts and refuses out-of-scope questions (`grounded: false`).
- **M7 Mobile-First Web Client:** Responsive stadium-dark UI with `aria-live="polite"` scoreboard, bottom mobile tabs / 2-column desktop layout, WS status badge, loading/empty/error states, keyboard-accessible auth modal, admin simulate toolbar.
- **G2 Innings Summary:** Async 3-highlight innings summary persisted and pushed when an innings ends (`GET /api/matches/{id}/summaries`).
- **Bonus Features Included:**
  - **Offline PWA Scorecard:** Service worker caches app shell + `localStorage` caches latest match snapshot & recent balls (`OFFLINE · CACHED` badge).
  - **Voice "Ask the Match":** Browser `SpeechRecognition` microphone input + optional `speechSynthesis` read-aloud toggle.

## Project Structure
```text
e:\KrikBuzz\
├── docker-compose.yml       # PostgreSQL 16 + Redis 7 (optional for local dev)
├── .env.example
├── backend/                 # Java 21 / Spring Boot 3.5 + Flyway (V1..V5) + JUnit 5 tests
└── frontend/                # React 18 + Vite + TypeScript + Tailwind + PWA
```

## Run Locally (Two Terminals)

### Terminal 1 — Backend (`http://localhost:8080`)
Uses zero-install `local` profile (H2 in PostgreSQL compatibility mode):
```powershell
$env:JAVA_HOME = "C:\Program Files\Java\jdk-26"
& "C:\Users\Ayush1\.m2\wrapper\dists\apache-maven-3.10.3-bin\6peav3cc9tsvr1impa9rhdop5n\apache-maven-3.10.3\bin\mvn.cmd" -f e:\KrikBuzz\backend\pom.xml spring-boot:run
```
Seeded admin account: **`admin@krikbuzz.live` / `Admin@12345`**

To enable live LLM responses (optional — works offline with deterministic fallbacks):
```powershell
$env:LLM_PROVIDER = "gemini"     # or "groq" or "openrouter"
$env:LLM_API_KEY = "your-api-key"
```

To switch to PostgreSQL via Docker:
```powershell
docker compose up -d
$env:SPRING_PROFILES_ACTIVE = "postgres"
```

### Terminal 2 — Frontend (`http://localhost:5173`)
```powershell
cd e:\KrikBuzz\frontend
npm install
npm run dev
```
Open **http://localhost:5173** on your browser (Vite proxies `/api` and `/ws` directly to `localhost:8080`).

## Run Automated Tests
```powershell
# Backend (19 unit, contract, 50-client WS latency, replay, prediction, chat, AI tests)
$env:JAVA_HOME = "C:\Program Files\Java\jdk-26"
& "C:\Users\Ayush1\.m2\wrapper\dists\apache-maven-3.10.3-bin\6peav3cc9tsvr1impa9rhdop5n\apache-maven-3.10.3\bin\mvn.cmd" -f e:\KrikBuzz\backend\pom.xml -o test

# Frontend type-check & production bundle
cd e:\KrikBuzz\frontend
npm run build
```

## Required Contract Reference
| Method | Endpoint | Auth | Notes |
|---|---|---|---|
| `GET` | `/api/health` | Public | `{ "status": "ok" }` |
| `POST` | `/api/auth/signup` | Public | `{ email, password, name }` → `{ token, user }` (always `fan`) |
| `POST` | `/api/auth/login` | Public | `{ email, password }` → `{ token, user }` |
| `GET` | `/api/auth/me` | Bearer | Current session user |
| `GET` | `/api/matches` | Public | Includes live `demo` match |
| `GET` | `/api/matches/:id/balls?since=<seq>` | Public | Strictly `seq > since`, ascending |
| `WS` | `/ws?matchId=<id>&since=<seq>` | Public | JSON frames: `ball`, `commentary`, `leaderboard`, `chat`, `innings_summary` |
| `POST` | `/api/matches/:id/predictions` | Bearer | `{ innings, over, bucket }` (`0-5`, `6-10`, `11+`) |
| `GET` | `/api/matches/:id/leaderboard` | Public | Live ranked prediction points |
| `GET` | `/api/matches/:id/predictions/me` | Bearer | Current user's picks |
| `POST` | `/api/matches/:id/chat` | Bearer | `{ text }` (`429` rate limit, `422` moderation) |
| `GET` | `/api/matches/:id/chat` | Public | Recent chronological messages |
| `POST` | `/api/matches/:id/ask` | Public/Bearer | `{ question }` → `{ answer, grounded }` |
| `GET` | `/api/matches/:id/summaries` | Public | 3-highlight AI innings summaries |
| `POST` | `/api/matches/:id/simulate` | **Admin only** | `401` unauth, `403` fan |
