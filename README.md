# Warpaint

Warpaint is a miniature-painting workshop for tracking projects, paints, and
reusable schemes. Its Android client is built with Flutter, and its API and data
services run in a Spring Boot backend.

## Architecture

```text
Flutter Android app
    | REST/JSON + JWT bearer token
    v
Spring Boot API
    | Spring Data JPA
    v
PostgreSQL

Spring Boot API ---- private image files ---- backend filesystem
```

- **Flutter** owns the screens, local theme preference, image picking, and API
  repositories. Repositories use one Dio-based HTTP client.
- **Spring Boot** validates requests, authenticates JWTs, applies ownership
  rules, implements application logic, and serves the REST API.
- **PostgreSQL** stores accounts, catalog data, projects, steps, schemes, paint
  associations, and image metadata. Image bytes are not stored in PostgreSQL.
- **Filesystem storage** holds brand logos and uploaded project/scheme images.
  The root is configurable with `APP_STORAGE_DIR`.

## Backend structure

The backend follows a conventional layered design:

- `controller/`: HTTP routes, request/response status codes, and authenticated
  request handling.
- `service/`: business rules, ownership checks, transactions, and file
  lifecycle coordination.
- `repository/`: Spring Data JPA database access.
- `entity/`: Java representations of PostgreSQL tables and relationships.
- `auth/dto/`, `catalog/dto/`, `project/dto/`, `scheme/dto/`: validated request
  objects and API response objects. Client payloads do not set the owner ID.
- `security/`: stateless Spring Security rules, BCrypt password encoding, and
  JWT encoder/decoder configuration.
- `service/JwtService.java` and `service/RefreshTokenService.java`: signed
  access tokens and hashed, revocable refresh-token handling.
- `service/FileStorageService.java`: image validation and safe filesystem
  operations.

## Database

The project expects the existing, restored `paintbench` PostgreSQL database.
Catalog and application-domain tables are part of that restored schema;
Hibernate uses `ddl-auto=validate` and will not create or update them.

Main tables and relationships:

- `app_users` stores email and BCrypt password hashes. `refresh_tokens` belongs
  to a user and is deleted when that user is deleted.
- `paint_brands` has many `paints`.
- `user_paints` associates an owner UUID and catalog paint with an
  owned/wanted status.
- `projects` stores an owner UUID. `project_steps` belongs to a project, and
  `step_paints` associates project steps with shared catalog paints.
- `painting_schemes` stores an owner UUID. `painting_scheme_steps` belongs to a
  scheme, and `painting_scheme_step_paints` associates scheme steps with
  shared catalog paints.
- `project_photos` stores metadata and a relative filesystem path for a
  reference or progress image. A progress image can refer to a project step.
  Projects also store the selected reference photo ID as their cover.

The restored schema has useful primary/foreign keys and unique constraints,
including unique paint names per brand and sequential step positions. It also
has indexes for project/scheme listing by owner and update time, step ordering,
and paint association lookups. Owner IDs in `projects`, `painting_schemes`,
and `user_paints` are currently not foreign-keyed to `app_users`.

An integrity check found legacy rows whose owner UUID does not match an
`app_users.id`: 4 of 5 projects, 1 of 2 schemes, and 4 of 6 user-paint rows at
the time of review. The API still scopes access to the UUID in the validated
JWT, so these rows are not exposed to another account. No rows were deleted or
reassigned: an authoritative mapping from the previous account system is
needed before those rows can safely be attached to a current account or before
owner foreign keys can be added.

Flyway migrations V1 and V2 define backend authentication tables; V3 adapts
existing image metadata for filesystem storage and clears obsolete cloud
storage references. Existing databases are baselined at version 2 so V3 is
applied without recreating the restored application tables. Do not use the old
database as an empty-database bootstrap; restore the existing schema/catalog
first. Do not edit migrations that have already been applied.

## Authentication and API communication

Flutter sends REST requests through the centralized `DioApiClient`. For
authenticated requests, it adds `Authorization: Bearer <access-token>`.
Access and refresh tokens are stored using Android secure storage. If an access
token expires, the client attempts a refresh and retries the original request.
The authentication controller distinguishes an unavailable backend from a
rejected/expired session so a temporary network outage does not automatically
erase a valid local session.

