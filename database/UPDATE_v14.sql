-- DroidStore: обновление v14 — причина блокировки. Выполнить целиком (Run). Безопасно повторно.
alter table profiles add column if not exists ban_reason text;

create or replace function set_user_block(p_user uuid, p_blocked boolean, p_reason text)
returns void language plpgsql security definer set search_path = public as $$
declare target_role text;
begin
  if not is_staff('admin') then raise exception 'forbidden'; end if;
  if p_user = auth.uid() then raise exception 'cannot_block_self'; end if;
  select role into target_role from profiles where id = p_user;
  if target_role is null then raise exception 'user_not_found'; end if;
  if target_role = 'owner' then raise exception 'cannot_block_owner'; end if;
  update profiles
     set blocked = p_blocked,
         ban_reason = case when p_blocked then nullif(trim(coalesce(p_reason, '')), '') else null end
   where id = p_user;
  insert into audit_log (actor_id, action, target, details)
  values (auth.uid(), case when p_blocked then 'user.blocked' else 'user.unblocked' end,
          'user:' || p_user, jsonb_build_object('reason', p_reason));
end $$;
grant execute on function set_user_block(uuid, boolean, text) to authenticated;

notify pgrst, 'reload schema';
