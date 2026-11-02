# TripPact

**Plan group trips in one place.**

TripPact is a web app that helps university students and friends organize trips together. Instead of juggling Google Docs for itineraries, group chats for packing lists, and Splitwise for costs, TripPact brings everything into a single browser-based tool.

## Project Abstract

Planning a group trip can be stressful when everyone has different schedules, preferences, and responsibilities. Keeping track of shared expenses, deciding on activities, and organizing what everyone needs to bring can become difficult when information is spread across different apps.

TripPact aims to make group travel easier by combining trip planning, expense splitting, packing lists, activity voting, and weather forecasts into one platform. Users can create shared trips, invite friends, and work together to organize their vacation. The web application is designed to save time, reduce confusion, and make planning more enjoyable for everyone.

## Why TripPact?

| Problem with the usual tools | How TripPact fixes it |
| --- | --- |
| Google Docs itineraries have no interactive voting | Collaborative voting board for activities, destinations, and plans |
| Group chats lead to duplicate items and forgotten necessities | Shared packing list the whole group can see and claim items from |
| Free expense trackers don't convert foreign currencies alongside the itinerary | Live multi-currency expense splitting |
| Checking the weather means switching apps | Built-in weather forecast for your destination |

## Problems and Existing Solutions
Most groups currently use a mix of Google Docs, spreadsheets, messaging apps, and expense trackers to plan vacations. While these tools work individually, switching between them can be inconvenient and important information can get lost.

Apps like Splitwise help with shared expenses, while Wanderlog offers collaborative itineraries and other travel planning tools. However, TripPact aims to focus on group coordination by combining activity voting, packing responsibilities, currency conversion, and weather-based packing suggestions in one place.

## Features

TripPact will have five main epics. Each one focuses on a different part of planning a group vacation.

### 1. User Authentication & Trip Rooms

Users can create an account, log in, and create or join shared trips. Each trip will have its own room containing the group's itinerary, packing list, expenses, and weather information. Members can join using a trip code or invitation link, making it easy to organize multiple trips with different groups.

### 2. Shared Packing & To-Do List

Group members can create a shared packing list, add items, and claim responsibility for bringing them. For example, one person can claim the tent while another brings the first-aid kit. Members can also add tasks such as booking accommodation or buying tickets and mark them as completed. This helps avoid duplicate items and forgotten responsibilities.

### 3. Multi-Currency Expense Splitter

Users can record shared expenses, select who paid, and choose who should split the cost. TripPact will calculate how much each person owes and keep track of the group's balances. The Frankfurter API will be used to convert expenses made in foreign currencies into Canadian dollars, making it easier to split costs when travelling internationally.

### 4. Itinerary & Activity Voting

Group members can suggest activities, choose dates, and vote on what they want to do. For example, if some members want to visit a museum while others prefer an amusement park, everyone can vote before making a decision. Selected activities can then be added to a shared daily itinerary so the group can keep track of their plans.

### 5. Destination Weather & Packing Advisor

TripPact will display weather forecasts for the group's destination using the Open-Meteo API. Based on temperature and precipitation, the app will also suggest useful items to pack. For example, rainy weather might trigger a reminder to bring an umbrella, while colder temperatures could suggest bringing a jacket. Forecast-based suggestions will be available when the trip dates are within the API's forecast range.

## API Integration

TripPact will use two external REST APIs to support its main features. Both APIs provide data through HTTP/HTTPS requests in JSON format and can be integrated with our Spring Boot backend.

**Frankfurter API:** Provides foreign exchange reference rates that TripPact will use to convert expenses into Canadian dollars. The API is free and does not require registration or an API key. This will support our multi-currency expense splitter without having to maintain exchange-rate data ourselves.

Documentation: https://frankfurter.dev/

**Open-Meteo API:** Provides weather forecasts based on a destination's coordinates, including temperature and precipitation. TripPact will use this information to display destination weather and suggest packing items. The API offers free non-commercial access without requiring an API key. We will also need to determine the coordinates of each destination to retrieve its forecast.

Documentation: https://open-meteo.com/en/docs

## Team Organization

Our group consists of five members, with each person taking responsibility for one of TripPact's main features. This gives everyone a clear area to work on while allowing us to collaborate on shared components and testing. We will use GitHub to manage our code and track individual contributions, and Discord to communicate and coordinate meetings.

We plan to meet regularly to discuss progress, solve problems, and make sure our features work together.

## First Group Meeting

**Date:** October 17, 2026

**Meeting Format:** Discord

