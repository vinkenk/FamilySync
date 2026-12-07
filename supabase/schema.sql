-- FamilySync database for Supabase.
-- Run once: Supabase dashboard -> SQL Editor -> New query -> paste this file -> Run.
--
-- Security model ("row level security"): every table is locked by default and
-- each policy below says who may read or change which rows. Anything that has
-- to check more than one row at once (joining with a code, moving stars,
-- linking friend families) is a function that runs on the server, so the app
-- can't skip the checks.

-- ============================================================ Tables

create table public.families (
  id          uuid primary key default gen_random_uuid(),
  name        text not null check (length(trim(name)) > 0),
  invite_code text not null unique,          -- for joining this family
  friend_code text unique,                   -- for linking friend families (not for joining!)
  owner_id    uuid not null references auth.users (id),
  created_at  timestamptz not null default now(),
  -- The family's video call: a Messenger group, WhatsApp, Meet or Zoom link. Parents set it.
  call_link   text not null default '' constraint families_call_link_https
                check (call_link = '' or call_link ~ '^https://[^[:space:]]+$')
);

create table public.profiles (
  id        uuid primary key references auth.users (id) on delete cascade,
  name      text not null default '',
  email     text not null default '',
  family_id uuid references public.families (id) on delete set null,
  theme     text not null default ''
);

create table public.members (
  family_id   uuid not null references public.families (id) on delete cascade,
  user_id     uuid not null references auth.users (id) on delete cascade,
  name        text not null,
  role        text not null default 'OTHER' check (role in ('PARENT', 'CHILD', 'OTHER')),
  color_index int  not null default 0,
  emoji       text not null default '',
  stars       int  not null default 0,
  joined_at   timestamptz not null default now(),
  -- Messenger username, so the family can video call this person ('' = not set).
  messenger   text not null default '' constraint members_messenger_format
                check (messenger ~ '^[A-Za-z0-9.]{0,50}$'),
  primary key (family_id, user_id),
  unique (user_id)                            -- one family per person, for now
);

create table public.events (
  id              uuid primary key default gen_random_uuid(),
  family_id       uuid not null references public.families (id) on delete cascade,
  title           text not null,
  notes           text not null default '',
  start_millis    bigint not null,
  end_millis      bigint not null default 0,  -- last day of multi-day events; 0 = same day
  all_day         boolean not null default false,
  emoji           text not null default '📅',
  visibility      text not null default 'private' check (visibility in ('private', 'away', 'full')),
  created_by      uuid references auth.users (id) on delete set null,
  created_by_name text not null default '',
  created_at      timestamptz not null default now()
);
create index events_family_start on public.events (family_id, start_millis);

create table public.lists (
  id         uuid primary key default gen_random_uuid(),
  family_id  uuid not null references public.families (id) on delete cascade,
  name       text not null,
  type       text not null default 'TODO' check (type in ('SHOPPING', 'TODO')),
  emoji      text not null default '',
  created_at bigint not null default (extract(epoch from now()) * 1000)::bigint
);

create table public.list_items (
  id               uuid primary key default gen_random_uuid(),
  list_id          uuid not null references public.lists (id) on delete cascade,
  family_id        uuid not null references public.families (id) on delete cascade,  -- copied from the list
  text             text not null,
  done             boolean not null default false,
  created_by       uuid references auth.users (id) on delete set null,
  created_by_name  text not null default '',
  created_at       bigint not null default (extract(epoch from now()) * 1000)::bigint,
  assignee_id      uuid references auth.users (id) on delete set null,
  assignee_name    text not null default '',
  assigned_by      uuid references auth.users (id) on delete set null,
  assigned_by_name text not null default '',
  assigned_at      bigint not null default 0,
  stars            int  not null default 1 check (stars between 0 and 10),
  done_by          uuid references auth.users (id) on delete set null
);
create index list_items_list on public.list_items (list_id);
create index list_items_family on public.list_items (family_id);

create table public.messages (
  id          uuid primary key default gen_random_uuid(),
  family_id   uuid not null references public.families (id) on delete cascade,
  sender_id   uuid references auth.users (id) on delete set null,
  sender_name text not null default '',
  text        text not null,
  reactions   jsonb not null default '{}'::jsonb,   -- emoji -> [user ids]
  sent_at     bigint not null default (extract(epoch from now()) * 1000)::bigint
);
create index messages_family_sent on public.messages (family_id, sent_at desc);

