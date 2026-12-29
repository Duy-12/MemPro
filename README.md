# EduPath AI

EduPath AI helps university students turn course materials into structured learning paths and active-recall study sessions.

## Sprint 1: foundation and authentication

This repository is the EduPath AI monorepo. Sprint 1 provides the Docker Compose infrastructure, PostgreSQL/Flyway schema and JPA repositories, JWT registration/login, per-user AI provider settings, MinIO object storage, a Spring AI client factory, and a React/Vite sign-in screen.

Registration accepts `email`, `password`, and `fullName`. Authenticated AI settings are available at `GET`/`PUT /api/v1/users/me/ai-settings`. Cloud API keys are encrypted using AES-GCM before storage; the API returns only `hasCloudApiKey`, never the configured key.

### Run locally

1. Copy `.env.example` to `.env` and replace `JWT_SECRET`, `APP_ENCRYPTION_SECRET`, database, and MinIO development credentials before exposing any service outside your machine. Keep the encryption secret stable: changing it makes previously stored cloud API keys unreadable.
2. Start the stack:

   ```powershell
   docker compose up --build
   ```

3. Open the frontend at <http://localhost:5173>. The API is available at <http://localhost:8080>.

The default Compose setup uses PostgreSQL, MinIO, the backend, and the frontend. The backend connects to the host Ollama endpoint at `http://host.docker.internal:11434`; install/pull `qwen3:8b` separately if you want to run a local model. MinIO creates the `edupath-documents` bucket on the first upload.

### Validate without Docker

```powershell
cd backend
mvn test
cd ..\frontend
npm install
npm run build
```

### Services

| Service | URL / Port | Development credentials |
| --- | --- | --- |
| Frontend | <http://localhost:5173> | — |
| Backend | <http://localhost:8080> | — |
| PostgreSQL | `localhost:5432` | `edupath` / `edupath` |
| MinIO API | <http://localhost:9000> | `minioadmin` / `minioadmin` |
| MinIO console | <http://localhost:9001> | `minioadmin` / `minioadmin` |

All default credentials and signing/encryption keys are for local development only.
