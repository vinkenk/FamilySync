-- Upgrade for a project set up with an earlier schema.sql (before the December 2026 security update).
-- Paste this whole file into the SQL Editor and press Run. Running it again does no harm.
-- New projects just run schema.sql.
begin;

-- ============================================================ Size limits
-- Caps on how long each text can be, so a modified app can't fill the database with
-- huge messages. Generous enough that nobody using the app normally will hit them.
do $$
declare
  lim record;
begin
  perform set_config('client_min_messages', 'warning', true);
  for lim in select * from (values
    ('families', 'name', 80), ('profiles', 'name', 80), ('profiles', 'email', 320), ('profiles', 'theme', 40),
    ('members', 'name', 80), ('members', 'emoji', 32),
    ('events', 'title', 200), ('events', 'notes', 4000), ('events', 'emoji', 32), ('events', 'created_by_name', 80),
    ('lists', 'name', 80), ('lists', 'emoji', 32),
    ('list_items', 'text', 500), ('list_items', 'created_by_name', 80), ('list_items', 'assignee_name', 80),
    ('list_items', 'assigned_by_name', 80),
    ('messages', 'text', 4000), ('messages', 'sender_name', 80),
    ('rewards', 'title', 200), ('rewards', 'emoji', 32),
    ('shared_events', 'title', 200), ('shared_events', 'notes', 4000), ('shared_events', 'emoji', 32),
    ('shared_events', 'created_by_name', 80), ('shared_event_families', 'family_name', 80),
    ('shared_attendees', 'family_name', 80), ('shared_attendees', 'name', 80), ('shared_attendees', 'emoji', 32),
    ('shared_items', 'text', 500), ('shared_items', 'created_by_name', 80), ('shared_items', 'family_name', 80),
    ('shared_messages', 'text', 4000), ('shared_messages', 'sender_name', 80), ('shared_messages', 'family_name', 80),
    ('friendships', 'name_a', 80), ('friendships', 'name_b', 80)
  ) as t(tbl, col, max) loop
    execute format('alter table public.%I drop constraint if exists %I', lim.tbl, lim.tbl || '_' || lim.col || '_len');
    execute format('alter table public.%I add constraint %I check (length(%I) <= %s)',
                   lim.tbl, lim.tbl || '_' || lim.col || '_len', lim.col, lim.max);
  end loop;
end $$;
-- Reactions are a small map of emoji to people; keep it small.
set local client_min_messages = warning;
alter table public.messages drop constraint if exists messages_reactions_size;
alter table public.messages add constraint messages_reactions_size check (pg_column_size(reactions) <= 8192);

-- A 6-letter code without look-alike characters (no 0/O, 1/I/L). The letters come from
-- gen_random_uuid(), which uses a secure random source, so codes can't be predicted.
create or replace function public.new_code() returns text
language sql volatile set search_path = public as $$
  select string_agg(substr('ABCDEFGHJKMNPQRSTUVWXYZ23456789',
           1 + get_byte(uuid_send(gen_random_uuid()), 0) % 31, 1), '')
  from generate_series(1, 6)
$$;

create or replace function public.now_millis() returns bigint
language sql stable set search_path = public as $$ select (extract(epoch from now()) * 1000)::bigint $$;

create or replace function public.require_user() returns uuid
language plpgsql stable set search_path = public as $$
begin
  if auth.uid() is null then raise exception 'Please sign in first'; end if;
  return auth.uid();
end $$;

-- ============================================================ Guessing protection
-- Wrong invite, shared-plan and friend codes are counted per person. After 10 in an hour
-- the code functions refuse to look anything up, so codes can't be found by guessing.
-- Nobody can read or change this table directly; only the functions below use it.
create table if not exists public.code_attempts (
  user_id uuid not null references auth.users (id) on delete cascade,
  at      timestamptz not null default now()
);
create index if not exists code_attempts_user_at on public.code_attempts (user_id, at);
alter table public.code_attempts enable row level security;
revoke all on public.code_attempts from anon, authenticated;

create or replace function public.check_code_tries(uid uuid) returns void
language plpgsql security definer set search_path = public as $$
begin
  delete from code_attempts where at < now() - interval '1 day';
  if (select count(*) from code_attempts where user_id = uid and at > now() - interval '1 hour') >= 10 then
    raise exception 'Too many wrong codes. Please wait an hour and try again.';
  end if;
