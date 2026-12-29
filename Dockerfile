FROM gradle:8.9-jdk17 AS build

WORKDIR /workspace
COPY . .

RUN chmod +x gradlew
RUN ./gradlew :backend:installDist --no-daemon

FROM eclipse-temurin:17-jre

WORKDIR /app

COPY --from=build /workspace/backend/build/install/backend/ /app/
COPY --from=build /workspace/curriculum-corpus/ /app/curriculum-corpus/

ENV CURRICULUM_CORPUS_DIR=/app/curriculum-corpus

EXPOSE 8080

CMD ["/app/bin/backend"]
