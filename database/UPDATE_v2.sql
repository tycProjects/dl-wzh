-- DroidStore: обновление v2. Выполнить целиком в SQL Editor (Run). Безопасно запускать повторно.

-- 1. Отправка на модерацию без обязательных скриншотов и иконки (нужен только APK)
create or replace function submit_app(p_app_id bigint) returns text
language plpgsql security definer set search_path = public as $$
begin
  if not exists (
    select 1 from apps a join studios s on s.id = a.studio_id
    where a.id = p_app_id and s.owner_id = auth.uid()
      and a.status in ('draft','changes_requested','rejected')
  ) then raise exception 'forbidden'; end if;
  if not exists (select 1 from app_versions where app_id = p_app_id) then raise exception 'apk_required'; end if;
  update apps set status = 'security_scan' where id = p_app_id;
  return 'APP-' || p_app_id;
end $$;
grant execute on function submit_app(bigint) to authenticated;

notify pgrst, 'reload schema';
