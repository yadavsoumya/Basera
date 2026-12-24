# Basera

Find hostels near a college and see free beds before visiting. Built with Java, Spring Boot, Thymeleaf and PostgreSQL + PostGIS on Supabase. See [PLAN.md](PLAN.md).

## Set up once

Needs JDK 17 or newer. Docker is not needed.

1. Create two Supabase projects in the Mumbai region, one for the app and one for tests. In each, turn off the Data API in the project's API settings.
2. Copy `.env.example` to `.env` and fill in both databases. Git ignores `.env`.
3. For photos: create a **private** Storage bucket named `hostel-photos`, create S3 access keys, and fill in the `STORAGE_` lines.
4. For password reset emails: fill in the `MAIL_` lines.
5. For the first admin: fill in `ADMIN_EMAIL` and `ADMIN_PASSWORD`, start the app once, then remove both.

## Run

```powershell
.\mvnw.cmd spring-boot:run
```

Open http://localhost:8081. The app creates its own tables.

To start with made-up colleges and hostels, run this instead. It adds them only if there are no colleges yet. Use it on a development database, not the live one.

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Real colleges are added in the Supabase SQL editor:

```sql
insert into colleges (name, city, latitude, longitude) values ('College name', 'City', 28.6890, 77.2100);
```

## Test

Uses only the test database. The browser test uses Microsoft Edge.

```powershell
.\mvnw.cmd test
```

## Deploy

Vercel builds the app from `Dockerfile.vercel`. Add the lines from `.env` to the Vercel project's environment variables, except the `TEST_` ones, plus `BASE_URL` with the live address. For a public launch also set `MAP_TILE_URL` to a hosted map provider.
