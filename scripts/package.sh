#!/usr/bin/env bash
# Construit un dossier portable Windows (Java inclus) : dist/NeonDrift-windows.zip
set -e
cd "$(dirname "$0")/.."
./mvnw -q install -DskipTests
./mvnw -q -pl client dependency:copy-dependencies -DoutputDirectory=target/app -DincludeScope=runtime
cp client/target/neondrift-client-*.jar server/target/neondrift-server-*.jar client/target/app/
rm -rf dist && mkdir -p dist
JAR=$(basename client/target/neondrift-client-*.jar)
jpackage --type app-image --name NeonDrift --input client/target/app --main-jar "$JAR" \
  --main-class com.esatic.neondrift.client.Launcher --dest dist
jpackage --type app-image --name NeonDriftServeur --input client/target/app --main-jar "$JAR" \
  --main-class com.esatic.neondrift.server.GameServer --win-console --dest dist/tmp
cp dist/tmp/NeonDriftServeur/NeonDriftServeur.exe dist/NeonDrift/
cp dist/tmp/NeonDriftServeur/app/NeonDriftServeur.cfg dist/NeonDrift/app/
rm -rf dist/tmp
(cd dist && jar --create --no-manifest --file NeonDrift-windows.zip NeonDrift)
echo "OK : dist/NeonDrift-windows.zip"
