# SocietySathi: one image with the React app and the Spring Boot server.
#   docker build -t societysathi .
#   docker run -p 8080:8080 -e JWT_SECRET=... -v sathi-data:/app/data societysathi

# 1. Build the React app
FROM --platform=$BUILDPLATFORM node:22-alpine AS web
WORKDIR /web
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

# 2. Build the server, with the React app inside it
FROM --platform=$BUILDPLATFORM maven:3.9-eclipse-temurin-21 AS server
WORKDIR /build
COPY backend/pom.xml ./
RUN mvn -q -B dependency:go-offline
COPY backend/src ./src
COPY --from=web /web/dist ./src/main/resources/static
RUN mvn -q -B -DskipTests package && cp target/society-staff-*.jar app.jar

# 3. Small runtime image, not running as root
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S sathi && adduser -S sathi -G sathi && mkdir -p /app/data && chown -R sathi:sathi /app
WORKDIR /app
COPY --from=server /build/app.jar ./app.jar
USER sathi
# The database and the push-notification keys live here: keep it on a volume.
VOLUME /app/data
EXPOSE 8080
# Lean defaults: the app needs ~300 MB. Hosts that bill by memory (Railway) stay cheap,
# and 512 MB plans (Render free) don't run out. Override JAVA_OPTS for a bigger heap.
ENV JAVA_OPTS="-Xmx320m -XX:MaxMetaspaceSize=128m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Duser.timezone=Asia/Kolkata"
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
  CMD wget -q -O /dev/null http://localhost:8080/api/societies || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
