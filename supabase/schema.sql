-- =====================================================================
-- Returna – Supabase database setup
-- Run this whole file once in: Supabase Dashboard → SQL Editor → New query → Run
-- It is safe to run again (it drops/recreates policies, triggers and functions).
-- =====================================================================

-- ---------------------------------------------------------------------
-- 1. PROFILES (one row per signed-up student)
-- ---------------------------------------------------------------------
create table if not exists public.profiles (
  id          uuid primary key references auth.users (id) on delete cascade,
  name        text not null default 'Student',
  created_at  timestamptz not null default now()
);

alter table public.profiles enable row level security;

drop policy if exists "Profiles are visible to signed-in users" on public.profiles;
create policy "Profiles are visible to signed-in users"
  on public.profiles for select to authenticated using (true);

drop policy if exists "Users update their own profile" on public.profiles;
create policy "Users update their own profile"
  on public.profiles for update to authenticated
  using (id = auth.uid()) with check (id = auth.uid());

-- Create the profile automatically when someone signs up.
create or replace function public.handle_new_user()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  insert into public.profiles (id, name)
  values (
    new.id,
    coalesce(nullif(trim(new.raw_user_meta_data ->> 'name'), ''), split_part(new.email, '@', 1))
  )
  on conflict (id) do nothing;
  return new;
end;
$$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_new_user();

-- ---------------------------------------------------------------------
-- 2. ITEMS (lost and found posts)
-- ---------------------------------------------------------------------
create table if not exists public.items (
  id           bigint generated always as identity primary key,
  title        text not null check (char_length(title) between 1 and 120),
  description  text not null default '',
  category     text not null check (category in ('ELECTRONICS','KEYS','WALLET','CLOTHING','BOOKS','OTHER')),
  status       text not null check (status in ('LOST','FOUND','CLAIMED')),
  reported_as  text not null check (reported_as in ('LOST','FOUND')),
  location     text not null,
  date_millis  bigint not null,
  image_url    text,
  owner_id     uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  created_at   timestamptz not null default now()
);

create index if not exists items_created_at_idx on public.items (created_at desc);

alter table public.items enable row level security;

drop policy if exists "Items are visible to signed-in users" on public.items;
create policy "Items are visible to signed-in users"
  on public.items for select to authenticated using (true);

drop policy if exists "Users create their own items" on public.items;
create policy "Users create their own items"
  on public.items for insert to authenticated with check (owner_id = auth.uid());

drop policy if exists "Users update their own items" on public.items;
create policy "Users update their own items"
  on public.items for update to authenticated
  using (owner_id = auth.uid()) with check (owner_id = auth.uid());

drop policy if exists "Users delete their own items" on public.items;
create policy "Users delete their own items"
  on public.items for delete to authenticated using (owner_id = auth.uid());

-- ---------------------------------------------------------------------
-- 3. MESSAGES (1-on-1 chat)
-- ---------------------------------------------------------------------
create table if not exists public.messages (
  id           bigint generated always as identity primary key,
  sender_id    uuid not null default auth.uid() references public.profiles (id) on delete cascade,
  receiver_id  uuid not null references public.profiles (id) on delete cascade,
  text         text not null check (char_length(text) between 1 and 2000),
  created_at   timestamptz not null default now()
);

create index if not exists messages_pair_idx on public.messages (sender_id, receiver_id, created_at);

alter table public.messages enable row level security;

drop policy if exists "Users read their own conversations" on public.messages;
create policy "Users read their own conversations"
  on public.messages for select to authenticated
  using (auth.uid() = sender_id or auth.uid() = receiver_id);

drop policy if exists "Users send messages as themselves" on public.messages;
create policy "Users send messages as themselves"
  on public.messages for insert to authenticated
  with check (sender_id = auth.uid() and receiver_id <> auth.uid());

-- ---------------------------------------------------------------------
-- 4. NOTIFICATIONS (alerts; created by the triggers below)
-- ---------------------------------------------------------------------
create table if not exists public.notifications (
  id            bigint generated always as identity primary key,
  user_id       uuid not null references public.profiles (id) on delete cascade,
  title         text not null,
  message       text not null,
  type          text not null check (type in ('MATCH','MESSAGE','SYSTEM')),
  is_read       boolean not null default false,
  item_id       bigint references public.items (id) on delete set null,
  chat_user_id  uuid references public.profiles (id) on delete set null,
  created_at    timestamptz not null default now()
);

create index if not exists notifications_user_idx on public.notifications (user_id, created_at desc);

alter table public.notifications enable row level security;

drop policy if exists "Users read their own notifications" on public.notifications;
create policy "Users read their own notifications"
  on public.notifications for select to authenticated using (user_id = auth.uid());

