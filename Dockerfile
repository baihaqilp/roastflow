# Build stage: tests run in CI/locally with Testcontainers, not inside the image build.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN ./mvnw -q -B dependency:go-offline
COPY src src
RUN ./mvnw -q -B package -DskipTests

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 --no-create-home roastflow
WORKDIR /app
COPY --from=build /workspace/target/*.jar /app/roastflow.jar
USER roastflow
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/roastflow.jar"]