create table public.rewards (
  id         uuid primary key default gen_random_uuid(),
  family_id  uuid not null references public.families (id) on delete cascade,
  title      text not null,
  emoji      text not null default '🎁',
  cost       int  not null check (cost > 0),
  created_at timestamptz not null default now()
);

-- Plans shared between families (staycations, parties).
create table public.shared_events (
  id                uuid primary key default gen_random_uuid(),
  title             text not null,
  emoji             text not null default '🏖️',
  notes             text not null default '',
  start_millis      bigint not null,
  end_millis        bigint not null,
  all_day           boolean not null default true,
  invite_code       text not null unique,
  created_by_family uuid not null references public.families (id) on delete cascade,
  created_by        uuid references auth.users (id) on delete set null,
  created_by_name   text not null default '',
  created_at        timestamptz not null default now()
);

create table public.shared_event_families (
  event_id    uuid not null references public.shared_events (id) on delete cascade,
  family_id   uuid not null references public.families (id) on delete cascade,
  family_name text not null,
  joined_at   timestamptz not null default now(),
  primary key (event_id, family_id)
);

create table public.shared_attendees (
  event_id    uuid not null references public.shared_events (id) on delete cascade,
  user_id     uuid not null references auth.users (id) on delete cascade,
  family_id   uuid not null references public.families (id) on delete cascade,
  family_name text not null default '',
  name        text not null default '',
  emoji       text not null default '',
  color_index int  not null default 0,
  going       boolean not null default true,
  primary key (event_id, user_id)
);

create table public.shared_items (
  id              uuid primary key default gen_random_uuid(),
  event_id        uuid not null references public.shared_events (id) on delete cascade,
  text            text not null,
  done            boolean not null default false,
  created_by      uuid references auth.users (id) on delete set null,
  created_by_name text not null default '',
  family_name     text not null default '',
  created_at      bigint not null default (extract(epoch from now()) * 1000)::bigint,
  stars           int  not null default 1 check (stars between 0 and 10),
  done_by         uuid references auth.users (id) on delete set null,
  done_by_family  uuid references public.families (id) on delete set null
);

create table public.shared_messages (
  id          uuid primary key default gen_random_uuid(),
  event_id    uuid not null references public.shared_events (id) on delete cascade,
  sender_id   uuid references auth.users (id) on delete set null,
  sender_name text not null default '',
  family_name text not null default '',
  text        text not null,
  sent_at     bigint not null default (extract(epoch from now()) * 1000)::bigint
);

-- Two linked friend families; family_a < family_b so each pair is stored once.
create table public.friendships (
  family_a   uuid not null references public.families (id) on delete cascade,
  family_b   uuid not null references public.families (id) on delete cascade,
  name_a     text not null,
  name_b     text not null,
  created_at timestamptz not null default now(),
  primary key (family_a, family_b),
  check (family_a < family_b)
);

-- ============================================================ Size limits
-- Caps on how long each text can be, so a modified app can't fill the database with
-- huge messages. Generous enough that nobody using the app normally will hit them.
do $$
declare
  lim record;
