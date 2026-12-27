#!/bin/sh
set -eu
: "${OPERATON_DB_SENHA:?Defina a senha exclusiva do banco do motor}"
psql -X -v ON_ERROR_STOP=1 -d postgres <<'SQL'
\getenv senha OPERATON_DB_SENHA
SELECT pg_advisory_lock(466);
SELECT format('CREATE ROLE operaton LOGIN NOSUPERUSER NOCREATEDB NOCREATEROLE PASSWORD %L', :'senha')
WHERE NOT EXISTS (SELECT FROM pg_roles WHERE rolname = 'operaton') \gexec
DO $$
BEGIN
  IF EXISTS (SELECT FROM pg_roles WHERE rolname = 'operaton'
             AND (rolsuper OR rolcreatedb OR rolcreaterole OR rolreplication OR rolbypassrls)) THEN
    RAISE EXCEPTION 'Conta do Operaton com permissões excessivas';
  END IF;
  IF EXISTS (SELECT FROM pg_database WHERE datname = 'operaton' AND datdba <> 'operaton'::regrole) THEN
    RAISE EXCEPTION 'Banco do Operaton pertence a outra conta';
  END IF;
END $$;
SELECT 'CREATE DATABASE operaton OWNER operaton'
WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'operaton') \gexec
REVOKE CONNECT ON DATABASE operaton FROM PUBLIC;
SQL
PGUSER=operaton PGPASSWORD="$OPERATON_DB_SENHA" psql -X -v ON_ERROR_STOP=1 -d operaton -c 'SELECT 1'
