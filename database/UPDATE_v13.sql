-- DroidStore: обновление v13 — блокировка записи в базе для заблокированных и статистика скачиваний по дням.
-- Выполнить целиком (Run). Безопасно повторно.

-- 1. Активен ли текущий пользователь (не заблокирован)
create or replace function is_active() returns boolean
language sql stable security definer set search_path = public as $$
  select not coalesce((select blocked from profiles where id = auth.uid()), false)
$$;
grant execute on function is_active() to authenticated;

-- 2. Заблокированный не может писать ни в одну таблицу (ограничение действует вместе с остальными правилами)
do $$
declare t text;
begin
  foreach t in array array['messages','reports','ratings','apps','studios','app_versions','push_tokens','events'] loop
    execute format('drop policy if exists block_writes_%1$s on %1$s', t);
    execute format('create policy block_writes_%1$s on %1$s as restrictive for insert to authenticated with check (is_active())', t);
    execute format('drop policy if exists block_updates_%1$s on %1$s', t);
    execute format('create policy block_updates_%1$s on %1$s as restrictive for update to authenticated using (is_active()) with check (is_active())', t);
  end loop;
end $$;

-- 3. Журнал скачиваний: каждое скачивание записывается, админ видит график по дням
create table if not exists download_events (
  id bigserial primary key,
  app_id bigint not null references apps(id) on delete cascade,
  created_at timestamptz not null default now()
);
alter table download_events enable row level security;
drop policy if exists download_events_admin on download_events;
create policy download_events_admin on download_events for select to authenticated using (is_staff('admin'));
grant select on download_events to authenticated;

create or replace function increment_downloads(p_app_id bigint) returns void
language plpgsql security definer set search_path = public as $$
begin
  update apps set downloads = downloads + 1 where id = p_app_id and status = 'published';
  if found then
    insert into download_events (app_id) values (p_app_id);
  end if;
end $$;
grant execute on function increment_downloads(bigint) to anon, authenticated;

notify pgrst, 'reload schema';