During our first meeting, we introduced ourselves and discussed our programming experience, strengths, and interests. We brainstormed possible project ideas and decided to create TripPact because we wanted to build something practical that could make planning vacations with friends easier.

We agreed on five main features: user authentication and trip rooms, shared packing and to-do lists, multi-currency expense splitting, itinerary and activity voting, and destination weather recommendations. We also selected Frankfurter and Open-Meteo as our external APIs.

Based on our experience and interests, we divided the features among our five members. We also discussed setting up the GitHub repository, deploying the initial Spring Boot application on Render, and using Discord for communication.

**Assigned Responsibilities:**

Each group member will take responsibility for one major feature of TripPact, along with a general development role based on their interests and strengths.

- **Jad (Backend):** Epic 1 – User Authentication & Trip Rooms. Responsible for user login, account creation, and creating or joining shared trips.
- **Joseph (Editor):** Epic 2 – Shared Packing & To-Do List. Responsible for creating shared checklists where members can claim items, assign tasks, and track completion.
- **Tony (API):** Epic 3 – Multi-Currency Expense Splitter. Responsible for tracking shared expenses, calculating balances, and integrating the Frankfurter API for currency conversion.
- **Tom (Frontend):** Epic 4 – Itinerary & Activity Voting. Responsible for allowing users to propose activities, vote on suggestions, and organize daily itineraries.
- **Jake (DevOps):** Epic 5 – Destination Weather & Packing Advisor. Responsible for integrating the Open-Meteo API, displaying weather forecasts, and providing packing recommendations.

While each member has an assigned feature, we will also work together on testing, integration, and other tasks throughout development.

For our next meeting, we plan to research how to approach and implement our assigned features, review our setup progress, and discuss how the different features will work together. We will also identify potential challenges and decide on our first development tasks.

## Tech Stack

- Java 25
- Spring Boot 4.1.1
- Maven
- Docker

## Getting Started

### Prerequisites

- JDK 25
- Maven 3.9+ (or use the included Maven wrapper)
- Docker (optional, for containerized runs)

### Run locally

```bash
git clone https://github.com/fntmz/trippact
cd trippact
./scripts/run-local.sh
```

