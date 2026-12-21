# ShipYard 🚢

A self-hosted **Deployment SaaS MVP** (mini-Render / mini-Vercel) built in **Java 21** and **Spring Boot 4**.  
Paste a public GitHub repository URL and ShipYard automatically clones the repo, builds an isolated Docker image, streams real-time build logs over **Server-Sent Events (SSE)**, and routes traffic to a live `<subdomain>.localhost` URL via **Traefik v3**—no manual Nginx reloads required.

---

## ✨ Key Features

- **Automated Git-to-Docker Pipeline:** Clones repositories (shallow `--depth 1`), prepares a `Dockerfile` based on the selected runtime, and builds images programmatically using `docker-java`.
- **Multi-Runtime Support:** Out-of-the-box build strategies for **Static HTML (Nginx)**, **Node.js**, and **Java (Maven)**—respecting user-provided Dockerfiles when present.
- **Real-Time Build Log Streaming:** Streams live Docker build output over **SSE** backed by **Redis Pub/Sub**.
- **Dynamic Subdomain Routing:** Automatically exposes containers at `http://<subdomain>.localhost` using **Traefik v3** Docker labels on a shared bridge network (`shipyard-net`).
- **Container Isolation & Swaps:** Enforces resource limits (`256 MB` RAM / `0.5 vCPU`), restart policies, and swaps out previous containers after a new deployment goes live.
- **Guarded Deployment State Machine:** Tracks every deployment lifecycle safely (`QUEUED` → `CLONING` → `BUILDING` → `DEPLOYING` → `LIVE` / `FAILED`).

---

## 🏗️ Architecture (High-Level Design)

![ShipYard High-Level Architecture](docs/shipyard-hld.png)

---

## 🧱 Tech Stack

- **Backend:** Java 21 (Virtual Threads enabled), Spring Boot 4.2.0, Spring Data JPA, Spring Validation
- **Database & Migrations:** PostgreSQL 17, Flyway
- **Streaming & Messaging:** Redis 7 (Pub/Sub), Server-Sent Events (SSE)
- **Containerization & Routing:** Docker (`docker-java` 3.7.1), Traefik v3.6
- **Git Integration:** System `git` CLI / JGit

---

## 🎨 Design Patterns & SOLID Principles

| Pattern / Principle | Where It's Used | Why |
| --- | --- | --- |
| **Strategy Pattern** | `BuildStrategy` (`NodeBuildStrategy`, `JavaMavenBuildStrategy`, `StaticBuildStrategy`) | Keeps runtime-specific Dockerfile generation modular and open for extension (OCP). |
| **Factory Pattern** | `BuildStrategyFactory` | Resolves the right `BuildStrategy` dynamically from `RuntimeType`. |
| **Facade Pattern** | `DeploymentFacade` | Encapsulates cloning, building, running, swapping, and cleanup behind one method. |
| **Dependency Inversion** | `core/port/*` (`ContainerRuntime`, `GitCloner`, `LogPublisher`) | Decouples core business logic from `docker-java`, `git`, and `Redis`. |
| **Observer / Pub-Sub** | `RedisLogPublisher` + `LogStreamController` | Decouples Docker build workers from active HTTP/SSE client connections. |
| **State Machine Guard** | `DeploymentStatus.canTransitionTo(...)` | Prevents illegal deployment state jumps. |

---

## 🚀 Getting Started

### Prerequisites

- **Java 21+**
- **Maven 3.9+**
- **Docker & Docker Compose**

### 1. Clone the Repository

```bash
git clone https://github.com/Ankush-Paul-02/ShipYard.git
cd ShipYard
```

### 2. Start Infrastructure Services

Spins up **PostgreSQL 17**, **Redis 7**, and **Traefik v3.6**:

```bash
docker compose up -d
```

- Traefik Dashboard: `http://localhost:8088`

### 3. Run the Application

```bash
mvn spring-boot:run
```

The Control Plane API starts at `http://localhost:8080`.

---

## 📡 API Quickstart

### 1. Create a Project

```bash
curl -X POST http://localhost:8080/api/v1/projects \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Demo Site",
    "subdomain": "demo-site",
    "repoUrl": "https://github.com/octocat/Spoon-Knife.git",
    "branch": "main",
    "runtimeType": "STATIC_HTML"
  }'
```

### 2. Trigger a Deployment

```bash
DEPLOY_ID=$(curl -s -X POST http://localhost:8080/api/v1/projects/<PROJECT_ID>/deploy | sed -n 's/.*"id":"\([^"]*\)".*/\1/p')
echo "Deployment ID: $DEPLOY_ID"
```

### 3. Stream Live Build Logs (SSE)

```bash
curl -N http://localhost:8080/api/v1/deployments/$DEPLOY_ID/logs
```

### 4. Visit Your Live App

Once logs report `[SHIPYARD] Deployment LIVE`, open:

```text
http://demo-site.localhost
```

### Other Endpoints

- `GET /api/v1/projects` — List all projects
- `GET /api/v1/projects/{id}` — Get project details
- `GET /api/v1/projects/{id}/deployments` — List deployment history for a project
- `GET /api/v1/deployments/{id}` — Check deployment status and error details

---

## 🗺️ Roadmap

- [ ] Redis List log buffering & replay for late-joining SSE clients
- [ ] Global exception handling (`@RestControllerAdvice`) for standardized JSON error responses
- [ ] HTTP health-check verification with automatic rollback before stopping the old container
- [ ] AES-256 encrypted environment variables injected into containers at runtime
- [ ] GitHub webhook integration for automatic deployments on `git push`

---

## 👤 Author

**Ankush Paul**

- GitHub: [@Ankush-Paul-02](https://github.com/Ankush-Paul-02)
- LinkedIn: [ankushpaul02](https://www.linkedin.com/in/ankushpaul02)
