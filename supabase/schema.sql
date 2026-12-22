-- Fun Farm — таблица рейтинга для Supabase
-- Выполнить в Supabase: SQL Editor → New query → вставить всё → Run.
-- ПЕРЕД ЭТИМ: Authentication → Providers → Anonymous sign-ins → включить (ON).

create table if not exists public.leaderboard (
  user_id    uuid primary key references auth.users(id) on delete cascade,
  name       text   not null default 'Игрок',
  avatar     text   not null default '',
  xp         bigint not null default 0 check (xp >= 0),
  coins      bigint not null default 0 check (coins >= 0),
  updated_at timestamptz not null default now()
);

alter table public.leaderboard enable row level security;

-- Читать рейтинг может кто угодно (в т.ч. без входа)
drop policy if exists "leaderboard read all" on public.leaderboard;
create policy "leaderboard read all"
  on public.leaderboard for select
  using (true);

-- Писать (создавать) можно только свою строку
drop policy if exists "leaderboard insert own" on public.leaderboard;
create policy "leaderboard insert own"
  on public.leaderboard for insert
  to authenticated
  with check (auth.uid() = user_id);

-- Обновлять можно только свою строку
drop policy if exists "leaderboard update own" on public.leaderboard;
create policy "leaderboard update own"
  on public.leaderboard for update
  to authenticated
  using (auth.uid() = user_id)
  with check (auth.uid() = user_id);

grant select on public.leaderboard to anon, authenticated;
grant insert, update on public.leaderboard to authenticated;

-- (необязательно) индекс для быстрой сортировки по опыту
create index if not exists leaderboard_xp_idx on public.leaderboard (xp desc);
