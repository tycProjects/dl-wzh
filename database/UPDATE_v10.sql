-- DroidStore: обновление v10 — события и подборки (создаёт администратор). Выполнить целиком (Run). Безопасно повторно.
create table if not exists events (
  id bigserial primary key,
  title text not null check (char_length(title) between 1 and 120),
  body text not null default '',
  kind text not null check (kind in ('custom','top_downloads','top_rated','newest')),
  app_ids bigint[] not null default '{}',
  active boolean not null default true,
  created_at timestamptz not null default now()
);
alter table events enable row level security;
drop policy if exists events_read on events;
create policy events_read on events for select to anon, authenticated using (active = true);
drop policy if exists events_admin on events;
create policy events_admin on events for all to authenticated
  using (is_staff('admin')) with check (is_staff('admin'));
grant select on events to anon, authenticated;
grant insert, update, delete on events to authenticated;
grant usage, select on sequence events_id_seq to authenticated;
notify pgrst, 'reload schema';
