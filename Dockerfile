FROM node:24-slim AS frontend
WORKDIR /build
COPY finsight-frontend/package.json finsight-frontend/package-lock.json ./
RUN npm ci
COPY finsight-frontend/ ./
RUN npm run build

FROM maven:3.10-eclipse-temurin-17 AS backend
WORKDIR /build
COPY finsight-backend/pom.xml ./
COPY finsight-backend/src/ src/
COPY --from=frontend /build/dist/ src/main/resources/static/
# The cache keeps the dependencies between builds. The tests run in development, not here.
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests \
	&& mv target/finsight-backend-*.jar app.jar

# Not the Alpine image: it has no ARM build for Java 17, which Apple Silicon Macs need.
FROM eclipse-temurin:17-jre-noble
# The base image can be weeks behind on Ubuntu's security fixes.
RUN apt-get update && apt-get upgrade -y && rm -rf /var/lib/apt/lists/*
# A new volume mounted at /data takes over this folder's owner.
RUN useradd --system --no-create-home finsight \
	&& install -d -o finsight -g finsight -m 700 /data \
	&& printf '%s\n' '#!/bin/sh' \
		'java -jar /app/app.jar --spring.profiles.active=reset-password || exit' \
		'# The output of docker exec is not in the container log, so write there directly.' \
		'echo "$(date -Iseconds) Password reset by the administrator" > /proc/1/fd/1' \
		> /usr/local/bin/reset-password \
	&& chmod 755 /usr/local/bin/reset-password
COPY --from=backend /build/app.jar /app/app.jar
ENV DATA_DIR=/data
USER finsight
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
