# Builds the whole app into one image: Spring Boot serves the API and the built React files.

FROM node:24-alpine AS frontend
WORKDIR /app
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

FROM eclipse-temurin:25-jdk AS backend
WORKDIR /app
# Dependencies change less often than code, so Docker can reuse this step.
COPY backend/mvnw backend/pom.xml ./
COPY backend/.mvn .mvn
RUN ./mvnw -B -ntp -q dependency:go-offline
COPY backend/src/main src/main
COPY --from=frontend /app/dist src/main/resources/static
# CI runs the tests. They need Docker, which isn't available in here.
RUN ./mvnw -B -ntp -q package -Dmaven.test.skip=true \
    && java -Djarmode=tools -jar target/backend-*.jar extract --destination extracted \
    && mv extracted/backend-*.jar extracted/app.jar

# Only what's needed to run: no source code, Node or Maven.
FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system app
COPY --from=backend /app/extracted ./
USER app
# Fits in 512 MB. By default Java would use memory settings meant for bigger machines.
ENV JAVA_TOOL_OPTIONS="-XX:+UseSerialGC -XX:MaxRAMPercentage=40 -XX:ReservedCodeCacheSize=64m -Xss512k -XX:+ExitOnOutOfMemoryError"
CMD ["java", "-jar", "app.jar"]
