FROM maven:3.8.3-openjdk-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B package -DskipTests

FROM mcr.microsoft.com/playwright/java:v1.49.0-noble
COPY --from=build /app/target/nhd-utilities-0.0.1-SNAPSHOT.jar /nhd-utilities.jar
ENV TZ=Asia/Kolkata
EXPOSE 8090
ENTRYPOINT ["java", "-jar", "/nhd-utilities.jar"]
