# Nature Reserve Management System

A full-stack system for managing hazards and visitor information in Israeli nature reserves. Administrators assign reserves to managers, managers handle events from a web dashboard, and travelers use an Android app to see nearby hazards and report new ones.

![Manager reserve map](docs/images/web-manager-map.png)

## Features

**Administrator (web)**
- Browse a catalog of 30 reserves in a table or on a map
- Open a reserve on a focused map with event and POI layers and status and priority filters
- Assign managers to reserves
- Approve or reject manager requests

**Reserve manager (web)**
- See events, alerts, and priorities across assigned reserves
- Create, update, publish, and close events
- Review reports sent by travelers
- Manage points of interest such as entrances, viewpoints, and water points

**Traveler (Android)**
- See a personal overview based on current location, with no setup
- View nearby alerts with distance, direction, and time since reported
- Filter alerts by area, type, and risk level in the list and on the map
- Find the nearest water, restrooms, first aid, exits, and parking
- Check the weather, sunset time, and next hours
- Report 10 types of problems with a location, photo, or video

## Screenshots

### Web dashboard

| Administrator catalog | Reserve details |
| --- | --- |
| ![Administrator catalog](docs/images/web-admin-catalog.png) | ![Reserve details](docs/images/web-admin-reserve.png) |

| Manager overview | Control panel |
| --- | --- |
| ![Manager overview](docs/images/web-manager-overview.png) | ![Control panel](docs/images/web-manager-control-panel.png) |

| Manager requests | Sign in |
| --- | --- |
| ![Manager requests](docs/images/web-manager-requests.png) | ![Sign in](docs/images/web-login.png) |

### Android app

| Today | Alerts | Map | Report |
| --- | --- | --- | --- |
| <img src="docs/images/mobile-today.png" width="190" alt="Today screen"> | <img src="docs/images/mobile-alerts.png" width="190" alt="Alerts screen"> | <img src="docs/images/mobile-map.png" width="190" alt="Reserve map"> | <img src="docs/images/mobile-report.png" width="190" alt="Report screen"> |

The screenshots use sample data.

## Tech Stack

| Part | Technologies |
| --- | --- |
| Backend | Java 17, Spring Boot 4, Spring Security, JWT, JPA, Flyway |
| Database | PostgreSQL 16 in Docker |
| Web dashboard | React 18, Vite, Google Maps JavaScript API |
| Android app | Java, Android SDK 34, Google Maps, OpenWeather |

## Project Structure

```text
backend/      Spring Boot API and database migrations
web-app/      React dashboard for administrators and managers
mobile-app/   Android app for travelers
docs/         Architecture documents, diagrams, and user guide
run-system.cmd  Starts the database, backend, and web app on Windows
```

## Getting Started

### Requirements

- Java 17 or newer
- Node.js and npm
- Docker Desktop
- A Google Maps JavaScript API key for the web dashboard
- For the Android app: Android SDK 34, an emulator or device, and Google Maps and OpenWeather API keys

### 1. Start the database

```powershell
cd backend
docker compose up -d
```

### 2. Start the backend

On the first run, choose an administrator password of at least 12 characters. It is hashed and saved once.

```powershell
$env:ADMIN_BOOTSTRAP_PASSWORD = "choose-a-new-password"
.\mvnw.cmd spring-boot:run
```

Sign in as `admin@reserve.local` with that password.

Set `JWT_SECRET` to a random value of at least 32 characters for any shared or deployed environment. Without it, the backend creates a temporary key and users are signed out when it restarts.

### 3. Start the web dashboard

```powershell
cd web-app
Copy-Item .env.example .env.local
npm.cmd install
npm.cmd run dev
```

Add a Google Maps browser key to `.env.local`. Enable Maps JavaScript API and restrict the key to `http://localhost:5173/*`. This file is ignored by Git.

Open <http://localhost:5173>.

### 4. Run the Android app

Create the local configuration file and add your API keys. This file is ignored by Git.

```powershell
cd mobile-app
Copy-Item gradle.properties.example gradle.properties
```

Then build and install the app on a running emulator:

```powershell
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

The default backend address, `10.0.2.2`, lets the Android emulator reach the backend on your computer.

## Tests

The backend tests need the database to be running.

```powershell
cd backend
.\mvnw.cmd test
```

## Documentation

- [System user guide](docs/system-user-guide.md)
- [System architecture](docs/system-architecture-planning.md)
- [Backend diagram](docs/backend-block-diagram.md)
- [Database diagram](docs/database-block-diagram.md)
- [Web app diagram](docs/web-app-block-diagram.md)
- [Android app diagram](docs/android-app-block-diagram.md)
- [Mobile app planning](docs/mobile-app-planning.md)
- [Mobile app class diagram](docs/mobile-app-uml-class-diagram.md)
