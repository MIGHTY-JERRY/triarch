-- =====================================================================
--  TRIARCH  -  Supabase backend (run once in: SQL Editor -> New query)
--  Safe to re-run: everything is created idempotently.
-- =====================================================================

-- ---------- profiles --------------------------------------------------
create table if not exists public.profiles (
  id            uuid primary key references auth.users(id) on delete cascade,
  username      text not null unique check (username ~ '^[a-z0-9_]{3,16}$'),
  display_name  text not null check (char_length(display_name) between 1 and 24),
  bio           text not null default '' check (char_length(bio) <= 140),
  avatar_color  int  not null default 0 check (avatar_color between 0 and 7),
  games_played  int  not null default 0,
  wins          int  not null default 0,
  created_at    timestamptz not null default now()
);

create or replace function public.handle_new_user()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  insert into public.profiles (id, username, display_name, avatar_color)
  values (
    new.id,
    lower(new.raw_user_meta_data->>'username'),
    left(coalesce(new.raw_user_meta_data->>'username', 'player'), 24),
    (abs(hashtext(new.id::text)) % 8)
  );
  return new;
end $$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_new_user();

-- ---------- lobbies ---------------------------------------------------
create table if not exists public.lobbies (
  id          uuid primary key default gen_random_uuid(),
  code        text not null unique,
  host_id     uuid not null references public.profiles(id) on delete cascade,
  mode        text not null default 'last_king' check (mode in ('last_king','points')),
  status      text not null default 'waiting' check (status in ('waiting','playing','finished')),
  state       jsonb,
  version     int  not null default 0,
  created_at  timestamptz not null default now()
);

create table if not exists public.lobby_players (
  lobby_id   uuid not null references public.lobbies(id) on delete cascade,
  user_id    uuid not null references public.profiles(id) on delete cascade,
  seat       int  not null check (seat between 0 and 2),
  joined_at  timestamptz not null default now(),
  primary key (lobby_id, user_id),
  unique (lobby_id, seat)
);
create index if not exists lobby_players_user_idx on public.lobby_players(user_id);

-- ---------- row level security ---------------------------------------
alter table public.profiles       enable row level security;
alter table public.lobbies        enable row level security;
alter table public.lobby_players  enable row level security;

drop policy if exists "profiles readable"      on public.profiles;
drop policy if exists "profiles self update"   on public.profiles;
drop policy if exists "lobbies readable"       on public.lobbies;
drop policy if exists "lobbies players update" on public.lobbies;
drop policy if exists "lobby players readable" on public.lobby_players;

create policy "profiles readable" on public.profiles
  for select to authenticated using (true);
create policy "profiles self update" on public.profiles
  for update to authenticated using ((select auth.uid()) = id) with check ((select auth.uid()) = id);

create policy "lobbies readable" on public.lobbies
  for select to authenticated using (true);
create policy "lobbies players update" on public.lobbies
  for update to authenticated
  using (exists (select 1 from public.lobby_players lp where lp.lobby_id = lobbies.id and lp.user_id = (select auth.uid())))
  with check (exists (select 1 from public.lobby_players lp where lp.lobby_id = lobbies.id and lp.user_id = (select auth.uid())));

create policy "lobby players readable" on public.lobby_players
  for select to authenticated using (true);

-- Column level privileges: players may only edit what they should edit.
revoke all on public.profiles, public.lobbies, public.lobby_players from anon, authenticated;
grant select on public.profiles, public.lobbies, public.lobby_players to authenticated;
grant update (display_name, bio, avatar_color) on public.profiles to authenticated;
grant update (state, version, status) on public.lobbies to authenticated;

-- ---------- game functions (called by the app via RPC) ----------------
create or replace function public.create_lobby(p_mode text default 'last_king')
returns public.lobbies language plpgsql security definer set search_path = public as $$
declare
  alphabet constant text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  v_code text; v_row public.lobbies; i int; tries int := 0;
