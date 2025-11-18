FROM gradle:8.5-jdk17 AS build

WORKDIR /app

# Copy build files
COPY build.gradle.kts settings.gradle.kts ./
COPY src/ ./src/

# Build the application
RUN gradle build --no-daemon

FROM eclipse-temurin:17-jre-alpine

WORKDIR /app

# Copy the built jar
COPY --from=build /app/build/libs/*.jar app.jar

# Expose port
EXPOSE 8001

# Run the application
CMD ["java", "-jar", "app.jar"]