drop policy if exists "Users update their own notifications" on public.notifications;
create policy "Users update their own notifications"
  on public.notifications for update to authenticated
  using (user_id = auth.uid()) with check (user_id = auth.uid());

drop policy if exists "Users delete their own notifications" on public.notifications;
create policy "Users delete their own notifications"
  on public.notifications for delete to authenticated using (user_id = auth.uid());

-- New chat message → alert for the receiver.
create or replace function public.notify_new_message()
returns trigger language plpgsql security definer set search_path = public as $$
declare
  sender_name text;
begin
  select name into sender_name from public.profiles where id = new.sender_id;
  insert into public.notifications (user_id, title, message, type, chat_user_id)
  values (new.receiver_id, 'New message from ' || coalesce(sender_name, 'a student'),
          left(new.text, 140), 'MESSAGE', new.sender_id);
  return new;
end;
$$;

drop trigger if exists on_message_created on public.messages;
create trigger on_message_created
  after insert on public.messages
  for each row execute function public.notify_new_message();

-- New item → look for possible matches (opposite status, same category).
create or replace function public.notify_new_item()
returns trigger language plpgsql security definer set search_path = public as $$
declare
  match_row public.items%rowtype;
  opposite  text := case when new.status = 'LOST' then 'FOUND' else 'LOST' end;
  any_match boolean := false;
begin
  for match_row in
    select * from public.items
    where status = opposite
      and category = new.category
      and owner_id <> new.owner_id
    order by created_at desc
    limit 5
  loop
    any_match := true;
    -- Alert for the person who just posted
    insert into public.notifications (user_id, title, message, type, item_id)
    values (new.owner_id, 'Possible match found',
            '"' || match_row.title || '" was reported ' || lower(opposite) || ' at ' || match_row.location || '. Could it be the one?',
            'MATCH', match_row.id);
    -- Alert for the owner of the matching post
    insert into public.notifications (user_id, title, message, type, item_id)
    values (match_row.owner_id, 'Possible match for "' || match_row.title || '"',
            'Someone reported "' || new.title || '" as ' || lower(new.status) || ' at ' || new.location || '.',
            'MATCH', new.id);
  end loop;

  if not any_match then
    insert into public.notifications (user_id, title, message, type, item_id)
    values (new.owner_id, 'Your post is live',
            '"' || new.title || '" is now visible to students. We''ll alert you about matches.',
            'SYSTEM', new.id);
  end if;
  return new;
end;
$$;

drop trigger if exists on_item_created on public.items;
create trigger on_item_created
  after insert on public.items
  for each row execute function public.notify_new_item();

-- Item marked as recovered → alert for its owner.
create or replace function public.notify_item_recovered()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if new.status = 'CLAIMED' and old.status <> 'CLAIMED' then
    insert into public.notifications (user_id, title, message, type, item_id)
    values (new.owner_id, 'Item recovered 🎉',
            '"' || new.title || '" was marked as recovered. Your reputation went up!',
            'SYSTEM', new.id);
  end if;
  return new;
end;
$$;

drop trigger if exists on_item_updated on public.items;
create trigger on_item_updated
  after update of status on public.items
  for each row execute function public.notify_item_recovered();

-- ---------------------------------------------------------------------
-- 5. STORAGE (item photos, public bucket)
-- Photos are stored as item-images/<user id>/<random>.jpg
-- ---------------------------------------------------------------------
insert into storage.buckets (id, name, public)
values ('item-images', 'item-images', true)
on conflict (id) do update set public = true;

drop policy if exists "Users upload photos to their own folder" on storage.objects;
create policy "Users upload photos to their own folder"
  on storage.objects for insert to authenticated
  with check (bucket_id = 'item-images' and (storage.foldername(name))[1] = auth.uid()::text);

drop policy if exists "Users delete photos in their own folder" on storage.objects;
create policy "Users delete photos in their own folder"
  on storage.objects for delete to authenticated
  using (bucket_id = 'item-images' and (storage.foldername(name))[1] = auth.uid()::text);

-- Deleting a file through the API also needs read access to it.
drop policy if exists "Users read photos in their own folder" on storage.objects;
create policy "Users read photos in their own folder"
  on storage.objects for select to authenticated
  using (bucket_id = 'item-images' and (storage.foldername(name))[1] = auth.uid()::text);

-- ---------------------------------------------------------------------
-- 6. API ACCESS
-- Newer Supabase projects don't expose new tables to the app automatically,
-- so grant signed-in users access explicitly (Row Level Security above still
-- decides which rows each user can see or change).
-- ---------------------------------------------------------------------
grant usage on schema public to anon, authenticated;
grant select, insert, update, delete on public.profiles, public.items, public.messages, public.notifications to authenticated;
grant usage, select on all sequences in schema public to authenticated;
