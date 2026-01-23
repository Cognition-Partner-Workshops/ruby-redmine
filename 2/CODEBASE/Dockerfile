FROM eclipse-temurin:21-jre-alpine

LABEL maintainer="Redmine Migration Team"
LABEL description="Spring Boot service for Redmine migration"

RUN addgroup -S redmine && adduser -S redmine -G redmine

WORKDIR /app

COPY target/*.jar app.jar

RUN chown -R redmine:redmine /app

USER redmine

EXPOSE 8080

ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+UseG1GC"

HEALTHCHECK --interval=30s --timeout=3s --start-period=60s --retries=3 \
    CMD wget --no-verbose --tries=1 --spider http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
