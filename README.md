# TripPact

A group trip planner built with Java 25 and Spring Boot.

## Run with Docker

Install and start a Docker-compatible container engine, such as Docker Desktop.
Docker supplies Java 25 and Maven during the build, so you do not need them
installed locally to use these commands.

From the project root:

```sh
docker build -t trippact .
docker run --rm --name trippact -p 8080:8080 trippact
```

The server listens at <http://localhost:8080>. There are no application pages or
controllers yet, so the starter currently returns HTTP 404 at `/`. The startup
logs confirm when Spring Boot is running. Press Ctrl+C to stop the container.

Rebuild the image after changing application code. The build runs the existing
tests before packaging the application. A failing test stops the build.

The Dockerfile uses two stages: a Java 25 JDK builds the application with the
Maven wrapper, and a Java 25 JRE runs the packaged JAR as a non-root user.
`.dockerignore` excludes local build output, Git history, editor files, and
common secret files from the build context.

To test a different server port, such as the port Render supplies:

```sh
docker run --rm --name trippact -e PORT=10000 -p 8080:10000 trippact
```

The local URL remains <http://localhost:8080>; the application listens on port
10000 inside the container. `PORT` defaults to 8080 when unset.

## Render deployment

Create a Render web service connected to this repository and select **Docker**
as the language. Use the root `Dockerfile` and the default Docker command.
The application binds to `0.0.0.0` and reads Render's `PORT` environment variable.
See the [Render Docker documentation](https://render.com/docs/docker) and
[port binding requirements](https://render.com/docs/web-services#port-binding).

The current application has no database integration. Add database configuration
and a local PostgreSQL service when persistence is implemented.
