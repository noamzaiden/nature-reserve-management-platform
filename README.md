# Nature Reserve Management System

[![CI](https://github.com/noamzaiden/nature-reserve-management-platform/actions/workflows/ci.yml/badge.svg)](https://github.com/noamzaiden/nature-reserve-management-platform/actions/workflows/ci.yml)

A full-stack platform for running Israeli nature reserves and keeping hikers safe. Reserve managers track hazards on a live map, send their field rangers to deal with them, and decide what the public sees. Rangers sign in to the same Android app the public uses, mark when they are available, and accept, decline, or finish the reports they are sent. Travelers get nearby alerts on their phone, even without signal, report new problems with a photo and an exact location, and see their reports get handled. An administrator assigns reserves to managers.

![Manager control center](docs/images/web-manager-map.png)

## Contents

- [What it does](#what-it-does)
- [Engineering highlights](#engineering-highlights)
- [Screenshots](#screenshots)
- [Ranger app and dispatch](#ranger-app-and-dispatch)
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
- Every alert shows whether it is not handled yet, being handled, or handled, and the reports you sent are followed under **Your reports**, without an account
- Keeps working offline with the last saved data, which matters inside reserves

**Rangers (same Android app, after signing in)**
- Sign in with the account the reserve manager created; there is no public sign-up
- A status pill and a **Duty** tab show what the manager sees: available, not available, on a report, or off shift
- Start and end the shift, and switch availability with one tap
- Get a phone notification when a report is sent, then accept it or decline with a reason
- See the manager's instructions, open the report on the map, navigate to it, mark it handled with a note, or hand it back with a reason

**Reserve managers (web)**
- Overview of every assigned reserve, with key numbers and the events that need attention first
- Control center: reserve map with filters, and events or places created by clicking the map
- Event drawer: send a ranger, change status and priority, publish to travelers, tidy up a traveler's wording, view photos, and see the full change history
- Rangers: keep the field team of each reserve with contact details and availability, call them with one tap, and see who handles which report and whether each ranger's app is in touch
- App access: create a ranger's sign-in, reset the password, or pause or remove access; the last three sign the ranger out at once
- Send a ranger: only rangers who are available and on shift can be chosen. The event shows the offer waiting, then who is on it and their closing note. Answers arrive in the bell and as pop-ups.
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
| **Assignment lifecycle** | An assignment is its own entity with a state machine (offered, accepted, completed, declined, released, cancelled, expired), not a column on the event. One service owns every transition and keeps the event, the ranger's status, and the audit history in step. A partial unique index allows only one open assignment per event, and unanswered offers expire on a schedule. |
| **Events and notifications** | Each transition publishes a domain event. A listener writes the inbox entry for the side that did not act, and a push gateway interface is called after commit, so adding Firebase, SMS, or email is a new class, not a change to the logic. |
| **Revocable sessions** | Tokens carry a version number. Resetting a ranger's password or pausing access bumps it, so the old token stops working at once, which makes a 14-day ranger session safe. Role rules split the API: `/api/ranger/**` for rangers, staff APIs for managers and admins. |
| **Ranger presence** | The app's sync records when the ranger was last in touch, written at most once a minute. The dashboard warns when a ranger on shift goes quiet for 30 minutes. Every status change goes to a status log, ready for shift reports. |
| **Security** | JWT with secret length checks, BCrypt, per-client rate limits on sign-in, sign-up, and reports, timing-safe sign-in, reserve ownership checks in every service, public payloads without reporter or ranger details, report tracking by unguessable token, and HTTPS-only release builds. |
| **Reliability** | One JSON error format for every failure, timestamps stored in UTC (`TIMESTAMPTZ`), request timeouts, report photos compressed and streamed in chunks, and an audit trail for every event change. |
| **Operations** | Docker Compose for the whole stack, nginx with a same-origin API proxy and caching headers, health and readiness probes, a non-root container, Flyway migrations, and an optional demo data loader. |
| **Quality** | Backend tests run against a throwaway PostgreSQL through Testcontainers, including HTTP tests of the ranger API. ESLint guards the dashboard. On every pull request, CI tests and builds the backend, lints and builds the dashboard, builds the Android app, then starts the whole packaged system and checks it end to end. |

## Screenshots

### Web dashboard

| Manager overview | Rangers |
| --- | --- |
| ![Manager overview](docs/images/web-manager-overview.png) | ![Rangers](docs/images/web-manager-rangers.png) |

| Waiting for the ranger to answer | The ranger accepted |
| --- | --- |
| ![Event with an offer waiting](docs/images/web-manager-offer.png) | ![Event with its ranger](docs/images/web-manager-event.png) |

| Places | |
| --- | --- |
| ![Places](docs/images/web-manager-places.png) | |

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

| Your reports | Handled in the last day | Ranger sign-in | |
| --- | --- | --- | --- |
| <img src="docs/images/mobile-your-reports.png" width="190" alt="The traveler's own reports with their status"> | <img src="docs/images/mobile-handled.png" width="190" alt="Alerts handled in the last day"> | <img src="docs/images/mobile-ranger-sign-in.png" width="190" alt="Ranger sign-in"> | |

| Ranger: a new report | Ranger: on the report |
| --- | --- |
| <img src="docs/images/mobile-duty-offer.png" width="190" alt="Duty tab with an offer to accept or decline"> | <img src="docs/images/mobile-duty-task.png" width="190" alt="Duty tab while handling a report"> |

All screenshots use the built-in demo data.

## Ranger app and dispatch

Rangers stay a field-team entity of their reserve. App access is an optional user account with the `RANGER` role linked to that entity, which the reserve manager creates, so a ranger without a smartphone is still managed by phone, and travelers can get accounts later through the same mechanism.

**Assignment states**

```mermaid
stateDiagram-v2
    direction LR
    [*] --> Pending: manager sends a ranger with the app
    [*] --> Accepted: manager sends a ranger without the app
    Pending --> Accepted: ranger accepts
    Pending --> Declined: ranger declines with a reason
    Pending --> Expired: no answer in 10 minutes
    Pending --> Cancelled: manager withdraws or sends someone else
    Accepted --> Completed: ranger marks it handled, or manager closes the event
    Accepted --> Released: ranger hands it back with a reason
    Accepted --> Cancelled: manager takes the ranger off
    Declined --> [*]
    Expired --> [*]
    Cancelled --> [*]
    Completed --> [*]
    Released --> [*]
```

**Rules**

| Rule | Why |
| --- | --- |
| Only a ranger who is available and on shift can be sent, one open offer or report at a time | The manager never sends someone who cannot go |
| Signing in starts the shift; the ranger is available unless they still hold an accepted report | Matches how a shift begins, and keeps work in progress visible |
| "On a report" is set only by accepting, never by hand | The status always matches the actual work |
| Becoming not available or ending the shift declines a waiting offer; ending the shift is blocked while holding a report | A report is never left with someone who left |
| Every transition writes the event history, the ranger's status log, and an inbox entry for the other side | The manager and the ranger always see the same story |
| Travelers see only "not handled yet", "being handled", or "handled" | No ranger names, phones, or locations ever reach the public API |

**Sync and notifications.** The app reads `GET /api/ranger/me` with an ETag every 15 seconds while open, and every minute in the background while on shift, so an unchanged state costs an empty `304`. New inbox entries become phone notifications: offers on a high-importance channel, other updates on a quiet one. The dashboard picks up answers on its 30-second refresh.

**Extension points**

| Future need | Where it plugs in |
| --- | --- |
| Instant push to a closed app | Implement `PushGateway` with Firebase Cloud Messaging and register device tokens; it is already called after each commit |
| SMS or email for rangers without the app | Another listener for `AssignmentChangedEvent` |
| Teams of rangers on one event | `event_assignments` already keeps many rows per event; relax the one-open-assignment index and show a list instead of the single current assignment |
| Shift and response-time reports | Query `ranger_status_log` and the assignment timestamps |
| Live ranger locations | Add a location field to the app's sync and a column next to `last_seen_at` |
| Traveler accounts | A `TRAVELER` role on the same users table and token mechanism |

## Architecture

```mermaid
flowchart LR
    Traveler([Traveler<br/>Android app])
    Ranger([Ranger<br/>same app, signed in])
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
    Traveler -- "feed with ETag, reports, report status" --> Api
    Ranger -- "JWT: shift, availability, assignments, inbox" --> Api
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
| Android app | Java, Android SDK 34, Google Maps SDK, Fused Location, OpenWeather, Android notifications |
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
| API | http://localhost:8080 |

With `DEMO_DATA_ENABLED=true` (the default in `.env.example`), the first start creates sample data:

| Account | Password | What it shows |
| --- | --- | --- |
| `admin@reserve.local` | `ADMIN_BOOTSTRAP_PASSWORD` from `.env` | Catalog, requests, assignments |
| `maya.levi@reserve.local` | `ReserveDemo2026!` | Mount Carmel and Hai-Bar Carmel, with five rangers |
| `daniel.cohen@reserve.local` | `ReserveDemo2026!` | Ein Gedi and Makhtesh Ramon, with three rangers |
| `noa.bendavid@reserve.local` | `ReserveDemo2026!` | No reserve yet, one pending request |

Demo rangers sign in to the Android app (shield button on the **Today** screen) with the same password:

| Ranger | Reserve |
| --- | --- |
| `dana.peretz@reserve.local`, `yossi.mizrahi@reserve.local` | Mount Carmel (manager: Maya Levi) |
| `shira.katz@reserve.local` | Hai-Bar Carmel (manager: Maya Levi) |
| `eitan.golan@reserve.local` | Ein Gedi (manager: Daniel Cohen) |

To see the whole loop, sign in to the app as Dana, then send her a report from Maya's dashboard.

The Google Maps key needs the Maps JavaScript API enabled and should be restricted to `http://localhost:5173/*`.

### Run the Android app

Requires Android Studio Koala or newer. Start the system with Docker first, because the app gets its data from the API.

1. Copy `mobile-app/gradle.properties.example` to `mobile-app/gradle.properties` and add your `MAPS_API_KEY` and `OPEN_WEATHER_API_KEY`.
2. In Android Studio, choose **File > Open**, select the `mobile-app` folder, and wait for the Gradle sync to finish.
3. If the **Device Manager** has no virtual device, create one with an Android 14 (API 34) image that includes Google APIs.
4. Select the device in the toolbar and press **Run**. Android Studio starts the emulator, installs the app, and opens it.

The app reaches the API at `http://10.0.2.2:8080`, which is how the emulator sees `localhost` on your computer. The emulator starts in California; to see the app inside a reserve, set a location in Israel under the emulator's **Extended Controls > Location**. Release builds only allow HTTPS and read the address from `RELEASE_BACKEND_API_BASE`.

### Local development

Run the API and dashboard from source, against the same database and `.env` as the Docker setup:

```bash
# 1. database only, from the repository root
docker compose up -d db

# 2. API on :8080; the dev profile reads ../.env, so no settings are typed
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# 3. in a second terminal: dashboard on :5173 with hot reload
cd web-app
cp .env.example .env.local   # then add the Google Maps key
npm install
npm run dev
```

If the whole Docker stack is running, stop its API and dashboard first with `docker compose stop backend web`.

## Configuration

| Variable | Default | Purpose |
| --- | --- | --- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | the compose database on `localhost:DB_PORT`, user `reserve`, password `POSTGRES_PASSWORD` | PostgreSQL connection. Docker sets them for the API container. |
| `JWT_SECRET` | random per start | Token signing key, at least 32 bytes. Set it so sessions survive restarts. |
| `JWT_EXPIRATION_SECONDS` | `3600` (`28800` in Docker) | Staff session length |
| `JWT_RANGER_EXPIRATION_SECONDS` | `1209600` (14 days) | Ranger session length in the app; revoked at once by a password reset or paused access |
| `ASSIGNMENT_OFFER_TIMEOUT_MINUTES` | `10` | How long a ranger has to answer an offer before it expires |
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
| `GET /api/public/feed` | Public | Reserves, published events, events handled in the last day, and POIs in one cacheable response |
| `POST /api/public/reports` | Public | Traveler report with attachments (multipart); returns a receipt with a tracking token |
| `POST /api/public/reports/status` | Public | Status of the caller's own reports, by id and tracking token |
| `GET /api/public/media/{name}` | Public | Report media, cached for a year |
| `GET /api/events?closedWithinDays=30` | Manager | Open events plus recently closed ones |
| `POST /api/events`, `PATCH /api/events/{id}` | Manager | Create an event, or correct its type, text, or location |
| `PATCH /api/events/{id}/status`, `/priority`, `/publish` | Manager | Event workflow |
| `PATCH /api/events/{id}/assignment` | Manager | Send an available ranger of the same reserve with instructions, replace them, or withdraw |
| `GET /api/events/{id}/history` | Manager | Audit trail of every change |
| `GET/POST /api/rangers`, `PUT/DELETE /api/rangers/{id}` | Manager | The rangers of the manager's reserves |
| `PATCH /api/rangers/{id}/status` | Manager | Set the status of a ranger without the app, or end a forgotten shift |
| `PUT /api/rangers/{id}/account`, `PATCH .../account?enabled=`, `DELETE .../account` | Manager | Create or reset a ranger's app sign-in, pause it, or remove it |
| `GET /api/ranger/me` | Ranger | Own status, waiting offer, current report, and unread count, with ETag |
| `POST /api/ranger/me/shift/start`, `/shift/end`, `PUT /api/ranger/me/availability` | Ranger | Shift and availability |
| `POST /api/ranger/assignments/{id}/accept`, `/decline`, `/complete`, `/release` | Ranger | Answer and finish assignments (decline and release need a reason) |
| `GET /api/ranger/assignments` | Ranger | The ranger's recent assignments |
| `GET /api/notifications`, `POST /api/notifications/read` | Manager or ranger | Own inbox |
| `GET/POST/PUT/DELETE /api/reserves/{id}/pois` | Manager | Points of interest |
| `POST /api/reserve-requests`, `GET /api/reserve-requests/mine` | Manager | Request access to a reserve |
| `GET /api/admin/reserves`, `PATCH /api/admin/reserves/{id}/assignment` | Admin | Catalog and assignments |
| `GET /api/admin/reserve-requests`, `PATCH /api/admin/reserve-requests/{id}` | Admin | Review requests |
| `GET /actuator/health` | Public | Liveness and readiness |

Errors always use the same shape: `timestamp`, `status`, `error`, `message`, `path`, and `validationErrors` for invalid input.

## Testing and CI

```bash
cd backend && ./mvnw verify     # needs Docker for Testcontainers
cd web-app && npm run lint && npm run build
bash .github/scripts/smoke-test.sh   # after docker compose up, from the repository root
```

The Android app has no automated tests. Android Studio builds it on every **Run**, and CI checks that it builds.

Backend tests cover HTTP behavior (health, errors, rate limiting, ETag revalidation), feed filtering and privacy, the event workflow and its access rules, ranger management, every assignment transition and its guards, ranger accounts and token revocation, the ranger API over HTTP, notifications, traveler report tracking, POI rules, the reserve catalog, and the demo loader. The [CI workflow](.github/workflows/ci.yml) runs all of it on every pull request. It also builds both Docker images, starts the whole system from `.env.example`, and runs the [smoke test](.github/scripts/smoke-test.sh): the API is ready, the dashboard loads, and the admin can sign in through the dashboard and load the reserve catalog.

## Project structure

```text
backend/        Spring Boot API, Flyway migrations, Dockerfile
web-app/        React dashboard, nginx config, Dockerfile
mobile-app/     Android app for travelers and signed-in rangers
docs/           Architecture diagrams, user guide, and screenshots
docker-compose.yml   The whole stack: PostgreSQL, API, and dashboard
```

See the [system user guide](docs/system-user-guide.md) for a walkthrough of each role.
