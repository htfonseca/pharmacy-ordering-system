FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:21-jre
COPY --from=build /build/target/pharmacy-1.0-SNAPSHOT.jar /app.jar
USER 1000
ENTRYPOINT ["java", "-jar", "/app.jar"]
