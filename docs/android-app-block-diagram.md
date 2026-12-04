# Android App Block Diagram

This document shows the mobile app architecture at two levels:

- a high-level structural block diagram
- a workflow diagram that follows the main runtime path

Draw.io source:

- [traveler_app_block_diagram.drawio](./traveler_app_block_diagram.drawio)

Related docs:

- [Mobile App Architecture and Planning Document](./mobile-app-planning.md)
- [Mobile App UML Class Diagram](./mobile-app-uml-class-diagram.md)

## High-Level Block Diagram

```mermaid
flowchart TB
    Traveler[Traveler]
    MainScreen[MainActivity + activity_main.xml]
    Controllers[Controllers and workflow helpers<br/>MapController<br/>MapToggleUiController<br/>LocationController<br/>ReserveStateResolver<br/>WeatherUiController<br/>HomeScreenController<br/>EventReportUiController<br/>ReportMediaController<br/>ReportSubmissionController]
    ApiClients[Integration and storage<br/>ApiHttp / ReserveApiClient<br/>TravelerFeedStore - disk cache<br/>ReportApiClient / ReportImageCompressor<br/>WeatherApiClient]
    Models[Models<br/>TravelerFeed / Reserve / AreaBounds / Event / Poi<br/>ReserveState / TravelerReportData<br/>WeatherCurrent / WeatherHourlyForecast]
    Resources[Resources and config<br/>strings / dimens / drawables / raw map styles<br/>AndroidManifest / BuildConfig / FileProvider paths]
    External[Android and external services<br/>Google Maps SDK / Fused Location Provider<br/>FileProvider / Backend public API / OpenWeather]

    Traveler --> MainScreen
    MainScreen --> Controllers
    MainScreen --> ApiClients
    MainScreen --> Resources
    Controllers --> Models
    Controllers --> ApiClients
    Controllers --> External
    ApiClients --> Models
    ApiClients --> External
```

## How To Read The High-Level Diagram

- `MainActivity + activity_main.xml` is the visible screen and the main coordination point.
- Controllers sit one step below the activity and own feature-specific logic.
- API clients sit at the integration boundary and fetch or send data.
- Models are the data that flows between API clients, controllers, and the activity.
- Resources and config define how the app looks and what endpoints and keys it uses.
- Android and external services sit outside the app and are called through the controllers or API clients.

## Runtime Workflow In Text

The normal runtime path is:

1. Android launches `MainActivity`.
2. `MainActivity` binds the layout, builds controllers and API clients, and asks `TravelerFeedStore` for the feed saved on disk, so the screens fill in right away.
3. In `onStart`, the store syncs with `GET /api/public/feed`, sending the last ETag. An unchanged feed comes back as an empty `304`.
4. The map fragment returns a `GoogleMap` through `onMapReady(...)`, and `LocationController` begins GPS tracking.
5. `ReserveStateResolver` works out whether the traveler is inside a reserve.
6. `HomeScreenController` and `MapController` render alerts, places, and the reserve boundary.
7. `WeatherUiController` loads weather for the traveler's location.
8. `ReportMediaController`, `ReportSubmissionController`, and `ReportApiClient` build a report. Photos are compressed by `ReportImageCompressor`, and the upload is streamed.
9. While the app is in the foreground it syncs every 30 seconds. After a failure it retries after 5, 10, 20, 40, then 60 seconds. In `onStop` syncing pauses.

## Workflow Diagram

```mermaid
flowchart TB
    A[App launch] --> B[MainActivity.onCreate]
    B --> C[Bind views and build controllers]
    B --> D[TravelerFeedStore.loadCached]
    D --> E[Show saved feed]
    B --> F[Request map async]

    G[onStart] --> H[TravelerFeedStore.sync with If-None-Match]
    H -->|200| I[Save feed to disk and apply it]
    H -->|304| J[Keep current data]
    H -->|error| K[Show offline banner and back off]
    I --> L[Schedule next sync in 30 s]
    J --> L
    K --> M[Retry in 5 to 60 s]
    L --> H
    M --> H

    F --> N[onMapReady]
    N --> O[Start location tracking]
    O --> P[ReserveStateResolver.resolve]
    I --> P
    P --> Q[Refresh home, alerts, map, and weather]

    R[Traveler submits a report] --> S[ReportSubmissionController]
    S --> T[Compress photos and stream the upload]
    T --> U[Reset the form and sync now]
    U --> H

    V[onStop] --> W[Pause syncing]
```

## Workflow Notes

- Reserve loading and map readiness happen independently and meet later at UI refresh time.
- Location updates are important because they drive:
  - reserve state
  - report location label
  - optional weather refresh
  - camera recenter behavior
- One feed request replaces the earlier per-reserve requests for events and POIs.
- The saved feed means the app still shows alerts and places without signal, which is common inside reserves.
- Report submission triggers an immediate sync.

## Why The Draw.io File Matters

The Mermaid diagrams in this document are easy to read in markdown. The Draw.io file is better when you want to:

- open and edit the diagram visually
- export PNG or PDF versions
- rearrange architecture blocks for a presentation
- add team-specific annotations later
