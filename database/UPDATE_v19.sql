-- DroidStore: обновление v19 — голосование в событиях. Выполнить целиком (Run). Безопасно повторно.
alter table events add column if not exists options text[] not null default '{}';
alter table events drop constraint if exists events_kind_check;
alter table events add constraint events_kind_check check (kind in ('custom','top_downloads','top_rated','newest','vote'));

create table if not exists event_votes (
  event_id bigint not null references events(id) on delete cascade,
  user_id uuid not null references profiles(id) on delete cascade,
  option_index int not null check (option_index >= 0),
  created_at timestamptz not null default now(),
  primary key (event_id, user_id)
);
alter table event_votes enable row level security;
drop policy if exists event_votes_insert on event_votes;
create policy event_votes_insert on event_votes for insert to authenticated
  with check (user_id = auth.uid() and is_active());
drop policy if exists event_votes_update on event_votes;
create policy event_votes_update on event_votes for update to authenticated
  using (user_id = auth.uid() and is_active()) with check (user_id = auth.uid() and is_active());
drop policy if exists event_votes_select on event_votes;
create policy event_votes_select on event_votes for select to authenticated using (user_id = auth.uid());
grant select, insert, update on event_votes to authenticated;

-- Итоги голосования: сколько голосов у каждого варианта (видно всем, без имён)
create or replace function event_vote_counts(p_event_id bigint)
returns table(option_index int, votes bigint)
language sql stable security definer set search_path = public as $$
  select v.option_index, count(*) from event_votes v where v.event_id = p_event_id group by v.option_index
$$;
grant execute on function event_vote_counts(bigint) to anon, authenticated;

-- Закрыть или открыть событие (только администратор)
drop policy if exists events_admin on events;
create policy events_admin on events for all to authenticated
  using (is_staff('admin')) with check (is_staff('admin'));
notify pgrst, 'reload schema';
