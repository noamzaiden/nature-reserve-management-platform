# Backend Block Diagram

This document explains the Spring Boot backend at a component level.

Draw.io source: [backend_block_diagram.drawio](./backend_block_diagram.drawio)

Related docs:

- [Database Block Diagram](./database-block-diagram.md)
- [System Architecture Planning Document](./system-architecture-planning.md)

## Block Diagram

```mermaid
flowchart TB
    Web[Web dashboard<br/>admin and manager traffic]
    Mobile[Android app<br/>public traffic, and signed-in rangers]

    Edge[Request filters<br/>CORS<br/>RateLimitFilter<br/>JwtAuthenticationFilter<br/>ShallowEtagHeaderFilter on /api/public]

    StaffApi[Authenticated controllers<br/>AuthController<br/>AdminController<br/>ReserveController<br/>ReservePoiController<br/>EventController<br/>RangerController<br/>ReserveCreationRequestController<br/>NotificationController]

    RangerApi[Ranger app controller<br/>RangerAppController - /api/ranger/**]

    PublicApi[Public traveler controller<br/>PublicTravelerController]

    Services[Business services<br/>AuthService / AdminService<br/>ReserveService / ReservePoiService<br/>EventService / RangerService<br/>AssignmentService / RangerStatusService<br/>RangerAppService / NotificationService<br/>TravelerFeedService<br/>ReserveCreationRequestService]

    Events[Domain events<br/>AssignmentChangedEvent<br/>AssignmentNotificationListener<br/>PushGateway - logging today, FCM later]

    Scheduler[Scheduled jobs<br/>expire unanswered offers]

    Support[Support<br/>EventMapper / ReserveMapper<br/>GlobalExceptionHandler<br/>CurrentUserService]

    Repositories[Spring Data repositories]

    Media[(Traveler media volume)]
    Startup[Startup runners<br/>ReserveCatalogSeeder<br/>AdminPasswordInitializer<br/>DemoDataSeeder - optional]
    Db[(PostgreSQL<br/>Flyway migrations)]

    Web --> Edge
    Mobile --> Edge
    Edge --> StaffApi
    Edge --> RangerApi
    Edge --> PublicApi

    StaffApi --> Services
    RangerApi --> Services
    PublicApi --> Services
    Services --> Events
    Scheduler --> Services
    PublicApi --> Media

    Services --> Support
    Services --> Repositories
    Services --> Media

    Repositories --> Db
    Startup --> Db
```

## How To Read The Diagram

- Every request passes the filter chain first. Sign-in, sign-up, and report submission are rate limited per client. Staff and ranger requests carry a JWT with the user's role and token version. Public read endpoints and `/api/ranger/me` get an ETag, so unchanged responses come back as `304 Not Modified`.
- URL rules split the roles: `/api/ranger/**` is for rangers, `/api/admin/**` for the admin, and the staff APIs for admins and managers. Services check ownership on top of that.
- Controllers stay thin and delegate business rules to services.
- Services enforce role and reserve-ownership checks, keep coordinates inside the reserve boundary, record an audit entry for every event change, and map entities to DTOs.
- Repositories use entity graphs and grouped queries, so lists load in a fixed number of queries instead of one per row.
- Traveler photos and videos are stored on a volume, not in the database.
- On startup the reserve catalog is seeded from `israeli-nature-reserves.json`, the admin password can be set from `ADMIN_BOOTSTRAP_PASSWORD`, and sample data can be loaded with `DEMO_DATA_ENABLED=true`.

## Main Request Paths

### Staff

1. The dashboard signs in through `/api/auth/login` and sends the JWT on every request.
2. `JwtAuthenticationFilter` turns the token into a `UserPrincipal`.
3. Services use `CurrentUserService` to check the role and that the manager owns the reserve. It also rejects a disabled account or a token whose version is older than the user's, which is how a password reset or paused access ends a session at once.
4. Event changes (`/api/events/{id}`, `/status`, `/priority`, `/publish`, `/assignment`) are written to `event_logs`, which `/api/events/{id}/history` returns.

### Rangers

1. `/api/rangers` lists, adds, edits, removes, and changes the status of the rangers in the manager's reserves. `RangerService` checks reserve ownership on every call and loads the open assignments of all listed rangers in one query. `/api/rangers/{id}/account` creates, resets, pauses, or removes a ranger's app sign-in.
2. `PATCH /api/events/{id}/assignment` hands the event to `AssignmentService`. It only accepts a ranger of the same reserve who is available, on shift, and free of other open work. A ranger with the app gets a `PENDING` offer; a ranger without it is `ACCEPTED` at once.
3. The ranger answers through `/api/ranger/assignments/{id}/accept`, `/decline`, `/complete`, or `/release`. Each transition updates the assignment, the event status, and the ranger's status in one transaction, writes `event_logs` and `ranger_status_log`, and publishes an `AssignmentChangedEvent`.
4. `AssignmentNotificationListener` writes an inbox entry for the side that did not act. After the commit, `PushGateway` is called; today it only logs, and a Firebase implementation can replace it without touching the services.
5. A scheduled job expires offers that were not answered in time (`ASSIGNMENT_OFFER_TIMEOUT_MINUTES`) and tells both sides.
6. Every request to `/api/ranger/**` records `last_seen_at`, written at most once a minute, which the dashboard shows as presence.

### Traveler

1. The app polls `GET /api/public/feed` with `If-None-Match`. The response holds active reserves, published open events, published events closed in the last day, and POIs.
2. When nothing changed, the ETag filter answers `304` with an empty body.
3. Reports go to `POST /api/public/reports` as multipart form data. Attachments are type-checked, stored under random names, and served from `/api/public/media/{name}` with a one-year cache.
4. A report returns a receipt with a random tracking token. `POST /api/public/reports/status` returns the status of reports whose id and token match, and nothing else.
5. Public payloads use `PublicEventDto` and `TravelerReportStatusDto`, which leave out reporter names and anything about rangers.

## Error Handling

`GlobalExceptionHandler` returns the same JSON shape for every failure (`timestamp`, `status`, `error`, `message`, `path`, and `validationErrors` when relevant): 400 for bad input, 401 and 403 for access, 404, 409 for conflicts, 413 for oversized uploads, 429 from the rate limiter, and 500 for unexpected errors, which are logged on the server only.
