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
    Mobile[Android traveler app<br/>public traffic]

    Edge[Request filters<br/>CORS<br/>RateLimitFilter<br/>JwtAuthenticationFilter<br/>ShallowEtagHeaderFilter on /api/public]

    StaffApi[Authenticated controllers<br/>AuthController<br/>AdminController<br/>ReserveController<br/>ReservePoiController<br/>EventController<br/>RangerController<br/>ReserveCreationRequestController]

    PublicApi[Public traveler controller<br/>PublicTravelerController]

    Services[Business services<br/>AuthService / AdminService<br/>ReserveService / ReservePoiService<br/>EventService / RangerService<br/>TravelerFeedService<br/>ReserveCreationRequestService]

    Support[Support<br/>EventMapper / ReserveMapper<br/>GlobalExceptionHandler<br/>CurrentUserService]

    Repositories[Spring Data repositories]

    Media[(Traveler media volume)]
    Startup[Startup runners<br/>ReserveCatalogSeeder<br/>AdminPasswordInitializer<br/>DemoDataSeeder - optional]
    Db[(PostgreSQL<br/>Flyway migrations)]

    Web --> Edge
    Mobile --> Edge
    Edge --> StaffApi
    Edge --> PublicApi

    StaffApi --> Services
    PublicApi --> Services
    PublicApi --> Media

    Services --> Support
    Services --> Repositories
    Services --> Media

    Repositories --> Db
    Startup --> Db
```

## How To Read The Diagram

- Every request passes the filter chain first. Sign-in, sign-up, and report submission are rate limited per client. Staff requests carry a JWT. Public read endpoints get an ETag, so unchanged responses come back as `304 Not Modified`.
- Controllers stay thin and delegate business rules to services.
- Services enforce role and reserve-ownership checks, keep coordinates inside the reserve boundary, record an audit entry for every event change, and map entities to DTOs.
- Repositories use entity graphs and grouped queries, so lists load in a fixed number of queries instead of one per row.
- Traveler photos and videos are stored on a volume, not in the database.
- On startup the reserve catalog is seeded from `israeli-nature-reserves.json`, the admin password can be set from `ADMIN_BOOTSTRAP_PASSWORD`, and sample data can be loaded with `DEMO_DATA_ENABLED=true`.

## Main Request Paths

### Staff

1. The dashboard signs in through `/api/auth/login` and sends the JWT on every request.
2. `JwtAuthenticationFilter` turns the token into a `UserPrincipal`.
3. Services use `CurrentUserService` to check the role and that the manager owns the reserve.
4. Event changes (`/api/events/{id}`, `/status`, `/priority`, `/publish`, `/assignment`) are written to `event_logs`, which `/api/events/{id}/history` returns.

### Rangers

1. `/api/rangers` lists, adds, edits, removes, and changes the status of the rangers in the manager's reserves. `RangerService` checks reserve ownership on every call and loads the open events of all listed rangers in one query.
2. `PATCH /api/events/{id}/assignment` sends a ranger from the same reserve to an event. `EventService` keeps availability in step with the work: assigning sets the ranger to `ON_ASSIGNMENT` and an open event to `IN_PROGRESS`. Closing, reassigning, or deleting the event releases the ranger when they have no other open events. Reopening puts them back on it.
3. Off-duty rangers and closed events cannot be assigned, and a ranger with open events cannot be removed.

### Traveler

1. The app polls `GET /api/public/feed` with `If-None-Match`. The response holds active reserves, published open events, and POIs, built with three queries.
2. When nothing changed, the ETag filter answers `304` with an empty body.
3. Reports go to `POST /api/public/reports` as multipart form data. Attachments are type-checked, stored under random names, and served from `/api/public/media/{name}` with a one-year cache.
4. Public payloads use `PublicEventDto`, which leaves out reporter names and staff assignments.

## Error Handling

`GlobalExceptionHandler` returns the same JSON shape for every failure (`timestamp`, `status`, `error`, `message`, `path`, and `validationErrors` when relevant): 400 for bad input, 401 and 403 for access, 404, 409 for conflicts, 413 for oversized uploads, 429 from the rate limiter, and 500 for unexpected errors, which are logged on the server only.
