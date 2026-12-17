# Elysium — Docker Setup & Containerization Guide

This guide covers everything needed to install Docker, build and run the **Elysium** TCP key-value store in a container, connect with the CLI and Monitoring API, verify persistent storage across restarts, and troubleshoot common issues.

---

## 1. Prerequisites & Installation

### System Requirements
* **OS:** Windows 10/11 (64-bit), macOS, or Linux.
* **RAM:** 8 GB minimum recommended for Docker Desktop + WSL 2 on Windows.
* **Hardware Virtualization:** Enabled in BIOS/UEFI.
* **Windows Backend:** WSL 2 (version 2.1.5 or newer recommended).

### Install Docker Desktop (Windows)
1. Enable/update WSL 2 in PowerShell (Run as Administrator):
   ```powershell
   wsl --install
   wsl --update
   ```
   Restart your machine if prompted.
2. Download **Docker Desktop for Windows** from https://docs.docker.com/desktop/setup/install/windows-install/ and run the installer.
3. During setup, keep **Use WSL 2 based engine** enabled (default on supported Windows systems).
4. Launch **Docker Desktop** from the Start menu and accept the Subscription Service Agreement.
5. Verify the installation in PowerShell:
   ```powershell
   docker --version
   docker compose version
   docker run hello-world
   ```
   *Expected:* Both version commands print version numbers, and `hello-world` prints a confirmation message with no daemon errors.

*(For macOS: download the `.dmg` for Apple Silicon or Intel and drag Docker to Applications. For Linux servers without a GUI, install Docker Engine directly.)*

---

## 2. Project Docker Files

All three files live in the root directory (`D:\jaikumar\programs\elysium\`):

| File | Extension | Purpose |
| :--- | :--- | :--- |
| `Dockerfile` | *None* | Multi-stage build: compiles Elysium with Maven + JDK 17, copies runtime JARs (including Jackson), and packages a lightweight JRE 17 Alpine image. |
| `.dockerignore` | Starts with `.` | Excludes build output, local WAL data, Git history, and docs from the Docker build context. |
| `docker-compose.yml` | `.yml` | Defines the `elysium-server` service, port mappings (`6379` & `8080`), and persistent named volume (`elysium-data`). |

### `Dockerfile`
```dockerfile
# Stage 1: Build with Maven and JDK 17
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn clean package -DskipTests -B && \
    mvn dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/lib -B

# Stage 2: Lightweight runtime image
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

COPY --from=build /app/target/*.jar app.jar
COPY --from=build /app/target/lib /app/lib

RUN mkdir -p /app/data

EXPOSE 6379 8080

VOLUME ["/app/data"]

ENTRYPOINT ["java", "-cp", "/app/app.jar:/app/lib/*", "com.elysium.server.ElysiumServer"]
```

### `.dockerignore`
```dockerignore
target/
data/
.git/
.github/
.gitignore
docs/
elysium-dashboard/node_modules/
elysium-dashboard/dist/
*.md
*.log
```

### `docker-compose.yml`
```yaml
services:
  elysium-server:
    build:
      context: .
      dockerfile: Dockerfile
    container_name: elysium-server
    ports:
      - "6379:6379"
      - "8080:8080"
    volumes:
      - elysium-data:/app/data
    restart: unless-stopped

volumes:
  elysium-data:
```

---

## 3. Build & Start the Container

From the project root (`D:\jaikumar\programs\elysium`):

```powershell
docker compose up --build -d
```

* `--build` — forces Docker to build the image from your `Dockerfile`.
* `-d` — runs the container in detached mode (in the background).

### Verify Startup
```powershell
docker compose ps
docker logs elysium-server
```

*Expected output:*
* `elysium-server` status shows `Up ...` with ports `0.0.0.0:6379->6379/tcp` and `0.0.0.0:8080->8080/tcp`.
* Logs show:
  ```text
  Monitoring API started on port 8080
  ElysiumServer started on port 6379
  Monitoring API available on port 8080
  ElysiumServer is accepting multiple clients...
  ```

---

## 4. Connecting to Elysium

### A. Connect with `ElysiumCli` (TCP Port `6379`)
```powershell
java -cp target/classes com.elysium.cli.ElysiumCli 127.0.0.1 6379
```

Inside the `elysium> ` prompt:
```text
PING
SET docker_test persisted
GET docker_test
QUIT
```

### B. Query the Monitoring API (HTTP Port `8080`)
In PowerShell:
```powershell
Invoke-RestMethod http://localhost:8080/monitor/keys
Invoke-RestMethod http://localhost:8080/monitor/info
```

* **`/monitor/keys`** — returns all stored keys, their data types, values, and TTLs.
* **`/monitor/info`** — returns live metrics (`keys`, `evicted_keys`, `used_memory_bytes`, `max_memory_bytes`, `memory_usage_percent`, `memory_status`, `active_connections`, and command counts).

---

## 5. Verifying Data Persistence

Docker maps the named volume `elysium-data` to `/app/data` inside the container, ensuring WAL (`elysium.wal`) and snapshot files survive restarts and container recreations.

1. Write a test key via CLI:
   ```text
   SET retest_key hello_docker
   QUIT
   ```
2. Remove and recreate the container (keeps the named volume intact):
   ```powershell
   docker compose down
   docker compose up -d
   ```
3. Reconnect with `ElysiumCli` and read the key back:
   ```text
   GET retest_key
   GET docker_test
   QUIT
   ```
   *Expected:* Both `hello_docker` and `persisted` are returned intact.
4. *(Optional)* Inspect the volume files directly inside the container:
   ```powershell
   docker exec elysium-server ls -la /app/data
   ```

---

## 6. Useful Docker Commands Cheat Sheet

| Action | Command |
| :--- | :--- |
| Build & start in background | `docker compose up --build -d` |
| Check running containers | `docker compose ps` |
| View live logs | `docker logs -f elysium-server` |
| View last 10 log lines | `docker logs --tail 10 elysium-server` |
| Restart container | `docker compose restart elysium-server` |
| Stop & remove container (keeps volume) | `docker compose down` |
| Stop, remove container **& DELETE volume** | `docker compose down -v` |
| List Docker volumes | `docker volume ls` |
| Remove unused/dangling images | `docker image prune -f` |
| Open a shell inside the container | `docker exec -it elysium-server sh` |

---

## 7. Common Troubleshooting

| Error | Cause | Fix |
| :--- | :--- | :--- |
| `empty compose file` / `Dockerfile cannot be empty` | File was created but not saved (`0` bytes). | Paste content, save (`Ctrl + S`), and verify with `Get-Item Dockerfile, .dockerignore, docker-compose.yml \| Select-Object Name, Length`. |
| `no main manifest attribute, in /app/app.jar` | Maven's default JAR lacks a `Main-Class` manifest entry. | Launch via `-cp` specifying `com.elysium.server.ElysiumServer` in `ENTRYPOINT`. |
| `NoClassDefFoundError: com/fasterxml/jackson/...` | Thin JAR does not bundle runtime dependencies. | Run `mvn dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/lib -B` and include `/app/lib/*` in `-cp`. |
| `404 Not Found` on `/metrics` | Monitoring API registers `/monitor/*` routes instead of `/metrics`. | Use `http://localhost:8080/monitor/keys` and `http://localhost:8080/monitor/info`. |
| Cannot connect to Docker daemon | Docker Desktop isn't running. | Start Docker Desktop and wait until the engine status shows **Engine running**. |