begin
  perform set_config('client_min_messages', 'warning', true);
  for lim in select * from (values
    ('families', 'name', 80), ('families', 'call_link', 500), ('profiles', 'name', 80), ('profiles', 'email', 320), ('profiles', 'theme', 40),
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

-- ============================================================ Helpers

-- These run with the owner's rights so policies can look up membership
-- without tripping over the members table's own policy.

create function public.my_family() returns uuid
language sql stable security definer set search_path = public as $$
  select family_id from members where user_id = auth.uid()
$$;

create function public.is_member(fid uuid) returns boolean
language sql stable security definer set search_path = public as $$
  select exists (select 1 from members where family_id = fid and user_id = auth.uid())
$$;

create function public.is_parent(fid uuid) returns boolean
language sql stable security definer set search_path = public as $$
  select exists (select 1 from members where family_id = fid and user_id = auth.uid() and role = 'PARENT')
$$;

create function public.shares_event(eid uuid) returns boolean
language sql stable security definer set search_path = public as $$
  select exists (select 1 from shared_event_families where event_id = eid and family_id = my_family())
$$;

-- A 6-letter code without look-alike characters (no 0/O, 1/I/L). The letters come from
-- gen_random_uuid(), which uses a secure random source, so codes can't be predicted.
create function public.new_code() returns text
language sql volatile set search_path = public as $$
  select string_agg(substr('ABCDEFGHJKMNPQRSTUVWXYZ23456789',
           1 + get_byte(uuid_send(gen_random_uuid()), 0) % 31, 1), '')
  from generate_series(1, 6)
$$;

create function public.now_millis() returns bigint
language sql stable set search_path = public as $$ select (extract(epoch from now()) * 1000)::bigint $$;

create function public.require_user() returns uuid
language plpgsql stable set search_path = public as $$
begin
  if auth.uid() is null then raise exception 'Please sign in first'; end if;
  return auth.uid();
end $$;

-- A profile row for every new account, named from the sign-up form.
create function public.handle_new_user() returns trigger
language plpgsql security definer set search_path = public as $$
begin
  insert into profiles (id, name, email)
  values (new.id, coalesce(new.raw_user_meta_data ->> 'name', ''), coalesce(new.email, ''))
  on conflict (id) do nothing;
  return new;
end $$;

create trigger on_auth_user_created after insert on auth.users
  for each row execute function public.handle_new_user();

-- List items always belong to their list's family.
create function public.set_item_family() returns trigger
language plpgsql security definer set search_path = public as $$
begin
  new.family_id := (select family_id from lists where id = new.list_id);
  return new;
end $$;

create trigger list_items_family before insert or update of list_id on public.list_items
  for each row execute function public.set_item_family();

-- ============================================================ Row level security

alter table public.families              enable row level security;
alter table public.profiles              enable row level security;
alter table public.members               enable row level security;
alter table public.events                enable row level security;
alter table public.lists                 enable row level security;
alter table public.list_items            enable row level security;
alter table public.messages              enable row level security;
alter table public.rewards               enable row level security;
alter table public.shared_events         enable row level security;
alter table public.shared_event_families enable row level security;
alter table public.shared_attendees      enable row level security;
alter table public.shared_items          enable row level security;
alter table public.shared_messages       enable row level security;
alter table public.friendships           enable row level security;

-- Your own profile. Only the name and theme can be changed directly.
create policy "own profile: read" on public.profiles for select using (id = auth.uid());
create policy "own profile: edit" on public.profiles for update using (id = auth.uid()) with check (id = auth.uid());
revoke update on public.profiles from anon, authenticated;
grant update (name, theme) on public.profiles to authenticated;

-- Families: members see theirs and may rename it; codes and owner never change.
create policy "family: members read" on public.families for select using (is_member(id));
create policy "family: members rename" on public.families for update using (is_member(id)) with check (is_member(id));
revoke update on public.families from anon, authenticated;
grant update (name) on public.families to authenticated;

-- Members: read your own family. Joining, editing and stars go through functions.
create policy "members: family reads" on public.members for select using (is_member(family_id));

-- Calendar, lists and items: anyone in the family.
create policy "events: family" on public.events for all
  using (is_member(family_id)) with check (is_member(family_id));
create policy "lists: family" on public.lists for all
  using (is_member(family_id)) with check (is_member(family_id));
create policy "items: family" on public.list_items for all
  using (is_member(family_id)) with check (is_member(family_id));
-- Stars only move through set_item_done(), so "done" can't be edited directly.
revoke update on public.list_items from anon, authenticated;
grant update (list_id, text, assignee_id, assignee_name, assigned_by, assigned_by_name, assigned_at, stars)
  on public.list_items to authenticated;

-- Chat: family reads; you post and delete only as yourself; reactions via toggle_reaction().
create policy "messages: family reads" on public.messages for select using (is_member(family_id));
create policy "messages: post as yourself" on public.messages for insert
  with check (is_member(family_id) and sender_id = auth.uid());
create policy "messages: delete your own" on public.messages for delete
  using (is_member(family_id) and sender_id = auth.uid());

-- Rewards: family reads, parents add and remove.
create policy "rewards: family reads" on public.rewards for select using (is_member(family_id));
create policy "rewards: parents add" on public.rewards for insert with check (is_parent(family_id));
create policy "rewards: parents remove" on public.rewards for delete using (is_parent(family_id));

-- Shared plans: only families taking part. Joining and leaving go through functions.
create policy "shared: taking part reads" on public.shared_events for select using (shares_event(id));
create policy "shared: taking part edits" on public.shared_events for update
  using (shares_event(id)) with check (shares_event(id));
create policy "shared: creator deletes" on public.shared_events for delete
  using (created_by_family = my_family());
revoke update on public.shared_events from anon, authenticated;
grant update (title, emoji, notes, start_millis, end_millis, all_day) on public.shared_events to authenticated;

create policy "shared families: taking part reads" on public.shared_event_families for select
  using (shares_event(event_id));

-- Each family says who of its own members is going.
create policy "attendees: taking part reads" on public.shared_attendees for select using (shares_event(event_id));
create policy "attendees: own family adds" on public.shared_attendees for insert
  with check (shares_event(event_id) and family_id = my_family() and
              exists (select 1 from members m where m.family_id = my_family() and m.user_id = shared_attendees.user_id));
create policy "attendees: own family edits" on public.shared_attendees for update
  using (shares_event(event_id) and family_id = my_family())
  with check (shares_event(event_id) and family_id = my_family());
create policy "attendees: own family removes" on public.shared_attendees for delete
  using (shares_event(event_id) and family_id = my_family());

create policy "shared items: taking part" on public.shared_items for all
  using (shares_event(event_id)) with check (shares_event(event_id));
revoke update on public.shared_items from anon, authenticated;
grant update (text, stars) on public.shared_items to authenticated;

create policy "shared chat: taking part reads" on public.shared_messages for select using (shares_event(event_id));
create policy "shared chat: post as yourself" on public.shared_messages for insert
  with check (shares_event(event_id) and sender_id = auth.uid());
create policy "shared chat: delete your own" on public.shared_messages for delete
  using (shares_event(event_id) and sender_id = auth.uid());

-- Friend links: only the two families see them. Linking goes through link_friend().
create policy "friends: the two families read" on public.friendships for select
  using (my_family() in (family_a, family_b));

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

create function public.check_code_tries(uid uuid) returns void
language plpgsql security definer set search_path = public as $$
begin
  delete from code_attempts where at < now() - interval '1 day';
  if (select count(*) from code_attempts where user_id = uid and at > now() - interval '1 hour') >= 10 then
    raise exception 'Too many wrong codes. Please wait an hour and try again.';
  end if;
end $$;

-- Wrong codes return null instead of raising an error: an error would undo the count.
create function public.wrong_code(uid uuid) returns void
language sql security definer set search_path = public as $$
  insert into code_attempts (user_id) values (uid)
$$;

-- ============================================================ Functions the app calls

create function public.create_family(p_family_name text, p_my_name text, p_role text, p_emoji text)
returns uuid language plpgsql security definer set search_path = public as $$
declare uid uuid := require_user(); fid uuid; code text;
begin
  if exists (select 1 from members where user_id = uid) then raise exception 'You are already in a family'; end if;
  loop
    code := new_code();
    exit when not exists (select 1 from families where invite_code = code);
  end loop;
  insert into families (name, invite_code, owner_id) values (trim(p_family_name), code, uid) returning id into fid;
  insert into members (family_id, user_id, name, role, emoji, color_index)
    values (fid, uid, trim(p_my_name), p_role, p_emoji, floor(random() * 8)::int);
  update profiles set family_id = fid, name = trim(p_my_name) where id = uid;
  return fid;
end $$;

create function public.join_family(p_code text, p_my_name text, p_role text, p_emoji text)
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

-- A child can't make themselves a parent.
create function public.update_my_profile(p_name text, p_role text, p_emoji text)
returns void language plpgsql security definer set search_path = public as $$
declare uid uuid := require_user(); old_role text;
begin
  select role into old_role from members where user_id = uid;
  if old_role is null then raise exception 'You are not in a family'; end if;
  if p_role = 'PARENT' and old_role <> 'PARENT' then raise exception 'Only a parent can be a parent'; end if;
  update members set name = trim(p_name), role = p_role, emoji = p_emoji where user_id = uid;
  update profiles set name = trim(p_name) where id = uid;
end $$;

-- Video calls: parents set the family's call link; everyone sets their own Messenger username.
create function public.set_call_link(p_link text) returns void
language plpgsql security definer set search_path = public as $$
declare uid uuid := require_user(); fid uuid := my_family();
begin
  if fid is null or not is_parent(fid) then raise exception 'Only a parent can set the family call'; end if;
  update families set call_link = trim(coalesce(p_link, '')) where id = fid;
end $$;

create function public.set_my_messenger(p_username text) returns void
language plpgsql security definer set search_path = public as $$
declare uid uuid := require_user();
begin
  update members set messenger = trim(coalesce(p_username, '')) where user_id = uid;
  if not found then raise exception 'You are not in a family'; end if;
end $$;

create function public.leave_family() returns void
language plpgsql security definer set search_path = public as $$
declare uid uuid := require_user();
begin
  delete from members where user_id = uid;
  update profiles set family_id = null where id = uid;
end $$;

-- Ticking a job off gives its stars to whoever ticked it; un-ticking takes them back.
create function public.set_item_done(p_item uuid, p_done boolean)
returns void language plpgsql security definer set search_path = public as $$
declare uid uuid := require_user(); it list_items;
begin
  select * into it from list_items where id = p_item for update;
  if it.id is null or not is_member(it.family_id) then raise exception 'Item not found'; end if;
  if p_done and not it.done then
    update list_items set done = true, done_by = uid where id = p_item;
    update members set stars = stars + it.stars where family_id = it.family_id and user_id = uid;
  elsif not p_done and it.done then
    update list_items set done = false, done_by = null where id = p_item;
    update members set stars = greatest(0, stars - it.stars) where family_id = it.family_id and user_id = it.done_by;
  end if;
end $$;

-- Spends stars on a reward and tells the family chat. False if there aren't enough.
create function public.redeem_reward(p_reward uuid)
returns boolean language plpgsql security definer set search_path = public as $$
declare uid uuid := require_user(); r rewards; me members;
begin
  select * into r from rewards where id = p_reward;
  if r.id is null or not is_member(r.family_id) then raise exception 'Reward not found'; end if;
  select * into me from members where family_id = r.family_id and user_id = uid for update;
  if me.stars < r.cost then return false; end if;
  update members set stars = stars - r.cost where family_id = r.family_id and user_id = uid;
  insert into messages (family_id, sender_id, sender_name, text)
    values (r.family_id, uid, me.name, '🎉 I swapped ' || r.cost || ' ⭐ for ' || r.emoji || ' ' || r.title || '!');
  return true;
end $$;

create function public.toggle_reaction(p_message uuid, p_emoji text, p_on boolean)
returns void language plpgsql security definer set search_path = public as $$
declare uid uuid := require_user(); m messages; who jsonb;
begin
  select * into m from messages where id = p_message for update;
  if m.id is null or not is_member(m.family_id) then raise exception 'Message not found'; end if;
  who := coalesce(m.reactions -> p_emoji, '[]'::jsonb) - uid::text;
  if p_on then who := who || to_jsonb(uid::text); end if;
  update messages set reactions = case when jsonb_array_length(who) = 0 then reactions - p_emoji
                                       else jsonb_set(reactions, array[p_emoji], who) end
  where id = p_message;
end $$;

create function public.create_shared_event(p_title text, p_emoji text, p_notes text,
                                           p_start bigint, p_end bigint, p_all_day boolean)
returns uuid language plpgsql security definer set search_path = public as $$
declare uid uuid := require_user(); fid uuid := my_family(); eid uuid; code text; me members; fname text;
begin
  if fid is null then raise exception 'You are not in a family'; end if;
  select * into me from members where user_id = uid;
  select name into fname from families where id = fid;
  loop
    code := new_code();
    exit when not exists (select 1 from shared_events where invite_code = code);
  end loop;
  insert into shared_events (title, emoji, notes, start_millis, end_millis, all_day, invite_code,
                             created_by_family, created_by, created_by_name)
    values (trim(p_title), p_emoji, trim(p_notes), p_start, greatest(p_end, p_start), p_all_day, code, fid, uid, me.name)
    returning id into eid;
  insert into shared_event_families (event_id, family_id, family_name) values (eid, fid, fname);
  return eid;
end $$;

create function public.join_shared_event(p_code text)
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

create function public.leave_shared_event(p_event uuid)
returns void language plpgsql security definer set search_path = public as $$
declare fid uuid := my_family();
begin
  perform require_user();
  delete from shared_attendees where event_id = p_event and family_id = fid;
  delete from shared_event_families where event_id = p_event and family_id = fid;
end $$;

-- A ticked shared item gives a star in your own family only.
create function public.set_shared_item_done(p_item uuid, p_done boolean)
returns void language plpgsql security definer set search_path = public as $$
declare uid uuid := require_user(); fid uuid := my_family(); it shared_items;
begin
  select * into it from shared_items where id = p_item for update;
  if it.id is null or not shares_event(it.event_id) then raise exception 'Item not found'; end if;
  if p_done and not it.done then
    update shared_items set done = true, done_by = uid, done_by_family = fid where id = p_item;
    update members set stars = stars + it.stars where family_id = fid and user_id = uid;
  elsif not p_done and it.done then
    update shared_items set done = false, done_by = null, done_by_family = null where id = p_item;
    if it.done_by_family = fid then
      update members set stars = greatest(0, stars - it.stars) where family_id = fid and user_id = it.done_by;
    end if;
  end if;
end $$;

-- Our friend code (parents only). Pass true for a new one; the old one stops working.
create function public.friend_code(p_new boolean default false)
returns text language plpgsql security definer set search_path = public as $$
declare fid uuid := my_family(); code text;
begin
  perform require_user();
  if fid is null or not is_parent(fid) then raise exception 'Only a parent can share the friend code'; end if;
  select friend_code into code from families where id = fid;
  if code is null or p_new then
    loop
      code := new_code();
      exit when not exists (select 1 from families where friend_code = code);
    end loop;
    update families set friend_code = code where id = fid;
  end if;
  return code;
end $$;

-- Link with the family whose friend code this is. Returns their name.
create function public.link_friend(p_code text)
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

create function public.unlink_friend(p_family uuid)
returns void language plpgsql security definer set search_path = public as $$
declare fid uuid := my_family();
begin
  perform require_user();
  if fid is null or not is_parent(fid) then raise exception 'Only a parent can unlink families'; end if;
  delete from friendships where family_a = least(fid, p_family) and family_b = greatest(fid, p_family);
end $$;

-- Friend families' events, as they chose to show them. "Away" events never
-- include the title, notes or picture: only the dates leave the database.
create function public.friend_events(p_from bigint, p_to bigint)
returns table (id uuid, family_id uuid, family_name text, visibility text, start_millis bigint,
               end_millis bigint, all_day boolean, title text, notes text, emoji text)
language sql stable security definer set search_path = public as $$
  with friends as (
    select case when f.family_a = my_family() then f.family_b else f.family_a end as fid,
           case when f.family_a = my_family() then f.name_b else f.name_a end as fname
    from friendships f
    where my_family() in (f.family_a, f.family_b)
  )
  select e.id, e.family_id, fr.fname, e.visibility, e.start_millis,
         greatest(e.end_millis, e.start_millis), e.all_day,
         case when e.visibility = 'full' then e.title else '' end,
         case when e.visibility = 'full' then e.notes else '' end,
         case when e.visibility = 'full' then e.emoji else '' end
  from events e join friends fr on fr.fid = e.family_id
  where e.visibility in ('away', 'full')
    and greatest(e.end_millis, e.start_millis) >= p_from
    and e.start_millis < p_to
  order by e.start_millis
$$;

-- Deletes the signed-in person's account and personal data: their profile, their place in
-- the family, their stars and their chat messages. Events and list items they added stay
-- with the family. A family they own passes to another parent (or another member), and a
-- family with nobody else in it is deleted with everything in it.
create function public.delete_my_account() returns void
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

-- ============================================================ Live updates

-- Lets the app hear about changes as they happen (Supabase Realtime).
do $$
begin
  if exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
    alter publication supabase_realtime add table
      public.profiles, public.families, public.members, public.events, public.lists, public.list_items,
      public.messages, public.rewards, public.shared_events, public.shared_event_families,
      public.shared_attendees, public.shared_items, public.shared_messages, public.friendships;
  end if;
end $$;