Registration and login return short-lived JWT access tokens and refresh tokens.
Spring Security validates the JWT signature and expiry on protected routes.
The account UUID is taken from the validated JWT subject, not a user ID in the
request body. Passwords are stored as BCrypt hashes and are not included in
authentication responses.

## Main API routes

Requests and responses use JSON unless noted. Project, step, scheme, ownership,
and private-image routes require a bearer token. Catalog reads and brand logos
are public. Unlisted routes are denied by Spring Security.

| Area | Routes | Purpose |
|---|---|---|
| Authentication | `POST /api/auth/register`, `/login`, `/refresh`, `/logout` | Account creation, login, token refresh, and refresh-token revocation |
| Current user | `GET /api/user/me` | Return the authenticated user's public account details |
| Paint brands | `GET /api/paint-brands`, `GET /api/paint-brands/{brandId}` | Browse brands |
| Paints | `GET /api/paints`, `GET /api/paints/{paintId}` | Browse/search/filter the shared catalog |
| Brand logos | `GET /api/brands/{brandId}/logo` | Retrieve a public local brand-logo file |
| Paint ownership | `GET /api/user/paints`, `PUT /api/user/paints/{paintId}`, `DELETE /api/user/paints/{paintId}` | View/filter and change the current user's paint list |
| Projects | `GET/POST /api/projects`, `GET/PUT/DELETE /api/projects/{projectId}` | List, create, view, update, and delete owned projects |
| Project from scheme | `POST /api/projects/from-scheme` | Transactionally create a project with independent copies of ordered scheme steps and paint links |
| Project steps | `/api/projects/{projectId}/steps` | List/create steps; `PUT /reorder`, `PUT /{stepId}`, `PUT /{stepId}/completion`, `PUT /{stepId}/paints`, and `DELETE /{stepId}` manage steps |
| Painting schemes | `/api/painting-schemes` | List/create schemes; `GET/PUT/DELETE /{schemeId}` manage one scheme |
| Scheme steps | `/api/painting-schemes/{schemeId}/steps` | List/create steps; `PUT /reorder`, `PUT /{stepId}`, `PUT /{stepId}/paints`, and `DELETE /{stepId}` manage them |
| Scheme previews | `/api/painting-schemes/{schemeId}/preview` | Authenticated multipart upload, retrieval, and deletion |
| Project cover | `/api/projects/{projectId}/cover` | Authenticated upload (`POST`), select an existing reference photo (`PUT`), retrieve (`GET`), and clear (`DELETE`) the cover |
| Project photos | `/api/projects/{projectId}/photos` | Authenticated list/upload/delete of reference photos, and optional step-specific progress photos; `GET /{photoId}/content` streams an image |
| Health | `GET /api/health` | Basic backend availability check |

Image uploads use multipart form data. The backend accepts JPEG, PNG, and WebP
images up to 10 MB, verifies the image signature, generates storage filenames,
and checks project ownership before private image operations. Image downloads
use authenticated API calls rather than public filesystem paths.

## Configuration and running locally (Windows PowerShell)

### 1. Prepare PostgreSQL

Start PostgreSQL and restore the existing Paintbench database/schema and
catalog data if they are not already present. Create or choose a database user
with only the permissions the backend needs. Do not use a production database
superuser account for the app.

### 2. Configure and run Spring Boot

Set these variables in the same PowerShell window used to run the backend:

```powershell
$env:DB_URL = "jdbc:postgresql://localhost:5432/paintbench"
$env:DB_USERNAME = "<your database username>"
$env:DB_PASSWORD = "<your database password>"
$env:JWT_SECRET_BASE64 = "<base64-encoded random secret of at least 32 bytes>"
$env:APP_STORAGE_DIR = "C:\paintbench-data\uploads"
```

