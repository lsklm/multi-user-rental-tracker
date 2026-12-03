FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build

COPY pom.xml .
COPY src ./src

RUN mvn -B clean package

FROM eclipse-temurin:21-jre
WORKDIR /app

COPY --from=build /build/rental-tracker.jar ./rental-tracker.jar

RUN mkdir -p /app/data

ENTRYPOINT ["java", "-jar", "rental-tracker.jar"]