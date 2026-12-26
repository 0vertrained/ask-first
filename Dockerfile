# The client. Types come from the server's schema, and the build stops if the types, the tests, the
# schema or the size of the page aren't right.
FROM node:26.15.1-alpine AS client
WORKDIR /src/client
COPY client/package.json client/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY server/src/main/resources/schema ../server/src/main/resources/schema
COPY client ./
RUN npm run check && npm run build

# The server. Its tests run in here too, so an image with an unfair screen can't be built.
FROM eclipse-temurin:25-jdk-noble AS server
WORKDIR /src/server
COPY server/gradlew server/settings.gradle.kts server/build.gradle.kts ./
COPY server/gradle gradle
RUN ./gradlew --no-daemon --quiet libraries
COPY server/src src
RUN ./gradlew --no-daemon --quiet test \
    || { echo; echo "The build stops here. The reason:"; echo; head -n 7 build/why-the-tests-failed.txt; exit 1; }
COPY --from=client /src/client/dist src/main/resources/static
RUN ./gradlew --no-daemon --quiet bootJar

# What runs in the end: Java and one file.
FROM eclipse-temurin:25-jre-alpine
RUN adduser -D ask-first
USER ask-first
COPY --from=server /src/server/build/libs/ask-first.jar /ask-first.jar
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-jar", "/ask-first.jar"]
