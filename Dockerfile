FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app/GetGoalBackend
COPY GetGoalBackend/pom.xml ./
COPY GetGoalBackend/src ./src
COPY GetGoalFrontend /app/GetGoalFrontend
RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/GetGoalBackend/target/GetGoalBackend-0.0.1-SNAPSHOT.jar app.jar
USER 10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
