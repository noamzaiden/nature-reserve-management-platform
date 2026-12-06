# System User Guide

This guide explains how to run and use the full Reserve Management System as a local development or demo environment.

The system includes:

- a Spring Boot backend
- a React web dashboard for administrators and reserve managers
- an Android app for travelers, which rangers also sign in to

## Who Uses The System

### Administrator

Uses the web dashboard to:

- review the reserve catalog
- review reserve requests
- assign or unassign managers to reserves
- monitor active and inactive reserves

### Reserve manager

Uses the web dashboard to:

- create an account
- sign in
- request reserve responsibility
- create, update, prioritize, publish, and close events
- keep the roster of field rangers in each reserve and send them to events
- manage reserve-facing operational data such as published traveler alerts and reserve POIs

### Field ranger

Works in one reserve. A ranger whose manager gave them app access signs in to the same Android app that travelers use, and gets a **Duty** tab to:

- start and end the shift, and switch between available and not available
- accept or decline reports the manager sends (a reason is required to decline)
- open the report on the map, navigate to it, mark it handled with a note, or hand it back with a reason
- get a phone notification when a report is sent to them

Rangers without app access are still managed by phone, as before.

### Traveler

Uses the Android app to:

- view reserve boundaries
- view traveler-visible hazards and POIs
- see whether they are inside a known reserve
- optionally view local weather
- submit field reports with optional media
- see whether each alert is not handled yet, being handled, or handled, and follow the reports they sent

Travelers never sign in and never see anything about rangers.

## Quick Start With Docker

From the repository root:

```bash
cp .env.example .env    # then set the passwords, JWT secret, and Google Maps key
docker compose up --build
```

- Dashboard: `http://localhost:5173`
- API: `http://localhost:8080` (the Android emulator reaches it as `10.0.2.2:8080`)

With `DEMO_DATA_ENABLED=true`, sample managers, events, and places are created on first start. Demo managers sign in with `DEMO_DATA_PASSWORD` (default `ReserveDemo2026!`):

- `maya.levi@reserve.local`: Mount Carmel and Hai-Bar Carmel
- `daniel.cohen@reserve.local`: Ein Gedi and Makhtesh Ramon
- `noa.bendavid@reserve.local`: no reserve yet, with a pending request

Four demo rangers can sign in to the Android app with the same password: `dana.peretz@reserve.local` and `yossi.mizrahi@reserve.local` (Mount Carmel), `shira.katz@reserve.local` (Hai-Bar Carmel), and `eitan.golan@reserve.local` (Ein Gedi).

## Local Development Startup

Running from source uses the same database and `.env` as the Docker setup, so create `.env` first as described above. If the whole Docker stack is running, stop its API and dashboard with `docker compose stop backend web`.

### 1. Start PostgreSQL

From the repository root:

```bash
docker compose up -d db
```

This starts only the database, on `localhost:5432` (`DB_PORT` in `.env`).

### 2. Start the backend

From the `backend` folder:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

The `dev` profile reads `../.env`, so the backend uses the same database password, admin password, and demo settings as Docker.

Backend base URL:

- `http://localhost:8080`

Important backend endpoint groups:

- `/api/auth/...`
- `/api/admin/...`
- `/api/events/...`
- `/api/public/...`

### 3. Start the web dashboard

From the `web-app` folder:

```bash
cp .env.example .env.local   # then add the Google Maps key
npm install
npm run dev
```

Default URL:

- `http://localhost:5173`

Optional environment variable:

```bash
VITE_API_BASE_URL=http://localhost:8080
```

### 4. Start the Android app

Requires Android Studio Koala or newer.

1. Copy `mobile-app/gradle.properties.example` to `mobile-app/gradle.properties` and add your `MAPS_API_KEY` and `OPEN_WEATHER_API_KEY`.
2. In Android Studio, choose **File > Open**, select the `mobile-app` folder, and wait for the Gradle sync to finish.
3. If the **Device Manager** has no virtual device, create one with an Android 14 (API 34) image that includes Google APIs.
4. Select the device in the toolbar and press **Run**. Android Studio starts the emulator, installs the app, and opens it.

Why `10.0.2.2`:

- from the Android emulator, `localhost` points to the emulator itself
- `10.0.2.2` points back to your host machine

## Default Admin Account

Seeded administrator account:

- Email: `admin@reserve.local`
- Password: the value of `ADMIN_BOOTSTRAP_PASSWORD` (at least 12 characters)

Set `ADMIN_BOOTSTRAP_PASSWORD` before the first backend start. It is hashed and saved once, and later changes to it are ignored.

