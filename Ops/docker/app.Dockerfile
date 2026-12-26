# Imagem dos três serviços. Contexto: raiz do repositório.
#   docker build -f Ops/docker/app.Dockerfile --build-arg SERVICE=demo -t write-api .
FROM maven:3.9.16-eclipse-temurin-25 AS build
ARG SERVICE
WORKDIR /src
COPY APIs/${SERVICE}/ .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests \
 && cp target/*.jar app.jar \
 && java -Djarmode=tools -jar app.jar extract --layers --destination /layers

FROM eclipse-temurin:25.0.5_8-jre
WORKDIR /app
RUN useradd --system --uid 10001 --no-create-home app
ADD --chmod=644 --checksum=sha256:da44154cea128257779c8a782b9651fd7c0c6aa177cd3810f9a867ac8509555d \
    https://repo1.maven.org/maven2/io/opentelemetry/javaagent/opentelemetry-javaagent/2.34.0/opentelemetry-javaagent-2.34.0.jar \
    opentelemetry-javaagent.jar
COPY --from=build /layers/dependencies/ ./
COPY --from=build /layers/spring-boot-loader/ ./
COPY --from=build /layers/snapshot-dependencies/ ./
COPY --from=build /layers/application/ ./
USER 10001
EXPOSE 8080 8081
ENTRYPOINT ["java", "-javaagent:/app/opentelemetry-javaagent.jar", "-XX:MaxRAMPercentage=65", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/app.jar"]
