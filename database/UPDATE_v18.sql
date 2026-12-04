-- DroidStore: обновление v18 — честный счётчик скачиваний (один пользователь — один раз) и кубки. Выполнить целиком (Run).

-- 1. Скачивания: один пользователь засчитывается один раз на приложение; владелец не засчитывается
alter table download_events add column if not exists user_id uuid;
delete from download_events where user_id is null;
create unique index if not exists download_events_user_app on download_events(app_id, user_id);

create or replace function increment_downloads(p_app_id bigint) returns void
language plpgsql security definer set search_path = public as $$
begin
  if auth.uid() is null then return; end if;
  if not exists (select 1 from apps where id = p_app_id and status in ('published','suspended')) then return; end if;
  if exists (select 1 from apps a join studios s on s.id = a.studio_id
             where a.id = p_app_id and s.owner_id = auth.uid()) then return; end if;
  insert into download_events (app_id, user_id) values (p_app_id, auth.uid())
  on conflict (app_id, user_id) do nothing;
  if found then
    update apps set downloads = downloads + 1 where id = p_app_id;
  end if;
end $$;
grant execute on function increment_downloads(bigint) to authenticated;

-- 2. Кубки (награды) для приложений и студий
create table if not exists trophies (
  id bigserial primary key,
  target_kind text not null check (target_kind in ('app','studio')),
  target_id bigint not null,
  title text not null check (char_length(title) between 1 and 80),
  created_at timestamptz not null default now()
);
alter table trophies enable row level security;
drop policy if exists trophies_read on trophies;
create policy trophies_read on trophies for select to anon, authenticated using (true);
drop policy if exists trophies_admin on trophies;
create policy trophies_admin on trophies for all to authenticated
  using (is_staff('admin')) with check (is_staff('admin'));
grant select on trophies to anon, authenticated;
grant insert, update, delete on trophies to authenticated;
grant usage, select on sequence trophies_id_seq to authenticated;
notify pgrst, 'reload schema';
