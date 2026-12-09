#!/bin/sh
# Runs once, when the Postgres data volume is empty. Creates one database and one login role per
# service so Core and Turf cannot read each other's data. Flyway in each service creates the tables.
set -eu

: "${CORE_DB_PASSWORD:?CORE_DB_PASSWORD is required}"
: "${TURF_DB_PASSWORD:?TURF_DB_PASSWORD is required}"

psql -v ON_ERROR_STOP=1 \
     --username "$POSTGRES_USER" \
     --dbname postgres \
     -v core_password="$CORE_DB_PASSWORD" \
     -v turf_password="$TURF_DB_PASSWORD" <<'SQL'
CREATE ROLE tecgensoft_core LOGIN PASSWORD :'core_password';
CREATE ROLE tecgensoft_turf LOGIN PASSWORD :'turf_password';

CREATE DATABASE tecgensoft_core OWNER tecgensoft_core;
CREATE DATABASE tecgensoft_turf OWNER tecgensoft_turf;

-- Only the owning role (and the superuser) may connect to each database.
REVOKE ALL ON DATABASE tecgensoft_core FROM PUBLIC;
REVOKE ALL ON DATABASE tecgensoft_turf FROM PUBLIC;
SQL
