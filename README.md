# DevConnect API (Lab 01 - Group A)

Completed Spring Boot REST API for the **Developer**, **Project**, and **Skill** modules using DTO boundaries, service-layer entity resolution/mapping, and Spring Data JPA queries against PostgreSQL.

## Group Info
- **Group:** Group A
- **Starter Repository:** `github.com/ayushsharmasst/DevConnect-2`

---

## Local Database Setup & Running the App

1. **Create PostgreSQL database and user** (or adjust values to match your local PostgreSQL instance):
   ```sql
   CREATE USER devconnect_a WITH PASSWORD 'your_local_password';
   CREATE DATABASE devconnecta OWNER devconnect_a;
   ```
2. **Provide credentials via environment variables** (do not commit passwords to git):
   - PowerShell:
     ```powershell
     $env:DB_URL="jdbc:postgresql://localhost:5432/devconnecta"
     $env:DB_USERNAME="devconnect_a"
     $env:DB_PASSWORD="your_local_password"
     .\mvnw.cmd spring-boot:run
     ```
   - Or create a gitignored `src/main/resources/application-local.properties` and run with `--spring.profiles.active=local`.
3. On startup, `SkillDataInitializer` seeds default skills (`Java`, `Spring Boot`, `PostgreSQL`, `React`, `Docker`, `Python`) if the `skills` table is empty.

---

## API Endpoints

### Health
- `GET /health` — Application health check string
- `GET /api/v1/status` — Status JSON

### Skills (`/api/v1/skills`)
- `GET /api/v1/skills` — List all skills (`200 OK`)
- `POST /api/v1/skills` — Create a new skill (`201 Created`, `409 Conflict` on duplicate name)

### Developers (`/api/v1/developers`)
- `POST /api/v1/developers` — Create developer (`201 Created`, `409 Conflict` on duplicate email/phone, `404 Not Found` if any `skillIds` entry is missing)
- `GET /api/v1/developers` — List all developers (`200 OK`)
- `GET /api/v1/developers/{id}` — Get developer by ID (`200 OK`, `404 Not Found` if missing)
- `GET /api/v1/developers/search?skill={skill}&name={optionalName}&count={default10}` — Search developers by skill name (case-insensitive) with optional `name` filter and `count` limit (`200 OK`)
- `PUT /api/v1/developers/{id}` — Full replacement of developer (`200 OK`, `404 Not Found` if missing, `409 Conflict` on conflicting email/phone)
- `PATCH /api/v1/developers/{id}` — Partial update of developer (`200 OK`, `404 Not Found` if missing, `409 Conflict` on conflicting email/phone)

### Projects (`/api/v1/projects`)
- `POST /api/v1/projects` — Create project (`201 Created`, `404 Not Found` if `ownerId`, any `techStackSkillIds`, or any member `developerId` is missing; `409 Conflict` on duplicate title for same owner or duplicate member in request)
- `GET /api/v1/projects` — List all projects (`200 OK`)
- `GET /api/v1/projects/{id}` — Get project by ID (`200 OK`, `404 Not Found` if missing)
- `GET /api/v1/projects/search?skill={skill}` — Search projects by tech stack skill name (`200 OK`)
- `GET /api/v1/projects/developers/{id}` — List distinct projects owned by or enrolled in by developer `{id}` (`200 OK`, `404 Not Found` if developer `{id}` does not exist)
- `PUT /api/v1/projects/{id}` — Full replacement of project (`200 OK`, `404 Not Found` if project/owner/skill/member missing, `409 Conflict` on duplicate title for owner or duplicate member)
- `PATCH /api/v1/projects/{id}` — Partial update of project (`200 OK`, `404 Not Found` if project/owner/skill/member missing, `409 Conflict` on duplicate title for owner or duplicate member)

---

## Request / Response DTO Contracts

### Developer DTOs
- **`CreateDeveloperRequestDTO` / `UpdateDeveloperRequestDTO`**:
  - `name` (String, required, 2–100 chars)
  - `email` (String, required, unique)
  - `phoneNumber` (String, required, E.164 format e.g. `+919876543210`, unique)
  - `bio` (String, required, max 2000 chars)
  - `githubUrl` (String, optional URL; `null` clears it in `PUT`)
  - `linkedInUrl` (String, optional URL; `null` clears it in `PUT`)
  - `yearsOfExperience` (Double, required, 0–60)
  - `skillIds` (`List<Long>`, optional; `null` or `[]` clears skills in `PUT`)
- **`PatchDeveloperRequestDTO`** (`PATCH`):
  - All fields above are optional.
  - **Null handling rule:** Any field that is `null` (whether omitted or explicitly sent as `null`) is ignored and leaves the existing database value unchanged. Passing an empty list `[]` for `skillIds` clears existing skills. To clear optional scalar fields like `githubUrl` or `linkedInUrl`, use `PUT`.
- **`DeveloperResponseDTO`**:
  - `id`, `name`, `email`, `bio`, `yearsOfExperience`, `githubUrl`, `linkedinUrl`, `skills` (sorted skill names), `activeProjectCount`, `createdAt`, `updatedAt`.
  - Server-controlled fields (`id`, `createdAt`, `updatedAt`) are never accepted from request DTOs.

### Project DTOs
- **`CreateProjectRequestDTO` / `UpdateProjectRequestDTO`**:
  - `projectTitle` (String, required, 2–150 chars; unique per owner)
  - `description` (String, required, max 2000 chars)
  - `ownerId` (Long, required)
  - `githubUrl` (String, optional URL; `null` clears it in `PUT`)
  - `techStackSkillIds` (`List<Long>`, optional; `null` or `[]` clears tech stack in `PUT`)
  - `members` (`List<ProjectMemberRequestDTO>` with `developerId` + `role` [`OWNER`, `ADMIN`, `MENTOR`, `CONTRIBUTOR`], optional; `null` or `[]` clears members in `PUT`)
- **`PatchProjectRequestDTO`** (`PATCH`):
  - All fields above are optional.
  - **Null handling rule:** Any field that is `null` (omitted or explicitly `null`) leaves the existing value unchanged. Passing `[]` for `techStackSkillIds` or `members` clears that collection.
- **`ProjectResponseDTO`**:
  - `id`, `projectTitle`, `description`, `githubUrl`, `owner` (`DeveloperSummaryDTO`: `id`, `name`, `email`), `techStack` (sorted skill names), `members` (`List<ProjectMemberSummaryDTO>`: `developerId`, `developerName`, `role`, `joinedAt`), `createdAt`.

---

## Verification & Incomplete Items
- **Automated unit & WebMvc tests verified:** `DeveloperServiceImplTest`, `ProjectServiceImplTest`, `DeveloperControllerTest`, and `ProjectControllerTest` (22 tests total) ran and passed with Maven Surefire (`0` failures, `0` errors).
- **Postman Collection:** Included at [`DevConnect.postman_collection.json`](DevConnect.postman_collection.json).
- **Pending local environment verification:** `DevConnectApplicationTests.contextLoads` could not authenticate against local PostgreSQL because `devconnect_a` database credentials are not yet configured locally (`FATAL: password authentication failed for user "devconnect_a"`). Once your local PostgreSQL user/database is created and `DB_PASSWORD` is set, run `.\mvnw.cmd test` and test the Postman collection against `http://localhost:8080`.
