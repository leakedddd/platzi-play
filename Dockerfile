# Etapa 1: Build con Gradle 8.14.2 y JDK 21
FROM gradle:9.4.1-jdk21 AS build
COPY --chown=gradle . /app
WORKDIR /app
RUN gradle bootJar --no-daemon

FROM
WORKDIR /app
COPY --from=build /app/build/libs/*.jar platzi_play_jar
EXPOSE 8080
ENTRYPOINT ["java", "-Dspring.profiles.active=prod", "-jar", "platzi-play-1.0.0.jar"]