# Basera: build plan

Anyone can find hostels, hotels and flats near them and see how many beds are free before they visit.

## 1. The problem to get right

Pushing a number to a screen instantly is easy. Keeping that number **true** is hard, because beds are filled offline and only the owner knows. If students arrive and the bed is gone, the product has failed, however fast the page updates.

So the design follows three rules:

- **Updating takes one tap.** Owners get large − / + buttons per room type, built for a phone.
- **Every count shows its age**, e.g. "3 beds free, confirmed 2 hours ago".
- **Old counts lose trust.** After 48 hours without confirmation, the page says "Call to confirm" instead of showing a number as fact. Owners can tap "Still correct" to refresh it.

## 2. Users and first version

| User | Can do in version 1 |
|---|---|
| Student (login optional) | Search near their location, filter, view list and map, open a hostel, see live beds, call the owner or get directions. With an account: ask to book a bed, save hostels and see their free beds in one list |
| Owner (login) | Add a hostel with photos and room types, update free beds, confirm counts, accept or decline booking requests |
| Admin (login) | Approve or reject hostels before they become public |

Filters: type of place (hostel, hotel or flat), distance, maximum price, boys / girls / co-ed, room sharing, "has free beds".

**Left for later:** online payment, reviews, chat, SMS or WhatsApp reminders, native mobile app.

## 3. Tech stack (Java)

| Part | Choice | Why |
|---|---|---|
| Language | Java 17 (LTS) | Supported by Spring Boot 4. The JDK 22 on this PC can build it. Moving to a newer LTS later is a one-line change in `pom.xml` |
| Framework | Spring Boot 4 (current stable release) | The standard Java web framework; includes the web server |
| Build | Maven, through the included `mvnw` wrapper | No separate Maven install needed |
| Pages | Thymeleaf | HTML is built on the server in Java, so there is no React or Node project |
| Styling | Bootstrap, added as a Maven WebJar | Mobile-ready components without npm |
| Database | PostgreSQL + PostGIS, hosted on Supabase | Online, so nothing to install. PostGIS finds hostels "within 3 km". Supabase is used only for the database and photo files |
| Database access | Spring Data JPA (Hibernate) | Java classes map to tables; the distance search is one native SQL query |
| Database changes | Flyway | Versioned SQL files create the tables the same way everywhere |
| Live updates | The page asks for new counts every 15 seconds | Works however many copies of the app Vercel runs; no open connections to manage |
| Login and roles | Spring Security + Spring Session JDBC | Email and password, hashed with BCrypt. Logins are kept in the database, so they survive app restarts |
| Email | Spring Mail, sending through an SMTP provider | Password reset links. Spring Mail only sends; it needs an email account or service, chosen in step 15 |
| Form validation | Jakarta Bean Validation | Checks every form on the server |
| Photos | Supabase Storage, through the AWS SDK for Java | Files saved inside the app on Vercel do not last |
| Map | Leaflet + OpenStreetMap data | Free to start. Use a hosted tile provider at launch, as OSM's public tiles are not meant for heavy production use. The search page also shows unlisted hotels, hostels and flats from a copy of OSM data kept in the app |
| Tests | JUnit, Playwright for Java | Database tests run against a separate Supabase test project, never the real data |
| Version control | Git | Already set up |
| Hosting | Vercel, from a `Dockerfile.vercel` file | Vercel builds the image on its own servers, so your PC does not need Docker. This Vercel feature is in beta |

**What is not Java:** browsers cannot run Java, so pages still use HTML, CSS and two small JavaScript files: one draws the map, one updates the bed count. All business logic, security and data handling is Java.

## 4. How it fits together

```
Student browser ── open page ─────────────> Spring Boot ──> Supabase
       └───────── every 15 s: new counts? ─> on Vercel       PostgreSQL + PostGIS
Owner browser ─── tap − / + ──────────────>                  photo storage
```

The code has three layers:

- **Controller**: receives requests and picks the page.
- **Service**: holds the rules, such as ownership checks and the 48-hour rule.
- **Repository**: reads and writes the database.

"Real time" here means a change shows on open pages within about 15 seconds. Pages stop asking while the tab is hidden and ask again at once when the student returns.

**What Vercel means for the design:**

