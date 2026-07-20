# ---- Build stage ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

COPY mvnw .
COPY .mvn .mvn
COPY pom.xml .
RUN chmod +x mvnw && ./mvnw -B dependency:go-offline

COPY src src
RUN ./mvnw -B clean package -DskipTests

# ---- Run stage ----
FROM eclipse-temurin:21-jre
WORKDIR /app

RUN useradd --system --create-home --shell /usr/sbin/nologin eventhub
COPY --from=build /workspace/target/*.jar app.jar
RUN mkdir -p /app/data && chown -R eventhub:eventhub /app

USER eventhub
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
