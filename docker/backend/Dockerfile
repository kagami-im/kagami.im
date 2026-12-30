FROM maven:3.10.3-eclipse-temurin-25-noble AS builder
WORKDIR /app

COPY pom.xml ./
# Warm the dependency cache before copying sources so source-only edits skip downloads.
RUN mvn -B dependency:go-offline

COPY src/ ./src/
RUN mvn -B -DskipTests clean package

FROM eclipse-temurin:25-jre AS production
RUN groupadd --system spring && useradd --system --gid spring spring
WORKDIR /app
COPY --from=builder --chown=spring:spring /app/target/*.jar app.jar
USER spring
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