end $$;

-- Wrong codes return null instead of raising an error: an error would undo the count.
create or replace function public.wrong_code(uid uuid) returns void
language sql security definer set search_path = public as $$
  insert into code_attempts (user_id) values (uid)
$$;

create or replace function public.join_family(p_code text, p_my_name text, p_role text, p_emoji text)
returns uuid language plpgsql security definer set search_path = public as $$
declare uid uuid := require_user(); fid uuid;
begin
  if exists (select 1 from members where user_id = uid) then raise exception 'You are already in a family'; end if;
  perform check_code_tries(uid);
  select id into fid from families where invite_code = upper(trim(p_code));
  if fid is null then perform wrong_code(uid); return null; end if;
  insert into members (family_id, user_id, name, role, emoji, color_index)
    values (fid, uid, trim(p_my_name), p_role, p_emoji, floor(random() * 8)::int);
  update profiles set family_id = fid, name = trim(p_my_name) where id = uid;
  return fid;
end $$;

create or replace function public.join_shared_event(p_code text)
returns uuid language plpgsql security definer set search_path = public as $$
declare uid uuid := require_user(); fid uuid := my_family(); eid uuid; fname text;
begin
  if fid is null then raise exception 'You are not in a family'; end if;
  perform check_code_tries(uid);
  select id into eid from shared_events where invite_code = upper(trim(p_code));
  if eid is null then perform wrong_code(uid); return null; end if;
  select name into fname from families where id = fid;
  insert into shared_event_families (event_id, family_id, family_name) values (eid, fid, fname)
    on conflict do nothing;
  return eid;
end $$;

create or replace function public.link_friend(p_code text)
returns text language plpgsql security definer set search_path = public as $$
declare uid uuid := require_user(); fid uuid := my_family(); other families; mine families;
begin
  if fid is null or not is_parent(fid) then raise exception 'Only a parent can link families'; end if;
  perform check_code_tries(uid);
  select * into other from families where friend_code = upper(trim(p_code));
  if other.id is null then perform wrong_code(uid); return null; end if;
  if other.id = fid then raise exception 'That''s your own family''s code'; end if;
  select * into mine from families where id = fid;
  if exists (select 1 from friendships where family_a = least(fid, other.id) and family_b = greatest(fid, other.id)) then
    raise exception 'You''re already friends with %', other.name;
  end if;
  insert into friendships (family_a, family_b, name_a, name_b)
    values (least(fid, other.id), greatest(fid, other.id),
            case when fid < other.id then mine.name else other.name end,
            case when fid < other.id then other.name else mine.name end);
  return other.name;
end $$;

-- Deletes the signed-in person's account and personal data: their profile, their place in
-- the family, their stars and their chat messages. Events and list items they added stay
-- with the family. A family they own passes to another parent (or another member), and a
-- family with nobody else in it is deleted with everything in it.
create or replace function public.delete_my_account() returns void
language plpgsql security definer set search_path = public as $$
declare uid uuid := require_user(); fam record; heir uuid;
begin
  delete from members where user_id = uid;
  for fam in select id from families where owner_id = uid loop
    select user_id into heir from members where family_id = fam.id
      order by (role = 'PARENT') desc, joined_at limit 1;
    if heir is null then
      delete from families where id = fam.id;
    else
      update families set owner_id = heir where id = fam.id;
    end if;
  end loop;
  delete from messages where sender_id = uid;
  delete from shared_messages where sender_id = uid;
  delete from auth.users where id = uid;   -- also removes the profile and sign-in
end $$;

-- Only signed-in people may call the functions.
revoke execute on all functions in schema public from public, anon;
grant execute on all functions in schema public to authenticated;
-- The read-only checks the policies use answer "no" for signed-out visitors.
grant execute on function public.my_family(), public.is_member(uuid), public.is_parent(uuid),
  public.shares_event(uuid) to anon;
-- Internal helpers: only the functions above may use them. Otherwise one person could
-- run up another person's wrong-code count.
revoke execute on function public.check_code_tries(uuid), public.wrong_code(uuid),
  public.handle_new_user(), public.set_item_family() from authenticated;
commit;
