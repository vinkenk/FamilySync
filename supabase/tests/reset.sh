#!/usr/bin/env bash
# Rebuilds the test database from scratch: Supabase stand-ins, then schema.sql.
# Usage: supabase/tests/reset.sh postgres://postgres@127.0.0.1:5432/postgres
set -euo pipefail
URL="${1:-${DATABASE_URL:-postgres://postgres@127.0.0.1:5432/postgres}}"
DIR="$(cd "$(dirname "$0")" && pwd)"
PGOPTIONS="-c client_min_messages=warning" psql "$URL" -v ON_ERROR_STOP=1 -q <<'SQL'
drop schema if exists public cascade;
drop schema if exists auth cascade;
create schema public;
do $$ begin
  if exists (select 1 from pg_roles where rolname = 'anon') then
    execute 'drop owned by anon, authenticated cascade';
    drop role anon; drop role authenticated;
  end if;
end $$;
SQL
psql "$URL" -v ON_ERROR_STOP=1 -q -f "$DIR/supabase-stub.sql"
psql "$URL" -v ON_ERROR_STOP=1 -q -f "$DIR/../schema.sql"
echo "Test database ready"
