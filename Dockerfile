# ---- Stage 1: build the JAR with Maven ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY src src
# The tests run on GitHub Actions (.github/workflows/ci.yml) on every push
RUN ./mvnw -B -q package -DskipTests

# ---- Stage 2: small runtime image with only the JRE and the JAR ----
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/marketplace-1.0.0.jar app.jar
# Render sets PORT; the app reads it (server.port=${PORT:8080})
EXPOSE 8080
ENTRYPOINT ["java", "-Xmx384m", "-jar", "app.jar"]
