# Stage 1: build fat JAR using Temurin 25 JDK
FROM eclipse-temurin:25-jdk AS builder
WORKDIR /app

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B

COPY src/ src/
RUN ./mvnw package -DskipTests -B

# Stage 2: minimal runtime with Temurin 25 JRE
FROM eclipse-temurin:25-jre
WORKDIR /app

RUN groupadd -r vyze && useradd -r -g vyze vyze
COPY --from=builder /app/target/*.jar app.jar
RUN chown -R vyze:vyze /app

USER vyze
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=25s --retries=3 \
    CMD bash -c 'exec 3<>/dev/tcp/127.0.0.1/8080 && printf "GET /health HTTP/1.1\r\nHost: localhost\r\nConnection: close\r\n\r\n" >&3 && grep -q "\"UP\"" <&3' || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
