#!/usr/bin/env sh
# Lance le client NEON DRIFT. Utilisation : ./run-client.sh [--build] [options du jeu]
# Plusieurs clients peuvent tourner en parallèle : Maven ne sert qu'à la compilation initiale.
cd "$(dirname "$0")" || exit 1
if [ "$1" = "--build" ]; then rm -f client/target/classpath.txt; shift; fi
if [ ! -f client/target/classpath.txt ]; then
  ./mvnw -q install -DskipTests || exit 1
  ./mvnw -q -pl client dependency:build-classpath -Dmdep.outputFile=target/classpath.txt -Dmdep.includeScope=runtime || exit 1
fi
exec java -cp "client/target/classes:$(cat client/target/classpath.txt)" com.esatic.neondrift.client.Launcher "$@"
