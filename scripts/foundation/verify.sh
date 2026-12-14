#!/bin/sh
# Usage: verify.sh [--only=<check>,<check>]
exec node "$(dirname -- "$0")/verify.mjs" "$@"
