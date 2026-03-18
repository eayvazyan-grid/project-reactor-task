# build
FROM eclipse-temurin:17-jdk AS builder
WORKDIR /build
COPY gradlew .
COPY gradle gradle
COPY build.gradle settings.gradle /build/
COPY src src
RUN chmod +x gradlew && ./gradlew bootJar -x test --no-daemon

# runtime
FROM eclipse-temurin:17-jre AS runtime
WORKDIR /app
COPY --from=builder /build/build/libs/*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]