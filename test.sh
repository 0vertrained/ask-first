#!/bin/sh
# Runs every test there is, in containers, next to whatever is running on port 4100.
set -eu
cd "$(dirname "$0")"
tests() { docker compose --progress quiet -f compose.test.yaml "$@"; }
trap 'tests down --volumes' EXIT

echo "Building. This also runs the tests that need nothing but a compiler."
tests build

echo; echo "Client: types, schema, unit tests and size"
tests run --rm client-tests

echo; echo "Server: rules, fairness, record and API"
tests run --rm server-tests

echo; echo "Browser: both clients, against today's server and tomorrow's"
tests run --rm browser-tests

echo; echo "All tests passed."
