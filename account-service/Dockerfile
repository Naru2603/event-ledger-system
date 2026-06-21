# Build stage
FROM maven:3.9-eclipse-temurin-17 AS builder

WORKDIR /workspace

COPY . .

RUN mvn clean package -DskipTests -pl account-service -am

FROM eclipse-temurin:17-jre

WORKDIR /app

COPY --from=builder /workspace/account-service/target/*.jar app.jar

EXPOSE 8081

ENTRYPOINT ["java","-jar","app.jar"]
