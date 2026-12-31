# Étape 1 : compilation avec le JDK
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
# Copiés à part pour garder Gradle et les dépendances en cache
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
RUN sh ./gradlew --no-daemon dependencies --configuration runtimeClasspath > /dev/null
COPY src ./src
RUN sh ./gradlew --no-daemon bootJar

# Étape 2 : exécution avec le JRE seul, sans droits root
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 --no-create-home app
COPY --from=build /app/build/libs/*.jar app.jar
USER 10001
# REST puis gRPC
EXPOSE 8080 9090
ENTRYPOINT ["java", "-jar", "app.jar"]
