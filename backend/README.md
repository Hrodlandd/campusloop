# CampusLoop backend

CampusLoop is a Spring Boot REST API for student listings, JWT authentication, and item requests. The API uses PostgreSQL in development and stores passwords as BCrypt hashes. Listing photos can be uploaded as PNG or JPEG files and are stored on the server.

## Run locally

Use Java 21 and PostgreSQL. Create a database named `campusloop`, then set the connection variables before starting. `SPRING_DATASOURCE_PASSWORD` is required; the application does not supply a default password. `.env.example` lists supported environment variable names for reference (Spring Boot does not load that file automatically).

```powershell
Set-Location .\backend
$env:SPRING_DATASOURCE_URL = "jdbc:postgresql://localhost:5432/campusloop"
$env:SPRING_DATASOURCE_USERNAME = "postgres"
$env:SPRING_DATASOURCE_PASSWORD = "<your-local-database-password>"
.\mvnw.cmd spring-boot:run
```

Without `JWT_SECRET`, local runs generate a temporary signing key, so tokens stop working after the application restarts. For persistent local tokens, set `$env:JWT_SECRET = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))` before starting. The `prod` profile requires `JWT_SECRET`, a private Base64-encoded key containing at least 32 bytes. The database URL and username have local-development defaults; provide the database password in every environment. Database schema updates are managed by Hibernate for this project prototype.

## API

Public routes:

| Method | Path | Purpose |
|---|---|---|
| POST | `/api/auth/register` | Register and receive an access token |
| POST | `/api/auth/login` | Sign in and receive an access token |
| GET | `/api/listings` | Search and filter available listings |
| GET | `/api/listings/{id}` | View listing details |

Send the returned token on protected routes as `Authorization: Bearer <accessToken>`. Public registrations receive the `USER` role. Administrators receive the `ADMIN` role and can access administrative endpoints.

| Method | Path | Purpose |
|---|---|---|
| GET, PATCH | `/api/users/me` | Read or update the signed-in profile |
| POST, DELETE | `/api/users/me/profile-image` | Upload or remove the signed-in user's profile picture |
| GET | `/api/users/me/followed` | List followed listings that are still active |
| POST, DELETE | `/api/users/me/followed/{listingId}` | Follow or unfollow a listing |
| GET | `/api/users/{id}/profile-image` | Read a profile picture through the controlled image endpoint |
| GET, POST | `/api/listings` | Browse listings or create a listing |
| GET, PUT, DELETE | `/api/listings/{id}` | View, edit, or delete a listing |
| GET | `/api/listings/mine` | List the signed-in user's listings |
| POST | `/api/listings/{id}/requests` | Request an available listing |
| GET | `/api/users/me/requests/sent` | View sent requests |
| GET | `/api/users/me/requests/received` | View incoming requests |
| POST | `/api/requests/{id}/accept` | Accept a pending request |
| POST | `/api/requests/{id}/decline` | Decline a pending request |
| POST | `/api/requests/{requestId}/confirm-close` | Confirm closure; closes only after both participants confirm |
| GET | `/api/requests/{id}/chat` | Read chat after the request is accepted |
| POST | `/api/requests/{id}/messages` | Send a message in an accepted request chat |
| GET | `/api/admin/overview` | (Admin) View user and published-listing totals |
| GET | `/api/admin/listings` | (Admin) Browse all listings, including archived ones |
| GET | `/api/admin/listings/{id}` | (Admin) Inspect a listing |
| DELETE | `/api/admin/listings/{id}` | (Admin) Archive a listing with a required reason |
| GET | `/api/admin/listings/{id}/history` | (Admin) Read moderation history |
| GET | `/api/admin/users` | (Admin) List users and ban status |
| POST | `/api/admin/users/{userId}/ban` | (Admin) Ban a user and invalidate their active tokens |
| POST | `/api/admin/users/{userId}/unban` | (Admin) Restore a banned user's access |

Listing search accepts `keyword`, `category`, `condition`, `transactionType`, `status`, `page`, `size`, and `sort` query parameters. Enum values are the uppercase names defined in the API responses. Sale listings require a positive price; free and exchange listings do not accept a price. Create and update listing forms accept an optional PNG or JPEG photo up to 5 MB; uploaded images are served from `/uploads/` and saved in the stable local upload directory by default. Set `UPLOAD_DIR` to an absolute persistent directory when deploying the backend. New external image URLs are not accepted.