begin
  if auth.uid() is null then raise exception 'Not signed in'; end if;
  if p_mode not in ('last_king','points') then raise exception 'Unknown game mode'; end if;
  loop
    v_code := '';
    for i in 1..5 loop
      v_code := v_code || substr(alphabet, 1 + floor(random() * length(alphabet))::int, 1);
    end loop;
    begin
      insert into public.lobbies (code, host_id, mode) values (v_code, auth.uid(), p_mode) returning * into v_row;
      exit;
    exception when unique_violation then
      tries := tries + 1;
      if tries > 20 then raise exception 'Could not create a lobby code, try again'; end if;
    end;
  end loop;
  insert into public.lobby_players (lobby_id, user_id, seat) values (v_row.id, auth.uid(), 0);
  return v_row;
end $$;

create or replace function public.join_lobby(p_code text)
returns public.lobbies language plpgsql security definer set search_path = public as $$
declare v_row public.lobbies; v_seat int; v_count int;
begin
  if auth.uid() is null then raise exception 'Not signed in'; end if;
  select * into v_row from public.lobbies where code = upper(trim(p_code));
  if not found then raise exception 'No lobby with that code'; end if;
  if exists (select 1 from public.lobby_players where lobby_id = v_row.id and user_id = auth.uid()) then
    return v_row;  -- already inside: just rejoin
  end if;
  if v_row.status <> 'waiting' then raise exception 'That game has already started'; end if;
  select count(*) into v_count from public.lobby_players where lobby_id = v_row.id;
  if v_count >= 3 then raise exception 'That lobby is full'; end if;
  select s into v_seat from generate_series(0,2) s
    where s not in (select seat from public.lobby_players where lobby_id = v_row.id) order by s limit 1;
  insert into public.lobby_players (lobby_id, user_id, seat) values (v_row.id, auth.uid(), v_seat);
  return v_row;
end $$;

create or replace function public.leave_lobby(p_lobby uuid)
returns void language plpgsql security definer set search_path = public as $$
declare v_row public.lobbies; v_next uuid;
begin
  select * into v_row from public.lobbies where id = p_lobby;
  if not found or v_row.status <> 'waiting' then return; end if;
  delete from public.lobby_players where lobby_id = p_lobby and user_id = auth.uid();
  select user_id into v_next from public.lobby_players where lobby_id = p_lobby order by seat limit 1;
  if v_next is null then
    delete from public.lobbies where id = p_lobby;
  elsif v_row.host_id = auth.uid() then
    update public.lobbies set host_id = v_next where id = p_lobby;
  end if;
end $$;

create or replace function public.start_game(p_lobby uuid, p_state jsonb)
returns public.lobbies language plpgsql security definer set search_path = public as $$
declare v_row public.lobbies; v_count int;
begin
  select * into v_row from public.lobbies where id = p_lobby for update;
  if not found then raise exception 'Lobby not found'; end if;
  if v_row.host_id <> auth.uid() then raise exception 'Only the host can start the game'; end if;
  if v_row.status = 'playing' then raise exception 'The game is already running'; end if;
  select count(*) into v_count from public.lobby_players where lobby_id = p_lobby;
  if v_count <> 3 then raise exception 'You need exactly 3 players'; end if;
  update public.lobbies set state = p_state, status = 'playing', version = version + 1
    where id = p_lobby returning * into v_row;
  return v_row;
end $$;

-- Win / games-played counters are updated server-side when a game finishes.
create or replace function public.on_lobby_finished()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if new.status = 'finished' and old.status = 'playing' then
    update public.profiles p set games_played = p.games_played + 1
      from public.lobby_players lp where lp.lobby_id = new.id and lp.user_id = p.id;
    if coalesce((new.state->>'draw')::boolean, false) = false then
      update public.profiles p set wins = p.wins + 1
        from public.lobby_players lp
        where lp.lobby_id = new.id and lp.user_id = p.id and (new.state->'winners') @> to_jsonb(lp.seat);
    end if;
  end if;
  return new;
end $$;

drop trigger if exists lobby_finished on public.lobbies;
create trigger lobby_finished after update of status on public.lobbies
  for each row execute function public.on_lobby_finished();

revoke execute on function public.create_lobby(text), public.join_lobby(text),
  public.leave_lobby(uuid), public.start_game(uuid, jsonb) from public, anon;
grant execute on function public.create_lobby(text), public.join_lobby(text),
  public.leave_lobby(uuid), public.start_game(uuid, jsonb) to authenticated;
revoke execute on function public.handle_new_user(), public.on_lobby_finished() from public, anon, authenticated;
