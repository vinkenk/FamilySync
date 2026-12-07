-- Adds video calls to a project set up before they existed.
-- Paste this whole file into the SQL Editor and press Run. Running it again does no harm.
-- New projects just run schema.sql, which already has all of this.
begin;
set local client_min_messages = warning;

-- The family's video call link (a Messenger group, WhatsApp, Meet or Zoom link). Parents set it.
alter table public.families add column if not exists call_link text not null default '';
alter table public.families drop constraint if exists families_call_link_https;
alter table public.families add constraint families_call_link_https
  check (call_link = '' or call_link ~ '^https://[^[:space:]]+$');
alter table public.families drop constraint if exists families_call_link_len;
alter table public.families add constraint families_call_link_len check (length(call_link) <= 500);

-- Each person's Messenger username, so the family can video call them.
alter table public.members add column if not exists messenger text not null default '';
alter table public.members drop constraint if exists members_messenger_format;
alter table public.members add constraint members_messenger_format
  check (messenger ~ '^[A-Za-z0-9.]{0,50}$');

create or replace function public.set_call_link(p_link text) returns void
language plpgsql security definer set search_path = public as $$
declare uid uuid := require_user(); fid uuid := my_family();
begin
  if fid is null or not is_parent(fid) then raise exception 'Only a parent can set the family call'; end if;
  update families set call_link = trim(coalesce(p_link, '')) where id = fid;
end $$;

create or replace function public.set_my_messenger(p_username text) returns void
language plpgsql security definer set search_path = public as $$
declare uid uuid := require_user();
begin
  update members set messenger = trim(coalesce(p_username, '')) where user_id = uid;
  if not found then raise exception 'You are not in a family'; end if;
end $$;

-- Only signed-in people may call them.
revoke execute on function public.set_call_link(text), public.set_my_messenger(text) from public, anon;
grant execute on function public.set_call_link(text), public.set_my_messenger(text) to authenticated;
commit;
