-- DroidStore: обновление v26 — администратор закрывает версии приложения. Выполнить целиком (Run). Безопасно повторно.
alter table app_versions add column if not exists closed boolean not null default false;
alter table app_versions add column if not exists closed_reason text;

-- Закрыть или открыть версию может только администратор
create or replace function set_version_closed(p_version_id bigint, p_closed boolean, p_reason text)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not is_staff('admin') then raise exception 'forbidden'; end if;
  update app_versions
     set closed = p_closed,
         closed_reason = case when p_closed then nullif(trim(coalesce(p_reason,'')), '') else null end
   where id = p_version_id;
  if not found then raise exception 'version_not_found'; end if;
  insert into audit_log (actor_id, action, target, details)
  values (auth.uid(), case when p_closed then 'version.closed' else 'version.opened' end,
          'version:' || p_version_id, jsonb_build_object('reason', nullif(trim(coalesce(p_reason,'')), '')));
end $$;
grant execute on function set_version_closed(bigint, boolean, text) to authenticated;
notify pgrst, 'reload schema';
