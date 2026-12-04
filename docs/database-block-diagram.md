# Database Block Diagram

This document summarizes the persistence model at the table and relationship level.

Draw.io source: [database_block_diagram.drawio](./database_block_diagram.drawio)

Related docs:

- [Backend Block Diagram](./backend-block-diagram.md)
- [System Architecture Planning Document](./system-architecture-planning.md)

## Database Block Diagram

```mermaid
flowchart TB
    Users[users<br/>admins and managers]
    Reserves[reserves<br/>catalog metadata, area, manager]
    Rangers[rangers<br/>field team of a reserve, status]
    Events[events<br/>staff events and traveler reports]
    EventLogs[event_logs<br/>audit trail]
    EventMedia[event_media<br/>attachment metadata]
    Requests[reserve_creation_requests<br/>manager access requests]
    PoiTypes[reserve_poi_types<br/>per-reserve POI categories]
    Pois[reserve_pois<br/>traveler-facing map points]
    MediaFiles[(media volume<br/>traveler-media files)]

    Users -->|manager_user_id| Reserves
    Users -->|requested_by_user_id| Requests
    Users -->|performed_by_user_id optional| EventLogs

    Reserves -->|reserve_id| Rangers
    Reserves -->|reserve_id| Events
    Reserves -->|reserve_id| PoiTypes
    Reserves -->|reserve_id| Pois

    Rangers -->|assigned_ranger_id optional| Events
    PoiTypes -->|type_id| Pois
    Events -->|event_id| EventLogs
    Events -->|event_id| EventMedia
    EventMedia -->|media_url path| MediaFiles
```

## How To Read The Diagram

- `users` holds administrators and reserve managers, the people who sign in.
- `reserves` is the catalog table with area bounds, display metadata, and the current manager.
- `rangers` is the field team of each reserve. A ranger belongs to the reserve rather than to a manager, so the roster stays when the manager changes. Phone numbers are unique within a reserve, and `status` is one of `AVAILABLE`, `BUSY`, `ON_ASSIGNMENT`, or `OFF_DUTY`, with `status_updated_at`.
- `events` is the operational core. Staff-created events and traveler reports share the table, and each event can point to the ranger handling it.
- `event_logs` keeps the audit trail for creation, status, priority, visibility, detail, and ranger assignment changes.
- `event_media` stores attachment metadata, while the files live on a volume outside PostgreSQL.
- `reserve_creation_requests` supports the manager-to-admin access workflow.
- `reserve_poi_types` and `reserve_pois` hold the traveler-facing places of each reserve.

## Main Relationship Groups

### Identity and access

- One user can manage many reserves.
- One user can submit many access requests.
- An event log entry can record which user made the change.

### Reserve operations

- One reserve has many rangers, events, POI types, and POIs.
- An event can be assigned to one ranger of the same reserve. Deleting a ranger clears the link (`ON DELETE SET NULL`), and the history keeps their name.

### Event audit and media

- One event can have many log entries and many media rows.
- Each media row points to a file served by the backend.

## Notes

- The schema evolves through Flyway migrations in `backend/src/main/resources/db/migration`.
- Timestamps are stored as `TIMESTAMPTZ` in UTC.
- Bounding boxes live directly in `reserves` through the embedded `Area` fields.
- Partial indexes cover the hot paths: published open events for the traveler feed, and events that have an assigned ranger.
