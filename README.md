# TripPact

**Plan group trips in one place.**

TripPact is a web app that helps university students and friends organize trips together. Instead of juggling Google Docs for itineraries, group chats for packing lists, and Splitwise for costs, TripPact brings everything into a single browser-based tool.

## Why TripPact?

| Problem with the usual tools | How TripPact fixes it |
| --- | --- |
| Google Docs itineraries have no interactive voting | Collaborative voting board for activities, destinations, and plans |
| Group chats lead to duplicate items and forgotten necessities | Shared packing list the whole group can see and claim items from |
| Free expense trackers don't convert foreign currencies alongside the itinerary | Live multi-currency expense splitting |
| Checking the weather means switching apps | Built-in weather forecast for your destination |

## Features

- **Voting board:** propose options and let the group vote on them
- **Packing list:** shared list to avoid duplicates and missed essentials
- **Expense splitting:** track who paid what and split costs across multiple currencies with live conversion
- **Weather forecast:** see conditions for your trip dates and location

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
git clone https://github.com/<your-username>/trippact.git
cd trippact
./mvnw spring-boot:run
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

## Authentication

`AuthController` checks login credentials through `AccountService` and stores a password-free user in `HttpSession` with `session.setAttribute("user", user)`. Controllers read it with `session.getAttribute("user")`, and templates can read `${session.user}`. Login changes the session ID; logout invalidates the session and clears the `JSESSIONID` cookie. Sessions expire after 30 minutes of inactivity. Both account roles use `/dashboard`.

`SecurityConfig` contains the shared session and form-token checks: protected pages require `session.user`, admin URLs require the admin role, and POST forms must include `<input type="hidden" name="_csrf" th:value="${csrfToken}">`. Missing or incorrect tokens are rejected. Login, registration, CSS, and the error page are public. The only Spring Security dependency is `spring-security-crypto`, used for BCrypt password hashing; authentication uses `HttpSession` directly.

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

## License

Add a license of your choice here (e.g. MIT).
