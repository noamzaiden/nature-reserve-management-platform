# Database Block Diagram

This document summarizes the persistence model at the table and relationship level.

Draw.io source: [database_block_diagram.drawio](./database_block_diagram.drawio)

Related docs:

- [Backend Block Diagram](./backend-block-diagram.md)
- [System Architecture Planning Document](./system-architecture-planning.md)

## Database Block Diagram

```mermaid
flowchart TB
    Users[users<br/>admins, managers, ranger accounts]
    Reserves[reserves<br/>catalog metadata, area, manager]
    Rangers[rangers<br/>field team of a reserve, status, presence]
    StatusLog[ranger_status_log<br/>every status change]
    Assignments[event_assignments<br/>offers and their outcome]
    Notifications[notifications<br/>inbox per user]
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
    Users -->|user_id optional| Rangers
    Users -->|recipient_user_id| Notifications

    Reserves -->|reserve_id| Rangers
    Reserves -->|reserve_id| Events
    Reserves -->|reserve_id| PoiTypes
    Reserves -->|reserve_id| Pois

    Rangers -->|ranger_id| Assignments
    Rangers -->|ranger_id| StatusLog
    Events -->|event_id| Assignments
    Assignments -->|current_assignment_id optional| Events
    Assignments -->|assignment_id optional| Notifications
    PoiTypes -->|type_id| Pois
    Events -->|event_id| EventLogs
    Events -->|event_id| EventMedia
    EventMedia -->|media_url path| MediaFiles
```

## How To Read The Diagram

- `users` holds everyone who signs in: administrators, reserve managers, and rangers with app access. `enabled` pauses an account, and `token_version` is placed in every token so that bumping it signs the user out everywhere.
- `reserves` is the catalog table with area bounds, display metadata, and the current manager.
- `rangers` is the field team of each reserve. A ranger belongs to the reserve rather than to a manager, so the roster stays when the manager changes. Phone numbers are unique within a reserve, and `status` is one of `AVAILABLE`, `BUSY`, `ON_ASSIGNMENT`, or `OFF_DUTY`, with `status_updated_at` and `status_changed_by` (ranger, manager, or system). `user_id` links the optional app account, and `last_seen_at` records when the app was last in touch.
- `ranger_status_log` keeps every status change (from, to, whether the ranger, a manager, or the system made it, and when), as the base for shift and attendance reports.
- `event_assignments` holds each time a ranger was sent to an event: status (`PENDING`, `ACCEPTED`, `COMPLETED`, `DECLINED`, `RELEASED`, `CANCELLED`, `EXPIRED`), the manager's instructions, the ranger's reason or closing note, and the offer, answer, and finish times. A partial unique index allows one open assignment per event.
- `notifications` is each user's inbox, linked to the event and assignment it is about.
- `events` is the operational core. Staff-created events and traveler reports share the table. `current_assignment_id` points to the assignment in force, and `tracking_token` lets a traveler follow their own report.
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
- An event has many assignments over time and at most one open one. Each assignment belongs to a ranger of the same reserve.
- A ranger can have one user account. Removing the account keeps the ranger, and `event_logs.performed_by_name` keeps the names in the history.

### Event audit and media

- One event can have many log entries and many media rows.
- Each media row points to a file served by the backend.

## Notes

- The schema evolves through Flyway migrations in `backend/src/main/resources/db/migration`.
- Timestamps are stored as `TIMESTAMPTZ` in UTC.
- Bounding boxes live directly in `reserves` through the embedded `Area` fields.
- Partial indexes cover the hot paths: published open and recently closed events for the traveler feed, waiting offers for the expiry job, unread notifications, and tracking tokens.