- The app stops after about 5 minutes without traffic. The next visitor waits several seconds while Java starts.
- Several copies may run at once, so nothing important is kept in memory: logins, counts and photos all live in Supabase.
- Requests are limited to 4.5 MB, so photos are limited to 4 MB each and uploaded one at a time. The browser shrinks them first, which also saves Supabase's 5 GB monthly download allowance.
- Each copy uses only a few database connections, through Supabase's session pooler (port 5432). The direct address is IPv6-only on the free plan, and the transaction pooler (port 6543) does not support the prepared statements Hibernate uses.
- The app must listen on port 80 on Vercel, or on the port set in `PORT`.
- Vercel runs in the eastern US by default. Put Vercel and Supabase in the same region, close to the students (Mumbai for India), or every page will be slow.

## 5. Data model

- **users**: `id`, `email`, `password_hash`, `role` (student / owner / admin); students need an account only to book or save hostels
- **saved_hostels**: `user_id`, `hostel_id`
- **bookings**: `user_id`, `room_type_id`, `name`, `phone`, `status` (pending / accepted / declined), `created_at`. A bed is taken only when the owner accepts
- **hostels**: `id`, `owner_id`, `name`, `address`, `type` (hostel / hotel / flat; hotels are priced a night, the others a month), `location`, `gender`, `phone`, `amenities`, `status` (pending / approved / rejected)
- **room_types**: `id`, `hostel_id`, `sharing`, `monthly_rent`, `total_beds`, `available_beds`, `confirmed_at`
- **hostel_photos**: `id`, `hostel_id`, `path`
- **auth_attempts**: `key`, `attempts`, `window_start`, for slowing down repeated logins
- **password_reset_tokens**: `token_hash`, `user_id`, `expires_at`, `used_at`
- **Spring Session tables**: created by a Flyway file, using the SQL that Spring Session provides

Details that matter:

- The database enforces `0 <= available_beds <= total_beds`.
- − / + runs as one atomic update (`available_beds = available_beds - 1`), so two staff tapping together cannot lose a change. It also sets `confirmed_at`, as does "Still correct".
- Java stores plain `latitude` and `longitude`. Postgres generates the PostGIS `location` point from them, with a GiST index, so Java needs no extra mapping library.
- PostGIS goes in Supabase's `extensions` schema, not `public`. It is hard to move later, so this must be right before the first migration runs there.
- We store a free-bed count per room type, not a row for every bed. Individual beds are only needed if students can choose one.

## 6. Pages

| Route | Purpose |
|---|---|
| `/` | Find places near me |
| `/search` | Filters, list and map |
| `/hostels/{id}` | Photos, rent, live beds, call, directions |
| `/hostels/{id}/beds` | Current bed counts, used by the 15-second check |
| `/register`, `/login`, `/forgot-password`, `/reset-password` | Sign-up for students and owners, login, password reset |
| `/hostels/{id}/rooms/{id}/book` | Ask to book a bed (student account needed) |
| `/saved` | A student's bookings and saved hostels |
| `/owner` | My hostels, bed counters and booking requests |
| `/owner/hostels/new`, `/owner/hostels/{id}` | Add and edit a hostel |
| `/admin` | Approval queue |

## 7. Security

Enforced on the server, not only hidden in the interface:

- The public can read only approved hostels, including their photos and bed counts.
- `/owner/**` needs the owner role and `/admin/**` needs the admin role.
- Every owner change also checks that the hostel belongs to the logged-in user.
- Sign-up creates only a student or an owner. The form cannot make an admin or set `status`; the first admin is created during setup.
- Forms use separate input classes, never the database entities, so extra fields are ignored.
- Spring Security's CSRF protection stays on.
- Uploads are limited by type and size and saved under generated names.
- The photo bucket is private. The app checks access and sends each photo itself, so photos of unapproved hostels stay hidden. The storage keys bypass Supabase's own access rules, so they stay on the server.
- Reset links work once, expire after 30 minutes, and are stored only as a hash. "Forgot password" gives the same reply whether or not the email exists.
- Repeated login and reset attempts are slowed down, with the counts kept in the database.
- Supabase's automatic Data API is turned off, so the database is reachable only through our Java code and its checks.
- Passwords and keys come from a private local file or Vercel's environment settings, never from git.

## 8. Build steps

