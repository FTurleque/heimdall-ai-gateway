#!/bin/sh
# Starts the gateway. When QUARKUS_CONFIG_LOCATIONS declares a clients file, that file must be readable:
# without this check, a wrong path would give a running gateway that knows no client.
set -eu
if [ -n "${QUARKUS_CONFIG_LOCATIONS:-}" ] && { [ ! -f "$QUARKUS_CONFIG_LOCATIONS" ] || [ ! -r "$QUARKUS_CONFIG_LOCATIONS" ]; }; then
  echo "Fichier des clients absent ou illisible : $QUARKUS_CONFIG_LOCATIONS. Contrôler le chemin donné par HEIMDALL_CLIENTS_FILE." >&2
  exit 1
fi
exec java -XX:MaxRAMPercentage=60 -jar /opt/heimdall/quarkus-run.jar
