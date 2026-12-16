#!/usr/bin/env sh
# Lance le serveur NEON DRIFT. Utilisation : ./run-server.sh [--build] [--port=5555] [--min-players=1]
cd "$(dirname "$0")" || exit 1
if [ "$1" = "--build" ]; then rm -f server/target/classpath.txt; shift; fi
if [ ! -f server/target/classpath.txt ]; then
  ./mvnw -q install -DskipTests || exit 1
  ./mvnw -q -pl server dependency:build-classpath -Dmdep.outputFile=target/classpath.txt -Dmdep.includeScope=runtime || exit 1
fi
exec java -cp "server/target/classes:$(cat server/target/classpath.txt)" com.esatic.neondrift.server.GameServer "$@"
