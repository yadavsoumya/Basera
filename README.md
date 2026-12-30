# Basera

Live: https://basera-phi.vercel.app

Find hostels near you and see free beds before visiting. Built with Java, Spring Boot, Thymeleaf and PostgreSQL + PostGIS on Supabase. See [PLAN.md](PLAN.md).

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

To start with made-up hostels, run this instead. It adds them only if there are no hostels yet. Use it on a development database, not the live one.

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

## Test

Uses only the test database. The browser test uses Microsoft Edge.

```powershell
.\mvnw.cmd test
```

## Deploy

Vercel builds the app from `Dockerfile.vercel`. Add the lines from `.env` to the Vercel project's environment variables, except the `TEST_` ones, plus `BASE_URL` with the live address. For a public launch also set `MAP_TILE_URL` to a hosted map provider.

## Places from OpenStreetMap

`src/main/resources/map-places.tsv` holds hotels, hostels and flats in and around India that may not be on Basera (latitude, longitude, type, name, phone). It is © OpenStreetMap contributors, under the [Open Database License](https://www.openstreetmap.org/copyright), and was downloaded on 25 December 2026. To refresh it, run this query on an [Overpass](https://overpass-turbo.eu) server, a few degrees at a time, and rebuild the file:

```
nwr[tourism~"^(hotel|motel|guest_house|hostel|apartment)$"][name];out center;
```
