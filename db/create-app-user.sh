#!/bin/sh
# Runs once, when the database is empty. The tables belong to ask_first_owner. The server signs in as
# ask_first_app, and the first migration says what that user may do.
set -e
psql -v ON_ERROR_STOP=1 -v password="$DB_APP_PASSWORD" --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<'SQL'
CREATE USER ask_first_app PASSWORD :'password';
SQL