Set `JWT_SECRET` to a random value of at least 32 characters. Without it, the backend uses a temporary key and everyone is signed out on restart.

Managers create their own accounts from the web sign-up screen.

## How To Use The System

## Administrator Workflow

1. Open the web dashboard in the browser.
2. Sign in with the seeded admin credentials.
3. Review the reserve catalog.
4. Review incoming reserve requests from managers.
5. Assign a manager to a reserve, or mark a reserve inactive and unassigned.
6. Use the reserve table or map views to inspect assignment state and reserve activity.

Expected outcome:

- assigned managers can operate on their reserves
- inactive reserves stop participating as active operational locations

## Manager Workflow

1. Open the web dashboard.
2. Create a manager account or sign in with an existing manager account.
3. Request assignment to a reserve if needed.
4. Once assigned, open the manager workspace.
5. Create a reserve event by choosing **+ Event** in the control center and clicking its location on the map.
6. Open the event and send a ranger from the **Ranger** section.
7. Update event status as the situation changes.
8. Publish the event when it should be visible to travelers.
9. Unpublish or close the event when it is no longer relevant.
10. Manage reserve POIs or related reserve data if your workflow requires it.

Expected outcome:

- published events become visible through the public traveler API
- unpublished or closed events stop appearing to travelers as active alerts
- the ranger handling an event, and whether they have answered yet, is shown on the event and on the Rangers page

## Managing Rangers

The **Rangers** page lists the rangers of every reserve you manage. Other managers never see them.

1. Add a ranger with their name, phone number (unique within the reserve), and optional notes. Rangers stay with their reserve, so a new manager of the reserve inherits them.
2. To let a ranger use the app, edit them and choose **Give app access**. Set their email and a first password (at least 8 characters) and give it to them in person. From the same panel you can change the password, **Pause access**, or **Remove access**. Changing the password or pausing access signs the ranger out of the app at once.
3. Each ranger shows whether their app is in touch: **In the app now**, when they were last in the app, or a red **On shift, no contact** warning when a ranger on shift has not been heard from for 30 minutes.
4. Rangers with the app set their own status. You can still set it for rangers without the app, or end the shift of a ranger who forgot. **On a report** is never set by hand: it comes from accepting a report.
5. Tap a phone number to call the ranger.

### Sending a ranger to a report

Open an event and choose a ranger under **Ranger**. Only rangers who are available and on shift can be chosen; the others are listed with the reason, such as "off duty" or "waiting to answer another offer". You can add instructions for the ranger.

- **A ranger with the app** gets the report as an offer and a phone notification. The event shows **Waiting for the ranger to answer** until they reply. If they accept, the event moves to **In progress** and the ranger to **On a report**. If they decline, their reason reaches you in the bell and as a pop-up, and the event is free to send to someone else. An offer that is not answered within 10 minutes expires, and both sides are told.
- **A ranger without the app** is marked as on the report right away. Call them to let them know.
- **Send someone else** replaces the current ranger; **Withdraw** or **Take off** frees them.
- When the ranger marks the report handled, the event closes with their note. If they hand it back, it returns to **Open** with their reason. Closing the event yourself finishes the ranger's work too.

Every offer, answer, and change is recorded in the event's history.

## Ranger Workflow In The Android App

1. Open the app and tap the shield button at the top of the **Today** screen.
2. Sign in with the email and password your manager gave you. Signing in starts your shift, so your manager sees you as available, unless you still have a report you accepted earlier.
3. Allow notifications when asked, so new reports reach you while the app is in the background.
4. The status pill at the top of **Today** and the **Duty** tab show what your manager sees: **Available**, **Not available**, **On a report**, or **Off shift**.
5. Use the switch on the **Duty** tab to become not available and available again, and **End shift** or **Start shift** as needed. Becoming not available or ending the shift declines an offer that is still waiting.
6. When a report is sent to you, open it from the notification or the **Duty** tab. Read the manager's instructions, check the map, and choose **Accept** or **Decline**. Declining asks for a reason, with quick choices.
7. While you are on a report: **Map** pins it on the map, **Navigate** opens directions, **Mark handled** closes it with an optional note, and **Hand back** returns it to your manager with a reason.
8. **Sign out** ends your shift. If you are still on a report, it stays yours and your manager sees that.

## Traveler Workflow In The Android App

1. Open the Android app.
2. Grant location permission when prompted.
3. Wait for reserve boundaries and hazards to load.
4. Use the floating controls:
   - menu button opens the side drawer
   - my-location button recenters the map
   - north-up button resets map rotation and tilt
   - weather button toggles the weather overlay
