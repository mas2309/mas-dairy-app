#!/usr/bin/env bash
# Resuelve plugins y dependencias antes de los pasos del CI.
#
# En los runners hubo fallos intermitentes en los que Gradle no encontraba el plugin
# org.jetbrains.kotlin.jvm (que sí existe en Maven Central). Este paso guarda el log
# detallado de la resolución y, si falla, muestra las respuestas HTTP para diagnosticar
# la causa y reintenta forzando a Gradle a volver a consultar los repositorios.
set -uo pipefail

log="${RUNNER_TEMP:-/tmp}/gradle-preparar.log"
for intento in 1 2 3; do
  extra=()
  [[ $intento -gt 1 ]] && extra=(--refresh-dependencies)
  if ./gradlew help --info "${extra[@]}" >"$log" 2>&1; then
    echo "Dependencias de Gradle resueltas (intento $intento)."
    exit 0
  fi
  echo "::warning::Gradle no pudo resolver dependencias (intento $intento). Respuestas HTTP:"
  grep -E "Received status code|Could not (GET|HEAD)|Resource missing|Connection|timed out|Plugin \[id" "$log" | head -40
  sleep $((intento * 15))
done
echo "::error::Gradle no pudo resolver dependencias tras 3 intentos."
tail -60 "$log"
exit 1
