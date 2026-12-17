# Stage 1: Build with Maven and JDK 17
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn clean package -DskipTests -B && \
    mvn dependency:copy-dependencies -DincludeScope=runtime -DoutputDirectory=target/lib -B

# Stage 2: Lightweight runtime image
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

COPY --from=build /app/target/*.jar app.jar
COPY --from=build /app/target/lib /app/lib

RUN mkdir -p /app/data

EXPOSE 6379 8080

VOLUME ["/app/data"]

ENTRYPOINT ["java", "-cp", "/app/app.jar:/app/lib/*", "com.elysium.server.ElysiumServer"]