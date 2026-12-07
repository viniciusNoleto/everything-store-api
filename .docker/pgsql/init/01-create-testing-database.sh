#!/usr/bin/env bash
# Banco separado para os testes (`make test`), criado na primeira subida do volume.
set -euo pipefail

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname "$POSTGRES_DB" <<-SQL
    CREATE DATABASE "${POSTGRES_DB}_testing";
SQL