Listings from completed exchanges are retained indefinitely, hidden from public search, and visible in the admin listing view as read-only archived records. Admins cannot archive or modify a completed listing.

The React app has a separate Categories page; category counts and category listings use the backend's category-filtered, paginated listing search rather than filtering all listings in the browser.

The API is stateless and expects bearer tokens in the Authorization header. The React app keeps tokens in memory and clears them on logout. If authentication is later moved to cookies, enable CSRF protection.

Chats are tied to an accepted exchange request. Only its requester and listing owner can read or send messages; messages are limited to 2,000 characters.

### Bootstrap staff accounts

The application can create an initial admin and/or moderator at startup. In IntelliJ, add the relevant values to the Run Configuration's environment variables (use private passwords of 12–72 characters and no more than 72 UTF-8 bytes):

```text
ADMIN_EMAIL=admin@example.com
ADMIN_PASSWORD=<private password>
ADMIN_FULL_NAME=CampusLoop Admin
MODERATOR_EMAIL=moderator@example.com
MODERATOR_PASSWORD=<private password>
MODERATOR_FULL_NAME=CampusLoop Moderator
```

Set either the admin or moderator pair, or both. Student and moderator accounts use an `@iitu.edu.kz` email; the admin bootstrap account is the only exception. The matching account is created only if that email does not exist; an existing account with the same role is left unchanged, while an email already assigned to a different role stops startup rather than silently elevating privileges. Never put real passwords in source control. Admin moderation actions are restricted to the `ADMIN` role.

Students can update a short profile bio and upload a PNG/JPEG profile picture (maximum 5 MB). Profile image files are stored outside static resource directories under `PROFILE_IMAGE_DIR` and are served through an application endpoint. Profile names and university email addresses cannot be changed through profile updates.

### Database migrations

The production schema is managed by Flyway. Existing non-empty databases are baselined at version 1 and then receive subsequent migrations; new databases run all migrations in order. Existing moderator accounts are converted to regular user accounts. **Back up the production database before the first deployment with Flyway enabled.** For example, use `pg_dump --format=custom --file=campusloop-before-flyway.dump --dbname=campusloop --host=localhost --username=postgres` with PostgreSQL client tools configured for your environment; pg_dump prompts for the database password when needed. The Hibernate schema mode is `validate`, not `update`.

### Storage directories

Local runs store listing images under `%USERPROFILE%\.campusloop\uploads` and profile images under `%USERPROFILE%\.campusloop\profile-uploads`, regardless of the working directory. The default CORS allowlist includes the standard Vite origins `http://localhost:5173` and `http://127.0.0.1:5173`. With the `prod` profile, `UPLOAD_DIR` and `PROFILE_IMAGE_DIR` are required and must be absolute paths. For a separately hosted frontend, set `CORS_ALLOWED_ORIGINS` to a comma-separated list of exact frontend origins (for example `https://campus.example.edu`); wildcard origins are not accepted.

Registration is rate-limited per client IP. Local runs allow 20 registrations per hour by default; the `prod` profile allows 3 per hour by default. Override either value with `AUTH_REGISTRATION_LIMIT_PER_HOUR` when configuring the deployment.

If upgrading from an older checkout, copy existing files from each of these possible locations into the corresponding new directory, preserving filenames: repository-root `uploads` and `profile-uploads`, and `backend\uploads` and `backend\profile-uploads`. Do this before starting the new version so existing `/uploads/<filename>` references and profile image records continue to resolve. Example PowerShell commands (skip any source folder that does not exist):

```powershell
$listingTarget = Join-Path $HOME ".campusloop\uploads"
$profileTarget = Join-Path $HOME ".campusloop\profile-uploads"
New-Item -ItemType Directory -Force $listingTarget, $profileTarget | Out-Null
foreach ($source in @(".\uploads", ".\backend\uploads")) {
    if (Test-Path $source) { Copy-Item "$source\*" $listingTarget -Recurse -Force }
}
foreach ($source in @(".\profile-uploads", ".\backend\profile-uploads")) {
    if (Test-Path $source) { Copy-Item "$source\*" $profileTarget -Recurse -Force }
}
```

## Run the React frontend

In another terminal, with the backend running:

```powershell
Set-Location ..\frontend
npm.cmd install
npm.cmd run dev
```

Open the Vite URL shown in the terminal. The development server proxies `/api` requests to `http://localhost:8080`. For a separately hosted frontend, set `VITE_API_URL` to the backend origin before building. The frontend keeps the access token in the current tab's session storage and restores the session after a page refresh until the token expires.
