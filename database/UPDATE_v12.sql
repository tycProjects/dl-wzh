-- DroidStore: обновление v12 — фото и видео в событиях, технические работы. Выполнить целиком (Run). Безопасно повторно.
alter table events add column if not exists image_path text;
alter table events add column if not exists video_path text;

create table if not exists app_settings (
  key text primary key,
  value jsonb not null default '{}'::jsonb,
  updated_at timestamptz not null default now()
);
alter table app_settings enable row level security;
drop policy if exists app_settings_read on app_settings;
create policy app_settings_read on app_settings for select to anon, authenticated using (true);
drop policy if exists app_settings_admin on app_settings;
create policy app_settings_admin on app_settings for all to authenticated
  using (is_staff('admin')) with check (is_staff('admin'));
grant select on app_settings to anon, authenticated;
grant insert, update, delete on app_settings to authenticated;
notify pgrst, 'reload schema';

-- Пример: последняя версия приложения для проверки обновления (замените version и url на свои)
-- insert into app_settings (key, value) values ('app_update', '{"version":"0.11.0","url":"https://example.com/droidstore-0.11.0.apk"}') on conflict (key) do update set value = excluded.value;
