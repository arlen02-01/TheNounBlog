FROM eclipse-temurin:17-jdk-jammy AS build

WORKDIR /workspace

COPY gradlew gradlew.bat settings.gradle build.gradle ./
COPY gradle ./gradle
COPY apps ./apps
COPY modules ./modules

RUN chmod +x gradlew
RUN ./gradlew :apps:api-user:bootJar --no-daemon -x test

FROM eclipse-temurin:17-jre-jammy

WORKDIR /app

RUN groupadd --system app && useradd --system --gid app app

COPY --from=build /workspace/apps/api-user/build/libs/api-user.jar app.jar

RUN mkdir -p /app/media && chown app:app /app/media

USER app

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
