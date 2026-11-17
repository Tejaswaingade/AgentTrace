# =================================================================
# Stage 1: Build JAR using Maven and Eclipse Temurin JDK 21 Alpine
# =================================================================
FROM maven:3.9-eclipse-temurin-21-alpine AS builder
WORKDIR /workspace

# Cache Maven dependencies by copying pom.xml first
COPY pom.xml .
RUN mvn dependency:go-offline -B || true

# Copy source code and build production artifact
COPY src ./src
RUN mvn clean package -DskipTests -B

# =================================================================
# Stage 2: Minimal Production JRE Runtime
# =================================================================
FROM eclipse-temurin:21-jre-alpine AS runner
WORKDIR /app

# Run as unprivileged non-root user for container security
RUN addgroup -S agenttrace && adduser -S agenttrace -G agenttrace

# Copy executable jar from builder stage
COPY --from=builder /workspace/target/*.jar /app/agenttrace-backend.jar
RUN chown -R agenttrace:agenttrace /app

USER agenttrace

ENV PORT=8080 \
    JAVA_OPTS="-XX:+UseG1GC -XX:MaxRAMPercentage=75.0 -Djava.security.egd=file:/dev/./urandom"

EXPOSE 8080

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app/agenttrace-backend.jar"]
