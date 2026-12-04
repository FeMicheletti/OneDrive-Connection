FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /app

COPY pom.xml .

RUN mvn -B dependency:go-offline

COPY . .

RUN mvn -B clean package -DskipTests

# Production
FROM eclipse-temurin:21-jre-jammy AS runner

WORKDIR /app

COPY --from=builder /app/target/*.jar /app/app.jar

COPY --from=builder /app/src/main/resources/application.yml /app/config/application.yml

ENV SPRING_CONFIG_ADDITIONAL_LOCATION=file:/app/config/

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]