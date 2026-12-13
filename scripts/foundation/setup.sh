#!/bin/sh
# Usage: setup.sh [--check]
exec node "$(dirname -- "$0")/setup.mjs" "$@"
