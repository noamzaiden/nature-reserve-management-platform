# Nature Reserve Management System

[![CI](https://github.com/noamzaiden/nature-reserve-management-system-solo/actions/workflows/ci.yml/badge.svg)](https://github.com/noamzaiden/nature-reserve-management-system-solo/actions/workflows/ci.yml)

A full-stack platform for running Israeli nature reserves and keeping hikers safe. Reserve managers track hazards on a live map, send their field rangers to deal with them, and decide what the public sees. Travelers get nearby alerts on their phone, even without signal, and can report new problems with a photo and an exact location. An administrator assigns reserves to managers.

![Manager control center](docs/images/web-manager-map.png)

## Contents

- [What it does](#what-it-does)
- [Engineering highlights](#engineering-highlights)
- [Screenshots](#screenshots)
- [Architecture](#architecture)
- [Getting started](#getting-started)
- [Configuration](#configuration)
- [API overview](#api-overview)
- [Testing and CI](#testing-and-ci)
- [Project structure](#project-structure)

## What it does

**Travelers (Android)**
- Opens on what matters right now: which reserve you are in, the nearest alerts with distance and direction, weather, and sunset time
- Alert list and map, filtered by area, type, and risk level
- Nearest water, restrooms, first aid, exits, and parking
- Report 10 kinds of problems with your location (or a point picked on the map) and photos or video
- Keeps working offline with the last saved data, which matters inside reserves

**Reserve managers (web)**
- Overview of every assigned reserve, with key numbers and the events that need attention first
- Control center: reserve map with filters, and events or places created by clicking the map
- Event drawer: send a ranger, change status and priority, publish to travelers, tidy up a traveler's wording, view photos, and see the full change history
- Rangers: keep the field team of each reserve with contact details and availability (available, busy, on a report, off duty), call them with one tap, and see who handles which report. Availability follows the work: sending a ranger puts them on the report, and closing it frees them.
- Manage points of interest and request access to more reserves

**Administrator (web)**
- Catalog of 30 reserves as a table or map, with server-side filters
- Approve manager requests, which assigns the reserve, or reject them

## Engineering highlights

| Area | What was done |
| --- | --- |
| **Efficient sync** | The app reads one `/api/public/feed` with `If-None-Match`. Unchanged data returns an empty `304`, so a 30-second poll usually costs a few bytes. Before, it sent one request per reserve every 15 seconds, plus one per reserve for places. |
| **Offline first** | The last feed is saved to disk atomically, so the app opens instantly and works without signal. Syncing pauses in the background and backs off from 5 to 60 seconds after failures. |
| **Database work** | Admin counts come from one grouped query instead of loading every event. Entity graphs and fetch joins prevent N+1 queries, and indexes (including a partial index for the public feed) cover the hot paths. |
| **Responsive dashboard** | Changes update a single item in place instead of reloading the whole dashboard. Data refreshes live only while the tab is visible, POIs load only for the open reserve, and search is debounced. |
| **Dispatch rules** | Ranger availability is kept in step with events in one service: assigning, reassigning, closing, reopening, and deleting each update the ranger, and every change goes into the audit history. Rangers are scoped to their reserve, so a manager only ever sees their own team. |
| **Security** | JWT with secret length checks, BCrypt, per-client rate limits on sign-in, sign-up, and reports, timing-safe sign-in, reserve ownership checks in every service, public payloads without reporter names, and HTTPS-only release builds. |
| **Reliability** | One JSON error format for every failure, timestamps stored in UTC (`TIMESTAMPTZ`), request timeouts, report photos compressed and streamed in chunks, and an audit trail for every event change. |
| **Operations** | Docker Compose for the whole stack, nginx with a same-origin API proxy and caching headers, health and readiness probes, a non-root container, Flyway migrations, and an optional demo data loader. |
| **Quality** | Backend tests run against a throwaway PostgreSQL through Testcontainers. CI builds and tests the backend, web app, Android app, and both Docker images on every pull request. |

## Screenshots

### Web dashboard

| Manager overview | Rangers |
| --- | --- |
| ![Manager overview](docs/images/web-manager-overview.png) | ![Rangers](docs/images/web-manager-rangers.png) |

| Event with its ranger and history | Places |
| --- | --- |
| ![Event drawer](docs/images/web-manager-event.png) | ![Places](docs/images/web-manager-places.png) |

| Administrator catalog | Administrator reserve view |
| --- | --- |
| ![Administrator catalog](docs/images/web-admin-catalog.png) | ![Administrator reserve view](docs/images/web-admin-reserve.png) |

| Reserve access requests | Approving requests |
| --- | --- |
| ![Manager requests](docs/images/web-manager-requests.png) | ![Administrator requests](docs/images/web-admin-requests.png) |

| Sign in | Phone layout |
| --- | --- |
| ![Sign in](docs/images/web-login.png) | <img src="docs/images/web-phone.png" width="240" alt="Dashboard on a phone"> |

### Android app

| Today | Alerts | Map | Report |
| --- | --- | --- | --- |
| <img src="docs/images/mobile-today.png" width="190" alt="Today screen"> | <img src="docs/images/mobile-alerts.png" width="190" alt="Alerts screen"> | <img src="docs/images/mobile-map.png" width="190" alt="Reserve map"> | <img src="docs/images/mobile-report.png" width="190" alt="Report screen"> |

All screenshots use the built-in demo data.

## Architecture

```mermaid
flowchart LR
    Traveler([Traveler<br/>Android app])
    Staff([Manager or admin<br/>browser])

    subgraph Docker Compose
        Web[nginx<br/>React dashboard<br/>/api proxy]
        Api[Spring Boot API<br/>JWT, rate limits, ETags]
        Db[(PostgreSQL 16)]
        Media[(Media volume)]
    end

    Maps[Google Maps]
    Weather[OpenWeather]

    Staff --> Web
    Web --> Api
    Traveler -- "feed with ETag, reports" --> Api
    Api --> Db
    Api --> Media
    Staff -.-> Maps
    Traveler -.-> Maps
    Traveler -.-> Weather
```

| Part | Technologies |
| --- | --- |
| Backend | Java 17, Spring Boot 4, Spring Security, JWT, JPA/Hibernate, Flyway, MapStruct, Actuator |
| Database | PostgreSQL 16 |
| Web dashboard | React 18, Vite, Axios, Google Maps JavaScript API, plain CSS design system |
| Android app | Java, Android SDK 34, Google Maps SDK, Fused Location, OpenWeather |
| Tooling | Docker, nginx, GitHub Actions, JUnit 5, Testcontainers, R8 |

More detail in the [backend](docs/backend-block-diagram.md), [web app](docs/web-app-block-diagram.md), [Android app](docs/android-app-block-diagram.md), and [database](docs/database-block-diagram.md) diagrams.

## Getting started

### Run everything with Docker

Requires Docker Desktop.

```bash
cp .env.example .env       # set the passwords, the JWT secret, and your Google Maps key
docker compose up --build
```

| Service | Address |
| --- | --- |
| Dashboard | http://localhost:5173 |
| API | http://localhost:8080 (the Android emulator uses `10.0.2.2:8080`) |

With `DEMO_DATA_ENABLED=true` (the default in `.env.example`), the first start creates sample data:

| Account | Password | What it shows |
| --- | --- | --- |
| `admin@reserve.local` | `ADMIN_BOOTSTRAP_PASSWORD` from `.env` | Catalog, requests, assignments |
| `maya.levi@reserve.local` | `ReserveDemo2026!` | Mount Carmel and Hai-Bar Carmel, with five rangers |
| `daniel.cohen@reserve.local` | `ReserveDemo2026!` | Ein Gedi and Makhtesh Ramon, with three rangers |
| `noa.bendavid@reserve.local` | `ReserveDemo2026!` | No reserve yet, one pending request |

The Google Maps key needs the Maps JavaScript API enabled and should be restricted to `http://localhost:5173/*`.

### Run the Android app

```bash
cd mobile-app
cp gradle.properties.example gradle.properties   # add MAPS_API_KEY and OPEN_WEATHER_API_KEY
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Debug builds reach the backend at `http://10.0.2.2:8080`. Release builds only allow HTTPS and read the address from `RELEASE_BACKEND_API_BASE`.

### Local development without Docker for the apps

```bash
# database only
cd backend && docker compose up -d

# API on :8080 (choose an admin password of at least 12 characters)
ADMIN_BOOTSTRAP_PASSWORD=choose-a-password DEMO_DATA_ENABLED=true ./mvnw spring-boot:run

# dashboard on :5173 with hot reload
cd ../web-app && cp .env.example .env.local && npm install && npm run dev
```

On Windows, `run-system.cmd` starts the database, API, and dashboard in separate windows.

## Configuration

| Variable | Default | Purpose |
| --- | --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | local development database | PostgreSQL connection |
| `JWT_SECRET` | random per start | Token signing key, at least 32 bytes. Set it so sessions survive restarts. |
| `JWT_EXPIRATION_SECONDS` | `3600` (`28800` in Docker) | Session length |
| `ADMIN_BOOTSTRAP_PASSWORD` | none | First password for `admin@reserve.local`, applied once |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Comma-separated browser origins |
| `RATE_LIMIT_ENABLED` | `true` | Per-client limits on sign-in (10/min), sign-up (5/min), and reports (6/min) |
| `DEMO_DATA_ENABLED`, `DEMO_DATA_PASSWORD` | `false`, `ReserveDemo2026!` | Load sample data on first start |
| `TRAVELER_MEDIA_STORAGE_DIR` | `uploads/traveler-media` | Where report photos and videos are stored |
| `FORWARD_HEADERS_STRATEGY` | `none` (`framework` in Docker) | Read client addresses from a trusted proxy |

## API overview

| Method and path | Who | Purpose |
| --- | --- | --- |
| `POST /api/auth/login`, `POST /api/auth/signup`, `GET /api/auth/me` | Anyone / signed in | Sessions |
| `GET /api/public/feed` | Public | Reserves, published events, and POIs in one cacheable response |
| `POST /api/public/reports` | Public | Traveler report with attachments (multipart) |
| `GET /api/public/media/{name}` | Public | Report media, cached for a year |
| `GET /api/events?closedWithinDays=30` | Manager | Open events plus recently closed ones |
| `POST /api/events`, `PATCH /api/events/{id}` | Manager | Create an event, or correct its type, text, or location |
| `PATCH /api/events/{id}/status`, `/priority`, `/publish` | Manager | Event workflow |
| `PATCH /api/events/{id}/assignment` | Manager | Send a ranger of the same reserve, or remove them |
| `GET /api/events/{id}/history` | Manager | Audit trail of every change |
| `GET/POST /api/rangers`, `PUT/DELETE /api/rangers/{id}` | Manager | The rangers of the manager's reserves |
| `PATCH /api/rangers/{id}/status` | Manager | Mark a ranger available, busy, on a report, or off duty |
| `GET/POST/PUT/DELETE /api/reserves/{id}/pois` | Manager | Points of interest |
| `POST /api/reserve-requests`, `GET /api/reserve-requests/mine` | Manager | Request access to a reserve |
| `GET /api/admin/reserves`, `PATCH /api/admin/reserves/{id}/assignment` | Admin | Catalog and assignments |
| `GET /api/admin/reserve-requests`, `PATCH /api/admin/reserve-requests/{id}` | Admin | Review requests |
| `GET /actuator/health` | Public | Liveness and readiness |

Errors always use the same shape: `timestamp`, `status`, `error`, `message`, `path`, and `validationErrors` for invalid input.

## Testing and CI

```bash
cd backend && ./mvnw verify     # needs Docker for Testcontainers
cd web-app && npm run build
cd mobile-app && ./gradlew assembleDebug assembleRelease
```

Backend tests cover HTTP behavior (health, errors, rate limiting, ETag revalidation), feed filtering and privacy, the event workflow and its access rules, ranger management and every dispatch rule, POI rules, the reserve catalog, and the demo loader. The [CI workflow](.github/workflows/ci.yml) runs all of it, plus both Docker image builds, on every pull request.

## Project structure

```text
backend/        Spring Boot API, Flyway migrations, Dockerfile
web-app/        React dashboard, nginx config, Dockerfile
mobile-app/     Android traveler app
docs/           Architecture diagrams, user guide, and screenshots
docker-compose.yml   The whole stack: PostgreSQL, API, and dashboard
```

See the [system user guide](docs/system-user-guide.md) for a walkthrough of each role.
