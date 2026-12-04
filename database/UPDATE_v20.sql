-- DroidStore: обновление v20 — избранное и уведомления о новых версиях. Выполнить целиком (Run). Безопасно повторно.
create table if not exists favorites (
  user_id uuid not null references profiles(id) on delete cascade,
  app_id bigint not null references apps(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (user_id, app_id)
);
alter table favorites enable row level security;
drop policy if exists favorites_own on favorites;
create policy favorites_own on favorites for all to authenticated
  using (user_id = auth.uid()) with check (user_id = auth.uid());
grant select, insert, delete on favorites to authenticated;

-- Новая версия приложения: уведомляем всех, у кого оно в избранном
create or replace function notify_favorites_new_version() returns trigger
language plpgsql security definer set search_path = public as $$
declare app_title text;
begin
  select title into app_title from apps where id = new.app_id;
  insert into user_notifications (user_id, title, body)
  select f.user_id,
         'Обновление в избранном',
         '«' || coalesce(app_title, 'Приложение') || '» вышла версия ' || coalesce(new.version_name, '') || '.'
  from favorites f
  where f.app_id = new.app_id;
  return new;
end $$;

drop trigger if exists trg_notify_favorites on app_versions;
create trigger trg_notify_favorites
  after insert on app_versions
  for each row execute function notify_favorites_new_version();
notify pgrst, 'reload schema';
