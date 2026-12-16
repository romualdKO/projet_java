# Serveur NEON DRIFT (TCP 5555) — build puis image légère
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY . .
RUN mvn -q -pl server -am install -DskipTests \
 && mvn -q -pl server dependency:copy-dependencies -DoutputDirectory=target/lib -DincludeScope=runtime

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/server/target/classes /app/classes
COPY --from=build /src/server/target/lib /app/lib
EXPOSE 5555
ENTRYPOINT ["java", "-cp", "/app/classes:/app/lib/*", "com.esatic.neondrift.server.GameServer"]
CMD ["--port=5555", "--min-players=2"]
