#!/bin/sh
# Launch the client.
cd "$(dirname "$0")" || exit 1
exec "$(/usr/libexec/java_home -v 21)/bin/java" -jar bin/hafen.jar "$@"
