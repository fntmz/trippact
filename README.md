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

`AuthController` checks login credentials through `AccountService` and stores a password-free user in `HttpSession` with `session.setAttribute("user", user)`. Controllers read it with `session.getAttribute("user")`, and templates can read `${session.user}`. Login changes the session ID; logout invalidates the session and clears the `JSESSIONID` cookie. Sessions expire after 30 minutes of inactivity. Admins are redirected to `/admin`; regular users are redirected to `/dashboard`. `AdminController` serves the admin page, while `RoomController` serves `/dashboard` with the rooms the current user owns or has joined. Room membership uses account email addresses, and the room page looks up the corresponding display names.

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
