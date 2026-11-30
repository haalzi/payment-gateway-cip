FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src/ src/
RUN ./mvnw -B -q clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN apk add --no-cache openssl curl tzdata \
    && addgroup -S spring && adduser -S spring -G spring \
    && mkdir -p /app/keys /app/logs \
    && chown -R spring:spring /app

COPY --from=build /workspace/target/payment-gateway-*.jar /app/app.jar
COPY docker/entrypoint.sh /app/entrypoint.sh
RUN chmod +x /app/entrypoint.sh

USER spring
EXPOSE 8080

ENTRYPOINT ["/app/entrypoint.sh"]