`DB_URL` defaults to the local development URL shown above. Database username
and password and `JWT_SECRET_BASE64` are required; do not commit real values or
print them in logs. Keep a stable JWT secret between backend restarts so
sessions remain valid. For local deployments, keep `APP_STORAGE_DIR` on a
persistent disk with enough space and back it up separately from PostgreSQL.

The default Spring profile is `dev`; it uses the local database URL and the
`uploads` directory unless overridden. The server listens on the `PORT`
environment variable when provided, and otherwise uses port `8080`.

### Render production environment

Set these variables in the Render service environment. Do not commit their
values to the repository:

| Variable | Purpose |
|---|---|
| `SPRING_PROFILES_ACTIVE=prod` | Explicitly activates the production profile; the default profile remains `dev`. |
| `DB_URL` | Neon PostgreSQL JDBC URL. Username and password should be supplied separately. The production profile requires PostgreSQL SSL. |
| `DB_USERNAME` | Neon database role used by the backend. Use a least-privilege role. |
| `DB_PASSWORD` | Password for `DB_USERNAME`; store it as a Render secret. |
| `JWT_SECRET_BASE64` | Base64-encoded JWT signing key that decodes to at least 32 bytes. Keep it stable across restarts and store it as a Render secret. |
| `APP_STORAGE_DIR` | Writable directory used by the current filesystem image storage. |
| `PORT` | Port supplied by Render; Spring Boot falls back to `8080` when it is absent. Normally Render manages this value. |

The current filesystem image storage is temporary on Render: files may be lost
when an instance restarts, is redeployed, or runs on another instance. Do not
use it for permanent user uploads. Cloudflare R2 storage is planned for a later
stage. Render should terminate HTTPS for the service; use the HTTPS API URL in
release clients.

The restored Neon database already has Flyway history through version 4.
Hibernate remains in `validate` mode, and the existing Flyway configuration
has not been changed. Confirm the restored history before starting the service;
do not remove or edit migrations that have already been applied.

Brand logos already live in `backend/uploads/brand-logos`. If you choose a
different storage root, copy that `brand-logos` directory into the new root.

Then start the API:

```powershell
Set-Location .\backend
.\mvnw.cmd spring-boot:run
```

The default server port is `8080`. Open `http://localhost:8080/api/health` on
the development computer to check availability.

### 3. Run Flutter on Android

For the Android emulator, the host computer is reached at `10.0.2.2`:

```powershell
flutter pub get
flutter run -d emulator-5554 --dart-define=API_BASE_URL=http://10.0.2.2:8080
```

For a physical Android device, use the development computer's LAN IP address
instead of `10.0.2.2`; both devices must be on a network that permits the
connection, and the computer firewall must allow the backend port. The base URL
is defined once in `lib/app/backend_config.dart` and can be overridden at build
time with `--dart-define=API_BASE_URL=...`.

The Android debug manifest allows cleartext HTTP for local development. Use an
HTTPS backend URL for release deployments; do not expose the development
database or an HTTP backend to the public internet. Release mode requires
`API_BASE_URL` to be set to an absolute HTTPS URL and rejects URLs containing
credentials. The Render URL is supplied at build time, not stored in the app.

### 4. Tests and builds

From the Flutter project root:

```powershell
flutter test
flutter analyze
flutter build apk --debug --dart-define=API_BASE_URL=http://10.0.2.2:8080
flutter build apk --release --dart-define=API_BASE_URL=https://your-render-service.onrender.com
```

Replace `your-render-service.onrender.com` with the actual Render service
hostname. No credentials or secrets belong in `API_BASE_URL`.

From `backend/`, with the database environment variables configured:

```powershell
.\mvnw.cmd test
```

## Current limitations

- The backend requires the restored Paintbench application schema; it is not an
  empty-database provisioning tool.
- Existing project images from the former cloud storage were intentionally not
  migrated. New uploads use the configured filesystem directory.
- A physical-device network test depends on a reachable development computer,
  LAN configuration, firewall rules, and a device; automated tests and Android
  emulator builds do not prove that every external network setup works.
- Filesystem storage is local to the backend host. For a multi-instance
  deployment, all instances would need access to the same persistent storage,
  which is outside this project's current scope.