Ticked steps are built and tested on a temporary local database. Work down the rest one at a time. Each **Check** is something to try before moving on.

1. [x] Own git repo, Spring Boot project, Maven wrapper, home page
2. [ ] Create the two Supabase projects, for the app and for tests
3. [x] Move the starter code from local Docker to Supabase: remove `compose.yaml` and the Docker Compose and Testcontainers dependencies, and point tests at the test project
4. [x] Change `V1__enable_postgis.sql` to install PostGIS in the `extensions` schema
5. [x] Update the run and test steps in `README.md`
6. [x] Deploy to Vercel once, connected to Supabase. This tests the riskiest choice, a beta feature, before the app depends on it

    **Check:** the app starts locally and on Vercel, and both connect to the database. If Vercel does not work out, switch to a host that runs a normal Docker image; only the deploy file changes.

7. [x] Flyway tables, bed-limit rule and location index
8. [x] Entities and repositories
9. [x] Demo places in every city, marked "(demo)"

    **Check:** tests prove the distance search and bed limits are correct.

10. [x] Home page: use my location
11. [x] Results list with filters, sorted by distance
12. [x] Map with the same results
13. [x] Hostel page with photos, rent, beds, call and directions

    **Check:** results near a place are correct, and hostels that are not approved never appear.

14. [x] Add Spring Security and Spring Session; sign-up, login, logout
15. [ ] Password reset by email (written and tested with a stand-in mail server; needs a real `MAIL_` account)
16. [x] Hostel form with a draggable map pin
17. [x] Photo upload to Supabase Storage
18. [x] Bed counters: −, + and "Still correct"

    **Check:** an owner can list a hostel and change counts on a phone, and tests prove they cannot edit another owner's.

19. [x] `/hostels/{id}/beds` and the 15-second check, paused while the tab is hidden
20. [x] Confirmation age and the 48-hour "Call to confirm" rule

    **Check:** a tap in one browser shows in another within about 15 seconds, without a refresh.

21. [x] First admin account, created during setup
22. [x] Approval queue with approve and reject

    **Check:** a hostel is public only after approval.

23. [x] Playwright test of the full flow: owner lists, admin approves, student finds, count updates
24. [x] Accessibility and phone check
25. [ ] Hosted map tiles, production keys in Vercel's settings, database backup
26. [ ] Final Vercel deploy

    **Check:** the full flow works on the live URL.

**If time is short:** stop after step 20 and approve hostels by updating `status` directly in the database.

## 9. Risks

| Risk | Response |
|---|---|
| Owners stop updating | One-tap confirm, visible age, 48-hour rule; reminders later |
| No hostels at launch | Start with one area and sign up 10 to 15 nearby hostels in person |
| Fake listings | Admin approval, with a phone call before approving |
| Wrong map pin | Owner drags the pin; admin checks it |
| Slow first visit on Vercel | Fine for a demo. For a real launch, compare hosts that keep Java running |
| Free plan limits | Vercel's free plan is for non-commercial use. Supabase's allows 2 active projects, 500 MB of data and 1 GB of files, pauses a project after a week without use, and has no automatic backups. Check current terms before launch and open the app a day before any demo |
| Vercel's container support is in beta | Deploy early, in step 6, so a problem shows up early |

**Measure first:** the share of listed hostels confirmed in the last 48 hours. If it is low, fix that before adding features.

## 10. Before starting

1. ~~Give Basera its own git repo.~~ Done. It is now separate from the rest of the user folder.
2. **Consider moving the project out of OneDrive**, e.g. to `C:\dev\Basera`. Syncing Maven's `target` folder is slow and can lock files during builds.
3. **Create a free Supabase account and two projects**: one for the app, one for tests. Keep the passwords private; they go in a local file that git ignores.
4. **Create a Vercel account** (needed for the test deploy in step 6).

## Assumptions to confirm

- Launch is around one area or city in India, with rent in ₹.
- "Seat" means a bed in a shared room.
- Anyone can look without an account. Booking needs a student account and is a request the owner accepts; no payment online.
- An approved hostel goes back to pending if its owner changes the name, address or map pin. Rent, photos and bed counts can change freely.
- "Fully Java" means a Java backend with server-rendered pages, with only the small browser scripts listed in section 3.
