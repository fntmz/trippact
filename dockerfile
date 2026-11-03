# Build and test the application using the project's Maven wrapper and Java 25.
FROM eclipse-temurin:25-jdk-noble AS build
WORKDIR /workspace

# Cache dependencies separately so source changes don't download them again.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN sh ./mvnw --batch-mode --no-transfer-progress dependency:go-offline

COPY src/ src/
RUN sh ./mvnw --batch-mode --no-transfer-progress package

# Only the Java runtime and packaged application are needed to run TripPact.
FROM eclipse-temurin:25-jre-noble AS runtime
WORKDIR /app

COPY --from=build /workspace/target/*.jar app.jar

# Run without root privileges. Spring Boot can use /tmp for temporary files.
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
