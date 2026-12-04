# Web App Block Diagram

This document explains the React dashboard in the `web-app` module.

Draw.io source: [web_app_block_diagram.drawio](./web_app_block_diagram.drawio)

Related docs:

- [Backend Block Diagram](./backend-block-diagram.md)
- [System Architecture Planning Document](./system-architecture-planning.md)

## Block Diagram

```mermaid
flowchart TB
    Admin[Administrator]
    Manager[Reserve manager]

    App[App.jsx<br/>session, token expiry, role switch]
    Login[auth/LoginPage]
    AdminConsole[admin/AdminConsole<br/>catalog, requests, reserve detail]
    Workspace[manager/ManagerWorkspace<br/>overview, reserves, control center,<br/>rangers, requests, event drawer]

    Hooks[Data hooks<br/>useManagerData - events, requests,<br/>and rangers with 30 s live refresh<br/>useReservePois - per open reserve<br/>usePolling / useDebouncedValue]
    UI[components/<br/>AppShell, ui primitives, Drawer,<br/>Toasts, Icon, GoogleReserveMap]
    Api[api/<br/>axios client + endpoint functions]

    Backend[Spring Boot API]
    Maps[Google Maps JavaScript API]

    Admin --> App
    Manager --> App
    App --> Login
    App --> AdminConsole
    App --> Workspace

    AdminConsole --> UI
    Workspace --> UI
    Workspace --> Hooks
    AdminConsole --> Api
    Hooks --> Api

    Api --> Backend
    UI --> Maps
```

## How To Read The Diagram

- `App.jsx` only manages the session: it keeps the token, signs out when the token expires or the API answers 401, loads the profile, and shows the admin console or the manager workspace.
- `api/client.js` is the single integration point with the backend. It adds the token, applies a timeout, and turns any failure into a readable message. `api/endpoints.js` groups the calls by area.
- Each console owns its data. The manager workspace loads reserves, events, and requests once, refreshes events and requests every 30 seconds while the tab is visible, and updates items in place after each change.
- POIs and POI types load only for the reserve that is open in the control center.
- `components/` holds the design system (`styles.css` tokens plus shared components), so pages stay focused on their own logic.

## Main Flows

### Sign in and role selection

1. `LoginPage` posts to `/api/auth/login` or `/api/auth/signup` and stores the returned token.
2. `App.jsx` calls `/api/auth/me` and routes administrators to `AdminConsole` and managers to `ManagerWorkspace`.

### Manager control center

1. The map shows the reserve boundary, events, and places, with layer and filter controls.
2. Choosing **+ Event** or **+ Place** and clicking inside the boundary opens a short form at that point.
3. Clicking an event opens the drawer, which changes status, priority, and visibility, assigns a ranger from the same reserve, edits the text, shows attachments, and lists the change history.

### Manager rangers

1. The Rangers page shows the rangers of the manager's reserves with counts per status, filters, and tap-to-call phone numbers.
2. Statuses change in place, and each ranger's open events link straight to the event drawer.
3. After any event change the workspace reloads the rangers, since closing or reassigning an event can make a ranger available again.

### Administrator

- The catalog filters reserves on the server (search is debounced) and shows a table or a map.
- Access requests are approved by picking a reserve, which assigns it to the requesting manager.

## Deployment

In Docker, nginx serves the built files and proxies `/api` to the backend, so the dashboard and API share one origin. In development, Vite serves the app on port 5173 and `VITE_API_BASE_URL` points to the backend.
