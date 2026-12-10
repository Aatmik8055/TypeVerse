# TypeVerse ⌨️
### Real-Time Multiplayer Typing Competition Platform with Server-Authoritative Validation

[![Live Demo](https://img.shields.io/badge/Live%20Demo-Render-46E3B7?logo=render&logoColor=white)](https://typeverse-lqy0.onrender.com)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.2.5-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Java](https://img.shields.io/badge/Java-17%2B-orange.svg)](https://www.oracle.com/java/)
[![WebSocket](https://img.shields.io/badge/WebSocket-Native%20Full--Duplex-blue.svg)](https://docs.spring.io/spring-framework/reference/web/websocket.html)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17%20(Neon)-336791.svg)](https://neon.tech/)
[![Flyway](https://img.shields.io/badge/Flyway-10.20.1-CC0200.svg)](https://flywaydb.org/)
[![Docker](https://img.shields.io/badge/Docker-Multi--Stage-2496ED?logo=docker&logoColor=white)](https://www.docker.com/)

---

## 🌐 Live Demo

* **Deployed App:** **[https://typeverse-lqy0.onrender.com](https://typeverse-lqy0.onrender.com)**
* **Infrastructure:** Containerized Spring Boot (`Docker`) on **Render (Singapore)** + **Neon Serverless PostgreSQL 17**

> **Note:** Hosted on Render's Free Tier. If the app has been idle for 15+ minutes, the initial load may take **~1–2 minutes** while the container wakes up and connects to Neon.

---

## 📖 About the Project

**TypeVerse** is a real-time multiplayer typing race platform built with **Spring Boot 3**, **native WebSockets**, and **PostgreSQL 17**. Racers create or join private rooms via 6-character codes and race live across a track. Every keystroke is validated on the backend to guarantee fair WPM/accuracy scoring, instant mistake feedback, and atomic single-winner resolution.

---

## 📸 Application Screenshots

### 1. Sign In / Authentication
Glassmorphic sign-in card with BCrypt password hashing and stateless JWT authentication.
![Sign In](./docs/screenshots/login-screen.jpg)

### 2. Home Dashboard
Create custom rooms (2–10 racers) or join existing lobbies via 6-character room codes.
![Home Dashboard](./docs/screenshots/home-dashboard.jpg)

### 3. Waiting Lobby & Starting Grid
Real-time WebSocket roster, host controls, and live dynamic track preview.
![Waiting Lobby](./docs/screenshots/waiting-lobby.jpg)

### 4. Player Statistics & Race History
Lifetime WPM, accuracy, win/loss metrics, and persistent race scorecards stored in Neon PostgreSQL.
![Player Statistics](./docs/screenshots/player-stats.jpg)

---

## ⚡ Key Features

* **Server-Authoritative Typing Engine:** Backend validates typed buffers with monotonic sequence deduplication (`TypingValidator`, `ProgressCalculator`) so clients cannot spoof scores.
* **Atomic Single-Winner Resolution:** Concurrent race finishes are resolved atomically in `ActiveRaceState` (`AtomicBoolean` CAS) so rankings and podium results are deterministic.
* **Thread-Safe Full-Duplex WebSockets:** Synchronized per-session delivery (`WebSocketSessionRegistry.sendSafe`) over `/ws/race` (`wss://` in production) with `45ms` client buffer coalescing for smooth high-WPM typing.
* **Instant Typo Feedback:** Highlights mismatched characters (including wrong spaces) in red directly on the sentence prompt and outlines the input box until corrected.
* **Anti-Cheat Input Guards:** Blocks paste shortcuts (`Ctrl+V` / `Shift+Insert`), context-menu paste, drag-and-drop, and mobile paste insertions.
* **Dynamic Rooms & Host Promotion:** Supports `2–10` player rooms, automatic host reassignment if the creator leaves, and a 15-second WebSocket reconnect grace window.
* **Zero-DB-Idle Orphan Reaper:** Startup cleanup (`ApplicationReadyEvent`) + an in-memory scheduled reaper (`RoomService`) clear empty or abandoned rooms without waking Neon while idle.
* **Stateless JWT Auth & Profiles:** BCrypt password hashing + HMAC-SHA256 JWTs (`JJWT 0.12.5`) alongside per-player `X-Player-Token` credentials, lifetime stats, and race history.
* **Dark & Light Themes:** Responsive UI served directly from Spring Boot with matching racetrack backdrops across Login, Home, Lobby, Race, and Results screens.

---

## 🏛 System Architecture

```mermaid
flowchart TD
    subgraph Clients["Browser Clients (HTML5 / CSS3 / ES6+)"]
        UserA["Racer A"]
        UserB["Racer B"]
    end

    subgraph Cloud["Render Cloud (HTTPS / WSS Reverse Proxy)"]
        subgraph Container["Docker Container (:8085)"]
            Static["Static Frontend<br/>(src/main/resources/static)"]
            REST["REST Controllers<br/>(Auth, User, Room, Result)"]
            WS["RaceWebSocketHandler<br/>(/ws/race)"]
            Engine["Race & Room Services<br/>(TypingValidator, ProgressCalculator)"]
            RAM[("ActiveRoomStore (JVM RAM)<br/>ActiveRoomState & ActiveRaceState")]
        end
    end

    subgraph DB["Neon Serverless PostgreSQL 17"]
        Postgres[("PostgreSQL + Flyway 10<br/>users, sentences, rooms,<br/>players, races, race_results")]
    end

    UserA -->|"HTTPS & WSS"| Cloud
    UserB -->|"HTTPS & WSS"| Cloud
    REST --> Static
    REST --> Engine
    WS <-->|"TYPING_INPUT / PLAYER_PROGRESS"| Engine
    Engine <-->|"Sub-ms Live State"| RAM
    Engine -->|"Persist Auth, Rooms & Results (SSL)"| Postgres
```

---

## 🛠 Tech Stack

| Layer | Technology | Purpose |
| :--- | :--- | :--- |
| **Frontend** | HTML5, CSS3, Vanilla JS (ES6+) | Responsive UI, live SVG track, theme toggle, WS client |
| **Backend** | Spring Boot 3.2.5, Java 17 | REST APIs, WebSockets, scheduling, Actuator health |
| **Real-Time** | Spring WebSocket (`TextWebSocketHandler`) | Bi-directional JSON room & race event streaming |
| **Security** | Spring Security 6, JJWT 0.12.5, BCrypt | Stateless JWT auth + room player token verification |
| **Database** | PostgreSQL 17 (Docker / Neon), JPA / Hibernate | Users, prompts, rooms, players, races, scorecards |
| **Migrations** | Flyway `10.20.1` (`flyway-database-postgresql`) | Versioned SQL schema migrations (`V1__init_schema.sql`) |
| **Testing** | JUnit 5, Mockito, H2 (`MODE=PostgreSQL`) | Unit tests + self-contained Spring context tests |
| **CI/CD & Cloud** | GitHub Actions, Multi-Stage Docker, Render | Automated `mvn test` CI & auto-deploy on `main` |

---

## 📂 Project Structure

```text
typeverse/
├── .github/workflows/ci.yml           # GitHub Actions CI (mvn -B test)
├── Dockerfile                         # Multi-stage Maven build + non-root JRE 17 runtime
├── .dockerignore
├── docker-compose.yml                 # Local PostgreSQL 17 container
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/typeverse/
    │   │   ├── TypeverseApplication.java
    │   │   ├── config/                # SecurityConfig, CorsConfig, WebSocketConfig
    │   │   ├── controller/            # AuthController, UserController, RoomController, ResultController
    │   │   ├── dto/                   # Request/response & WebSocket message DTOs
    │   │   ├── entity/                # User, Sentence, Room, Player, Race, RaceResult
    │   │   ├── exception/             # BusinessException, ResourceNotFoundException, GlobalExceptionHandler
    │   │   ├── repository/            # Spring Data JPA repositories
    │   │   ├── runtime/               # In-memory ActiveRoomStore, ActiveRoomState, ActiveRaceState
    │   │   ├── security/              # JwtService, JwtAuthenticationFilter, GuestTokenService, Interceptors
    │   │   ├── service/               # AuthService, RoomService, RaceService, ResultService, Validators
    │   │   └── websocket/             # RaceWebSocketHandler, WebSocketSessionRegistry, RoomBroadcastService
    │   └── resources/
    │       ├── application.yml        # Local development profile
    │       ├── application-prod.yml   # Production profile (Neon + HikariCP + Actuator)
    │       ├── db/migration/
    │       │   └── V1__init_schema.sql
    │       └── static/                # Integrated frontend (index.html, css/, js/, assets/)
    └── test/
        ├── java/com/typeverse/        # TypeverseApplicationTests + Service unit tests
        └── resources/application.yml  # In-memory H2 test configuration
```

---

## 🚀 Running Locally

### Prerequisites
* **Java 17+**
* **Docker Desktop** (for local PostgreSQL 17)

### Steps
```powershell
# 1. Start PostgreSQL 17 container
docker compose up -d

# 2. Run automated tests (uses in-memory H2 — works even without Docker)
.\mvnw.cmd test

# 3. Run the application (UI + API + WebSocket all served on port 8085)
.\mvnw.cmd spring-boot:run
```
Open **[http://localhost:8085](http://localhost:8085)** in your browser (use a normal window + Incognito window to test a 2-player race locally).

---

## ☁️ Production Deployment (Render + Neon)

Production runs under `SPRING_PROFILES_ACTIVE=prod` using [application-prod.yml](./src/main/resources/application-prod.yml) and [Dockerfile](./Dockerfile):
* **Flyway (`V1__init_schema.sql`)** initializes PostgreSQL 17 tables; Hibernate enforces `ddl-auto: validate`.
* **HikariCP** is tuned for Neon's serverless scale-to-zero (`maximum-pool-size: 5`, `minimum-idle: 1`, `idle-timeout: 240000`, `sslmode=require`).
* **Reverse Proxy & CORS:** `server.forward-headers-strategy: framework` preserves HTTPS/WSS behind Render, and `CORS_ALLOWED_ORIGINS` restricts HTTP + WebSocket origins.
