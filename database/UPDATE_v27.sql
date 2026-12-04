-- DroidStore: обновление v27 — администратор удаляет аккаунт. Выполнить целиком (Run). Безопасно повторно.
-- Удаляет пользователя из auth.users; профиль и связанные данные удаляются каскадом.
create or replace function admin_delete_user(p_user uuid)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not is_staff('admin') then raise exception 'forbidden'; end if;
  if p_user = auth.uid() then raise exception 'cannot_delete_self'; end if;
  if exists (select 1 from profiles where id = p_user and role = 'owner') then raise exception 'cannot_delete_owner'; end if;
  insert into audit_log (actor_id, action, target, details)
  values (auth.uid(), 'user.deleted', 'user:' || p_user, '{}'::jsonb);
  delete from auth.users where id = p_user;
end $$;
grant execute on function admin_delete_user(uuid) to authenticated;
notify pgrst, 'reload schema';
