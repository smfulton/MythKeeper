# MythKeeper

[![CI](https://github.com/smfulton/MythKeeper/actions/workflows/ci.yml/badge.svg)](https://github.com/smfulton/MythKeeper/actions/workflows/ci.yml)

A modern campaign management platform built for tabletop roleplaying games.

MythKeeper helps Game Masters organize campaigns, manage NPCs, track quests, record session notes, and build immersive worlds through an intuitive web application.

Designed as a full-stack portfolio project, MythKeeper demonstrates enterprise software architecture using Java, Spring Boot, React, and PostgreSQL.

> **Status:** early development. Accounts, campaigns, members and invites, player characters,
> a session log, NPCs, locations, quests, campaign search and live sessions with chat and dice work today.
> See [docs/CURRENT_STATE.md](docs/CURRENT_STATE.md) for details and
> [docs/FEATURE_MAP.md](docs/FEATURE_MAP.md) for the roadmap. Features below marked _(planned)_
> are not built yet.

---

## Features

### Campaign Management

- Create and manage multiple campaigns
- Invite players with shareable codes
- Roles: Owner, DM, Player
- Player characters per campaign: the GM prepares them and players claim one, or players make their own
- Dashboard with live campaign, character, session and quest counts
- My Characters page across all your campaigns
- Session timeline _(planned)_

### NPCs

- Name, title, description and status (alive, dead, unknown)
- Current location
- GM notes and GM-only NPCs hidden from players
- Portraits, also shown on their tokens
- Relationships _(planned)_

### Session Log

- Numbered sessions with date, summary and GM notes
- GM-only sessions
- Search across the campaign
- Rich Markdown editor _(planned)_

### Quests

- Active, completed and failed, with status tabs
- Rewards, quest giver (NPC) and location
- GM-only quests

### World Building

- Nested locations and regions with NPCs in each
- Maps, factions, lore pages and a timeline _(planned)_

### Live Session

- The GM starts a live session from a session log entry
- Real-time chat for the whole table (WebSocket)
- Server-side dice: `/roll 1d20+5 Perception`, advantage `2d20kh1`, `4d6kh3`
- `/gmroll` for rolls only the GM sees
- Notes: `/note` (private, not even the DM), `/pubnote` (table, saved to the session summary), `/dmnote` (GM only, saved to the session's GM notes)

### Virtual Tabletop _(in progress)_

- Shared maps with numbered tokens for players, NPCs and enemies
- Collapsible party, NPC and enemy panel; chat and a dice tray in the corner
- Hidden tokens, enemy HP and conditions, pings
- Initiative: roll, turn order, rounds, timed conditions; can be turned off per campaign
- Square grid fitted to the map, snapping, ruler and area shapes (circle, cone, line, cube) the table sees
- Fog of war: the GM reveals and hides areas with a rectangle or a brush
- Token pictures for characters, NPCs and enemies
- Handouts: a picture or text the GM shows to everyone or to chosen players; they keep it in a list
- Safety tools: lines and veils for the whole table, and an X-card that tells the GM "someone tapped it" and nobody who
- See [docs/LIVE_TABLETOP_PLAN.md](docs/LIVE_TABLETOP_PLAN.md)

### Schedule

- Plan the next sessions; everyone sees the date in their own time zone and says whether they are coming
- Polls: offer several dates, see which suit whom, and pick one
- Add a session to your calendar (`.ics`); the next ones are on the dashboard

### Party loot

- A stash the party shares, and what each character carries of it: take, give, use up, with a log of who did what
- Money in whatever kinds your game has, and an even split that leaves the rest in the stash
- GMs prepare treasure in secret and give it out when it is found

### Notifications

- A bell on every page: session reminders, changes to the schedule, handouts, `@mentions` and whispers, your turn, new members
- Everyone chooses what they hear about, and whether by email too (if the server has a mail server)

### Coming later _(planned)_

- Character sheets for any game system: presets (5th Edition fantasy first, more after a review of popular systems) and a custom sheet builder, with click-to-roll
- Player journals

---

## Technology Stack

### Backend

- Java 21
- Spring Boot 4
- Spring Security
- Spring Data JPA
- PostgreSQL
- Flyway
- JWT Authentication
- Maven

### Frontend

- React 19
- TypeScript
- Vite
- React Router
- Axios
- Tailwind CSS

### DevOps

- Docker Compose (PostgreSQL)
- GitHub Actions: backend tests against PostgreSQL, frontend lint and build, on every PR into `main`

---

## Screenshots

Coming Soon

---

## Project Goals

This project exists to demonstrate modern enterprise software development practices including:

- Layered architecture
- RESTful API design
- Authentication & Authorization
- Database migrations
- Dockerized development
- CI/CD
- Responsive UI
- Automated testing

---

## Planned Features

- Interactive campaign maps
- Timeline visualization
- Initiative tracker
- Dice roller
- AI-powered NPC generation
- Relationship graph
- PDF exports
- Search
- Notifications

---

## Running Locally

### Prerequisites

- Java 21+
- Node 22+
- PostgreSQL 16+ (not needed for the built-in test database or the tests)
- Maven
- Docker (optional)

### Quick start: built-in test database

```bash
cd backend
./mvnw spring-boot:test-run
```

This runs the app on a real PostgreSQL 16 that Maven downloads and that starts and stops with the
app: nothing to install or configure. Data and uploads stay in `backend/.testdb/` (gitignored);
delete that folder to start over. Sign in as `testuser` with password `testpassword`; the app creates
this user at startup if it is missing.

IntelliJ (opened on `backend/`) has a run configuration for it: "MythKeeper test app". In another IDE,
run `TestMythKeeperApplication` from `backend/`. All of this is in the test sources, so it is never part
of the packaged app.

To use your own PostgreSQL instead, follow the next two sections.

### Database

```bash
docker compose up -d   # PostgreSQL 16: db/user "mythkeeper", password "password"
```

### Backend

The app runs with the `local` profile. Copy `backend/src/main/resources/application-example.properties`
to `application-local.properties` (gitignored), then set the datasource username/password to match
your database and a `jwt.secret` of at least 32 characters.

```bash
cd backend

./mvnw spring-boot:run      # http://localhost:8080/api/health
./mvnw test                 # uses a fresh built-in database
```

### Frontend

```bash
cd frontend

npm install

npm run dev                 # http://localhost:5173
npm test                    # unit tests (Vitest)
```

**On your phone:** `npm run dev` also prints a link and a QR code with this computer's current address
(such as `http://192.168.1.20:5173`). Open it on any device on the same Wi-Fi. If it doesn't load, allow Node.js on
private networks in the Windows Firewall. To share a table screen or join link with other devices, use that
address on the computer too. Everyone on your network can reach the app while it runs; for only this computer,
use `npm run dev -- --host localhost`.

### Production configuration

With the `prod` profile the API docs are off and SQL and debug logging are quiet (see the end of
`application.properties`). The rest comes from environment variables, which Spring Boot maps onto the
property names. The app won't start without `JWT_SECRET`.

| Variable | Example | Notes |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` | Overrides the default `local` profile |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://db-host:5432/mythkeeper` | |
| `SPRING_DATASOURCE_USERNAME` | `mythkeeper` | |
| `SPRING_DATASOURCE_PASSWORD` | | Secret |
| `JWT_SECRET` | | Secret, at least 32 characters, e.g. `openssl rand -base64 48` |
| `APP_CORS_ALLOWED_ORIGINS` | `https://mythkeeper.example.com` | Comma-separated frontend origins |
| `JWT_EXPIRATION` | `900000` | Optional; access token lifetime in milliseconds, default 15 minutes. The app renews it on its own |
| `APP_AUTH_REFRESH_TOKEN_DAYS` | `30` | Optional; how long a sign-in lasts without being used |
| `APP_AUTH_COOKIE_SECURE` | `true` | Optional. The refresh cookie is `Secure` by default, so production must be HTTPS (browsers accept it on `http://localhost`) |
| `APP_AUTH_COOKIE_SAME_SITE` | `Lax` | Optional. Use `None` only if the frontend and API are on different sites |
| `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT` | `smtp.example.com`, `587` | Optional; your email provider's SMTP server. Without it and `APP_MAIL_FROM` no email is sent |
| `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` | | Optional; the password is secret |
| `SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_REQUIRED` | `true` | Use it with port 587, so that nothing is sent unencrypted |
| `APP_MAIL_FROM` | `MythKeeper <table@example.com>` | Optional; the sender of emails |
| `APP_ADMIN_USERNAMES` | `ana` | Optional; comma-separated usernames that may open the status page (`/admin`). Sign up first, then set it: nobody can sign up under a listed name |
| `APP_LEGAL_OPERATOR` | `Ana Rivera` | Who runs the site, named in the terms and privacy policy (`/legal`). Empty: the page says "not given yet" |
| `APP_LEGAL_CONTACT` | `table@example.com` | Where people write about their data and misuse; an email address becomes a link |
| `APP_LEGAL_JURISDICTION` | `Ontario, Canada` | Whose law governs the terms |
| `APP_RATE_LIMITS_CHAT` | `20` | Optional; also `_CHAT_STEADY`, `_NOTIFY`, `_UPLOAD`, `_HEAVY`, `_JOIN`, `_PASSWORD`, `_REGISTER`, `_PASSWORD_RESET`, `_CLIENT_ERROR`. How often each may be done (defaults in `docs/FEATURE_MAP.md`, X.15); 0 turns one off |
| `APP_FRONTEND_URL` | `https://mythkeeper.example.com` | Where the web app is, for links in emails |

The API sends its own security headers (CSP, `Referrer-Policy`, `nosniff`, no framing, and HSTS over
HTTPS). Whatever serves the built frontend has to set them for its pages.

The UI calls `http://localhost:8080/api` by default; set `VITE_API_URL` in `frontend/.env.local` to change it.

---

## Project Structure

```
mythkeeper/

backend/            Spring Boot API (feature packages: auth, user, campaign, common)
frontend/           React + Vite app (src/features/*)
docs/               CURRENT_STATE.md, FEATURE_MAP.md and feature plans
docker-compose.yml  Local PostgreSQL

README.md
```

---

## API Documentation

With the backend running, open **http://localhost:8080/swagger-ui.html** (raw OpenAPI spec at
`/v3/api-docs`). To call protected endpoints:

1. Run `POST /api/v1/auth/login` with "Try it out" and copy the `token` from the response.
2. Click **Authorize**, paste the token (without `Bearer `) and apply.

Ids are random 12-character texts such as `k3x9QvT2mbZp`; database numbers are never shown or accepted.

The permission rules behind each endpoint are summarized in
[docs/CURRENT_STATE.md](docs/CURRENT_STATE.md#3-rest-api-base-apiv1).

---

## License

MIT