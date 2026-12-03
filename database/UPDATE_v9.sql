-- DroidStore: обновление v9 — владелец выпускает обновление опубликованного приложения.
-- Выполнить целиком (Run). Безопасно повторно.

-- Метаданные: владелец может менять приложение в любом статусе, кроме удалённого
drop policy if exists apps_update_owner on apps;
create policy apps_update_owner on apps for update to authenticated
  using (
    status <> 'removed'
    and exists (select 1 from studios s where s.id = apps.studio_id and s.owner_id = auth.uid())
  )
  with check (
    exists (select 1 from studios s where s.id = apps.studio_id and s.owner_id = auth.uid())
  );

-- Новая версия (APK): можно добавить к приложению в любом статусе, кроме удалённого
drop policy if exists versions_insert on app_versions;
create policy versions_insert on app_versions for insert to authenticated
  with check (
    uploaded_by = auth.uid()
    and exists (
      select 1 from apps a join studios s on s.id = a.studio_id
      where a.id = app_id and s.owner_id = auth.uid()
        and a.status not in ('removed','security_scan')
    )
  );

-- Отправка на проверку: теперь и для опубликованного приложения (выпуск обновления)
create or replace function submit_app(p_app_id bigint) returns text
language plpgsql security definer set search_path = public as $$
begin
  if not exists (
    select 1 from apps a join studios s on s.id = a.studio_id
    where a.id = p_app_id and s.owner_id = auth.uid()
      and a.status in ('draft','changes_requested','rejected','published','approved')
  ) then raise exception 'forbidden'; end if;
  if not exists (select 1 from app_versions where app_id = p_app_id) then raise exception 'apk_required'; end if;
  update apps set status = 'security_scan' where id = p_app_id;
  return 'APP-' || p_app_id;
end $$;
grant execute on function submit_app(bigint) to authenticated;

notify pgrst, 'reload schema';