5. Use the drawer toggles to show or hide POIs and hazards.
6. Read the location hint card to see whether you are inside a known reserve.
7. Open the report panel if you want to submit a field report.
8. Choose the reserve, report type, and description.
9. Optionally:
   - attach media from storage
   - take a photo
   - tap the map to choose a manual report point
10. Send the report.

Expected outcome:

- the backend receives a traveler-origin event report
- uploaded attachments are stored in local development media storage
- the mobile app refreshes traveler-visible hazards afterward
- the report appears under **Your reports** on the **Today** screen, as **Not handled yet**, **Being handled**, or **Handled**
- every alert shows the same status, and the **Alerts** screen lists what was handled in the last day

## Cross-System Workflows

### Published hazard flow

1. Manager creates an event in the web dashboard.
2. Manager publishes the event.
3. Backend includes it in `/api/public/feed`.
4. The mobile app syncs the feed every 30 seconds while it is open and shows the event on the map and in the alert list.

### Traveler report flow

1. Traveler submits a report from the Android app.
2. Mobile app uploads the report to `/api/public/reports`.
3. Backend creates a traveler-origin event, stores attachments, and returns a receipt with a private tracking token.
4. The app keeps the receipt on the phone for 30 days and asks `/api/public/reports/status` how far the report got. Only the status is returned, never who handles it.

### Assignment flow

1. Manager requests reserve responsibility in the web dashboard.
2. Administrator reviews the request.
3. Administrator assigns the manager to the reserve.
4. Manager gains reserve-specific operational access in the web dashboard, including the reserve's rangers.

### Ranger dispatch flow

1. A traveler report or a staff event appears in the manager's control center.
2. The manager opens it and sends an available ranger from the same reserve, with optional instructions.
3. The ranger's phone shows a notification, and the **Duty** tab shows the offer.
4. The ranger accepts: the event moves to in progress, the ranger to on a report, and the manager sees it within seconds. Or the ranger declines with a reason, and the manager sends someone else.
5. The ranger marks the report handled: the event closes, the ranger is available again, and travelers see it as handled.

## Storage And Data Notes

- PostgreSQL stores reserves, users, assignments, requests, events, and logs.
- Traveler media uploads are stored on local disk during development.
- For travelers, the mobile app only talks to public endpoints and does not require authentication. A signed-in ranger also uses `/api/ranger/**` and `/api/notifications` with their own token, which stays valid for 14 days unless the manager resets the password or pauses access.
- The web dashboard uses authenticated endpoints for admin and manager workflows.

## Common Troubleshooting

### Web dashboard cannot reach backend

Check:

- backend is running on `http://localhost:8080`
- `VITE_API_BASE_URL` matches the backend URL if you changed it

### Android app shows reserve-load or hazard-load errors

Check:

- backend is running
- `BACKEND_API_BASE` is set to `http://10.0.2.2:8080/api/public` for the emulator
- emulator has network access

### Weather is unavailable in the mobile app

Check:

- `OPEN_WEATHER_API_KEY` is set in `mobile-app/gradle.properties`

### A ranger cannot sign in to the app

Check:

- the manager gave the ranger app access on the **Rangers** page, and access is not paused
- the ranger uses the email and password the manager set (staff accounts are rejected in the app)

### A ranger does not get phone notifications

Check:

- notifications are allowed for the app in the phone settings
- the ranger is signed in and on shift; the app checks for new reports every 15 seconds while open and every minute in the background while on shift. Instant delivery to a closed app needs push messaging, which is not set up yet (see the README).

### Camera photo attachment fails

Check:

- the emulator or device has a working camera implementation
- the app can create files through `FileProvider`

## Recommended Demo Script

If you need to present the system in class or in a final demo:

1. Start the system with Docker, and run the Android app from Android Studio.
2. Log into the web dashboard as admin.
3. Show reserve assignment or reserve request review.
4. Switch to a manager account and create a traveler-visible event.
5. Publish the event.
6. Switch to the Android app and show the hazard appearing on the map.
7. Submit a traveler report with a description and optional photo.
8. Sign in to the Android app as `dana.peretz@reserve.local` (shield button on **Today**).
9. Back in the dashboard, open the new report and send Dana with a short instruction. Show **Waiting for Dana Peretz to answer**.
10. On the phone, open the notification, accept, then **Mark handled** with a note. Show the dashboard update and the pop-up.
11. Sign out of the ranger account and show the report as **Handled** under **Your reports**.

## Summary

The full system works as a loop:

- admins manage reserve ownership
- managers create and publish operational events
- managers send rangers, who accept and finish the work from the app
- travelers consume public updates, send field reports, and see them handled
- the backend ties those workflows together through authenticated staff APIs and public traveler APIs
