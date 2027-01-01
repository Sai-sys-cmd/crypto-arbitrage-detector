FROM eclipse-temurin:21-jdk AS build
WORKDIR /engine

# separate from the code, so changing the code doesn't download everything again
COPY gradlew build.gradle settings.gradle ./
COPY gradle gradle
RUN ./gradlew --no-daemon --quiet dependencies >/dev/null

COPY src src
RUN ./gradlew --no-daemon --quiet bootJar

FROM eclipse-temurin:21-jre
COPY --from=build /engine/build/libs/engine-0.1.0.jar /engine.jar
CMD ["java", "-Xmx1g", "-jar", "/engine.jar"]
