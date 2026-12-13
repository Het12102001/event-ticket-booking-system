FROM node:24-bookworm-slim AS frontend-build
WORKDIR /workspace/frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci
COPY frontend/index.html frontend/vite.config.js ./
COPY frontend/src ./src
RUN npm run build

FROM eclipse-temurin:21-jdk-noble AS backend-build
WORKDIR /workspace/backend
COPY backend/.mvn ./.mvn
COPY backend/mvnw backend/pom.xml ./
COPY backend/src/main ./src/main
COPY --from=frontend-build /workspace/frontend/dist ./src/main/resources/static
RUN bash ./mvnw -B -ntp -DskipTests package

FROM eclipse-temurin:21-jre-noble
WORKDIR /app
ENV JAVA_TOOL_OPTIONS="-Duser.timezone=UTC -XX:MaxRAMPercentage=55.0"
COPY --from=backend-build /workspace/backend/target/*.jar ./gatepass.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/gatepass.jar"]
