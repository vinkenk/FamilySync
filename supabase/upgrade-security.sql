-- Upgrade for a project set up with an earlier schema.sql (before the December 2026 security update).
-- Paste this whole file into the SQL Editor and press Run, once. New projects just run schema.sql.
begin;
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
create table public.code_attempts (
  user_id uuid not null references auth.users (id) on delete cascade,
  at      timestamptz not null default now()
);
create index code_attempts_user_at on public.code_attempts (user_id, at);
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

revoke execute on all functions in schema public from public, anon;
grant execute on all functions in schema public to authenticated;
grant execute on function public.my_family(), public.is_member(uuid), public.is_parent(uuid),
  public.shares_event(uuid) to anon;
revoke execute on function public.check_code_tries(uuid), public.wrong_code(uuid),
  public.handle_new_user(), public.set_item_family() from authenticated;
commit;