The app will be available at [http://localhost:8080](http://localhost:8080).

### Build a JAR

```bash
./mvnw clean package
java -jar target/*.jar
```

### Run with Docker

```bash
docker build -t trippact .
docker run -p 8080:8080 trippact
```

## Configuration

Settings live in `src/main/resources/application.properties`. Any API keys or secrets (for example, for weather or currency data) should be supplied through environment variables rather than committed to the repo.

## Project Structure

```
trippact/
├── src/
│   ├── main/
│   │   ├── java/com/trippact/
│   │   └── resources/
│   └── test/
├── Dockerfile
├── pom.xml
└── README.md
```

## Contributing

1. Fork the repo
2. Create a feature branch (`git checkout -b feature/your-feature`)
3. Commit your changes
4. Push to your branch and open a pull request

## Jad's Local Epic 1 Prototype

This branch provides a local implementation of registration, email/password login,
logout, user/admin views, and trip rooms. Tom's Thymeleaf frontend and CSS are integrated
with Jad's authentication, validation, and trip membership backend. Jake's PostgreSQL
connection configuration is available through an optional `postgres` profile. The other
four epics are not implemented here. Local H2 development needs no shared database.

### Start and stop

Run:

```bash
./scripts/run-local.sh
```

The launcher selects JDK 25 from `JAVA_HOME`, a registered macOS installation, an ignored
project-local SDK (`.local/jdk-25/Contents/Home` on macOS or `.local/jdk-25` on Linux),
or the Java installation on PATH. It does not change your global Java settings.
The project-local SDK is not committed or supplied by cloning the repo. If no JDK 25 is
available, the launcher explains what to install rather than attempting startup with Java 21.

For Maven commands with the same JDK selection, use:

```bash
./scripts/mvn-java25.sh --version
./scripts/mvn-java25.sh test
./scripts/mvn-java25.sh clean package
```

`UnsupportedClassVersionError` mentioning class version **69** versus **65** means Java 25
classes are being launched with Java 21. Use the launcher above, or set `JAVA_HOME` to JDK 25
before using `./mvnw` directly. In an IDE, select JDK 25 for both the project and Maven runner.
Maven also checks the JDK version before compilation/startup so cached classes cannot hide
a runtime mismatch.

Open [http://localhost:8080](http://localhost:8080). The script enables the `local` profile
and explicitly binds to `127.0.0.1`, overriding the root configuration's deployment binding.
It also pins the H2 URL, driver, and credentials so exported PostgreSQL connection variables
cannot switch this launcher to a shared database.
Stop it with Ctrl+C. If port 8080 is busy, use `PORT=8081 ./scripts/run-local.sh`.

Alternatively, after `./mvnw clean package`, with no exported `SPRING_DATASOURCE_*` variables:

```bash
java -jar target/trippact-0.0.1-SNAPSHOT.jar --spring.profiles.active=local --server.address=127.0.0.1
```

The `local` profile is required for the persistent test database and seeded admin. Starting
without it uses an ephemeral embedded database and does not seed the demo admin. These
settings and credentials are for local testing. Use the separate `postgres` profile for
PostgreSQL; it does not create the local demo admin.

### Test accounts and permissions

| Type | Email | Password | Landing page |
| --- | --- | --- | --- |
| Local demo admin | `admin@trippact.local` | `TripPactDemo123!` | `/admin` |
| Regular user | Register your own test email | Choose your own test password | `/dashboard` |

Registration collects display name, email, password, and password confirmation. Emails
are trimmed and lowercased, and cannot be reused. Passwords require at least eight characters
and at most 72 UTF-8 bytes; passwords are stored as BCrypt hashes. Password fields are
never repopulated after a validation error. Public registration always creates a `USER`,
even if the request includes an admin role.

The admin overview lists users and trip summaries without editing controls, password hashes,
or invitation codes. Admins can use **My trips** to create or join trips, but still need
membership to open any trip room. Trip creators are `ORGANIZER`s; joining users are `MEMBER`s.
Only the organizer's room view includes the invitation code/link. Repeated joins are safe.
Organizers can edit the destination or delete their room after a confirmation page.
Members can leave a room; organizers must delete their room instead of leaving it.
Room settings are protected on the server, including when a member or admin crafts a request.

The admin seed runs only under the `local` profile and only creates the account if its email
does not already exist. Restarting does not reset passwords or promote existing accounts.

### Browser routes and form fields

| Method | Route | Fields / behavior |
| --- | --- | --- |
| GET | `/register` | Registration form |
| POST | `/register` | `displayName`, `email`, `password`, `passwordConfirmation` |
| GET | `/login` | Login form; generic credential errors |
| POST | `/login` | `email`, `password`; establishes a session and changes its ID |
| POST | `/logout` | Invalidates the session and clears the session cookie |
| GET | `/dashboard` | Your trips, create form, join form |
| GET | `/admin` | Read-only overview; requires `ADMIN` |
| POST | `/trips` | `name`, `destination`; creates the trip and organizer membership |
| GET | `/trips/{id}` | Trip details and members; requires membership |
| GET | `/join/{code}` | Invitation confirmation; login required; does not join automatically |
| POST | `/trips/join` | `code`; joins once and redirects to the room |
| POST | `/trips/{id}/destination` | `destination`; organizer only |
| GET | `/trips/{id}/delete` | Organizer-only confirmation page; does not delete anything |
| POST | `/trips/{id}/delete` | Deletes the room and its memberships; organizer only |
| POST | `/trips/{id}/leave` | Removes your membership; members only |

Every POST requires the session's CSRF token. Thymeleaf adds it to the browser forms
automatically. HTTP clients must fetch a form first and submit its hidden `_csrf` field
with the same session cookie. Authentication uses an HttpOnly, SameSite=Lax session cookie;
sessions expire after 30 minutes of inactivity. Invitation links survive the login flow,
so a logged-out invitee returns to the confirmation page after logging in. When a new
invitee registers first, they can then log in in the same browser session to continue.

### Manual walkthrough

1. Register a regular user and log in. Create a trip with a name and destination.
2. Copy its invitation code or the address of the invitation link, then log out.
3. Register a second user. Open the invitation link while logged out, log in, and confirm
   joining. Check that both users appear in the room and joining again adds no duplicate.
4. Log in as the demo admin. Check the user/trip overview. A trip room is inaccessible
   until this account also joins it through its code or invitation.
5. As a regular user, visit `/admin` and confirm access is denied. As an unrelated user,
   visit another trip's room URL and confirm it is unavailable.
6. Log out and verify protected pages require login. Stop and restart the app, then verify
   accounts, trips, and memberships are still present. You will need to log in again.
7. As the organizer, edit the destination and verify members see the update. As a member,
   leave the room and verify it disappears from your dashboard and is no longer accessible.
8. Rejoin using the invitation. As the organizer, open **Delete room**, cancel once to
   verify nothing changes, then confirm deletion on a disposable test room. Verify the room
   disappears for everyone and its invitation is no longer valid.

### Frontend integration

The frontend incorporates Tom's branch through commit `458956b`, including the auth-page
layout, responsive dashboard cards, trip room layout, and `auth.css` / `dashboard.css`.
The shared header, admin overview, invitation, error, and deletion confirmation pages use
the same styling. The room page is now `room.html`.

Templates use the existing `/trips` endpoints, `displayName`, password confirmation,
Spring Security session, and backend validation messages. Logout remains a CSRF-protected
POST. Room pages use the current member's trip role rather than a separate `session.user`.
The controls for the other four epics are visibly disabled until their features are ready.

Bootstrap 5.3.3 CSS is served locally from `static/css/vendor/bootstrap.min.css` under
its MIT license. Roboto is requested from Google Fonts with system-font fallbacks.
Database settings, account roles, password hashing, and existing invitation URLs are retained.

### Local database and reset

The file database lives at `.local/trippact.mv.db`, relative to the project root. `.local/`
is ignored by Git and is not shared with other branches. H2's browser console is disabled.
Only run one app instance against this file at a time.

To reset **only this disposable prototype's data**, stop the app and delete
`.local/trippact.mv.db` and `.local/trippact.trace.db` if present. Restarting creates an
empty database and the demo admin again. Hibernate's `update` schema setting is a local
prototype convenience; it is not a shared-database migration strategy.

### PostgreSQL configuration

The `postgres` profile adapts Jake's environment-based database settings without including
the credentials committed on his branch. It uses the PostgreSQL JDBC driver managed by
Spring Boot. It reads the following variables from the environment or an optional root `.env`:

- `SPRING_DATASOURCE_URL`: a JDBC URL such as `jdbc:postgresql://localhost:5432/trippact`.
- `SPRING_DATASOURCE_USERNAME`: the PostgreSQL user.
- `SPRING_DATASOURCE_PASSWORD`: that user's password.

Copy `.env.example` to `.env` and replace the placeholders. Values use Java-properties
syntax, without `export` or shell quotes. Do not commit `.env`; it and `.env.*` are ignored,
with `.env.example` kept as the safe template. The `.env` file is loaded only by the
`postgres` profile. Environment variables take precedence over values in the file.
For Render, use the external PostgreSQL host and add `?sslmode=require` to the JDBC URL.

With JDK 25, start a local web instance connected to that database:

```bash
./scripts/run-postgres.sh
```

For a packaged app, supply the same connection variables or `.env`, then run:

```bash
java -jar target/trippact-0.0.1-SNAPSHOT.jar --spring.profiles.active=postgres --server.address=127.0.0.1
```

PostgreSQL startup uses Hibernate `validate`: it checks the existing tables and stops if
they do not match the JPA models. It does not create or alter the schema automatically.
For an **empty, intended TripPact database**, the explicit initialization script is
`src/main/resources/db/postgres/schema.sql`. Run it once using your normal PostgreSQL
connection settings, for example:

```bash
psql -v ON_ERROR_STOP=1 -f src/main/resources/db/postgres/schema.sql
```

Set the normal `PGHOST`, `PGPORT`, `PGDATABASE`, `PGUSER`, and `PGPASSWORD` variables for
that `psql` command; it does not read the Spring `.env` file. Check existing tables before
initializing a shared database. The script is transactional, creates only the three app
tables and their constraints/indexes, and is never run automatically by the app.

### Tests against PostgreSQL

The same authentication, frontend, and trip tests can run against real PostgreSQL. With
JDK 25, Python 3, and the PostgreSQL tools (`initdb`, `pg_ctl`, `createdb`) on PATH:

```bash
python3 scripts/test-postgres.py
```

The script creates a disposable PostgreSQL cluster on a random loopback port, runs the
tests and package build, then stops the server and removes its data. It never uses the
shared database or `.env`. Results are saved in `target/postgres-tests.log`.
The test-only URL override accepts only loopback databases named `trippact_test_...`.

### Automated checks

With JDK 25:

```bash
./mvnw test
./mvnw clean package
```

Default tests explicitly enable the `test` profile and pin an in-memory H2 database,
even if datasource variables are exported in the shell. They never use the `.local/`
database, shared connection settings, or demo seed. Coverage includes validation, email normalization,
password hashing, role escalation attempts, real login/logout sessions, CSRF, dashboard
authorization, invitation confirmation, concurrent/repeated joining, membership isolation,
escaped user-supplied text, organizer-only settings, deletion confirmation, leaving a room,
and the rendered forms used by Tom's frontend.
