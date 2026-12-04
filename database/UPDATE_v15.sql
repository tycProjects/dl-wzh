-- DroidStore: обновление v15 — администратор приостанавливает приложение до выяснения проблем. Выполнить целиком (Run).
create or replace function set_app_suspended(p_app_id bigint, p_suspend boolean, p_reason text)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not is_staff('admin') then raise exception 'forbidden'; end if;
  if p_suspend then
    update apps set status = 'suspended' where id = p_app_id and status = 'published';
  else
    update apps set status = 'published' where id = p_app_id and status = 'suspended';
  end if;
  if not found then raise exception 'app_not_changed'; end if;
  insert into audit_log (actor_id, action, target, details)
  values (auth.uid(), case when p_suspend then 'app.suspended' else 'app.restored' end,
          'app:' || p_app_id, jsonb_build_object('reason', nullif(trim(coalesce(p_reason,'')), '')));
end $$;
grant execute on function set_app_suspended(bigint, boolean, text) to authenticated;
notify pgrst, 'reload schema';
