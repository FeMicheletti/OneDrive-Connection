FROM maven:3.9-eclipse-temurin-21 AS builder

WORKDIR /app

COPY pom.xml .

RUN mvn -B dependency:go-offline

COPY . .

RUN mvn -B clean package -DskipTests

# Valida se a configuração está dentro do JAR
RUN jar tf target/onedrive-api-0.0.1-SNAPSHOT.jar \
    | grep -E '^BOOT-INF/classes/application\.(yml|yaml|properties)$'

# Production
FROM eclipse-temurin:21-jre-jammy AS runner

WORKDIR /app

COPY --from=builder /app/target/onedrive-api-0.0.1-SNAPSHOT.jar /app/app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]