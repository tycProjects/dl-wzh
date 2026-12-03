-- DroidStore: обновление v24 — отчёты об ошибках приложения (видит администратор). Выполнить целиком (Run). Безопасно повторно.
create table if not exists crash_reports (
  id bigserial primary key,
  user_id uuid references profiles(id) on delete set null,
  app_version text not null default '',
  device text not null default '',
  android text not null default '',
  message text not null default '' check (char_length(message) <= 8000),
  created_at timestamptz not null default now()
);
alter table crash_reports enable row level security;
drop policy if exists crash_reports_insert on crash_reports;
create policy crash_reports_insert on crash_reports for insert to anon, authenticated with check (true);
drop policy if exists crash_reports_admin on crash_reports;
create policy crash_reports_admin on crash_reports for select to authenticated using (is_staff('admin'));
grant insert on crash_reports to anon, authenticated;
grant select on crash_reports to authenticated;
grant usage, select on sequence crash_reports_id_seq to anon, authenticated;
notify pgrst, 'reload schema';
