-- DroidStore: обновление v23 — уведомления о кубках и решениях по заявкам. Выполнить целиком (Run). Безопасно повторно.

-- 1. Кубок выдан: владелец студии (или студии приложения) получает уведомление
create or replace function notify_trophy_awarded() returns trigger
language plpgsql security definer set search_path = public as $$
declare owner_uid uuid;
begin
  if new.target_kind = 'studio' then
    select s.owner_id into owner_uid from studios s where s.id = new.target_id;
  else
    select s.owner_id into owner_uid from apps a join studios s on s.id = a.studio_id where a.id = new.target_id;
  end if;
  if owner_uid is not null then
    insert into user_notifications (user_id, title, body)
    values (owner_uid, 'Новый кубок', 'Вам выдан кубок «' || new.title || '».');
  end if;
  return new;
end $$;

drop trigger if exists trg_notify_trophy on trophies;
create trigger trg_notify_trophy after insert on trophies
  for each row execute function notify_trophy_awarded();

-- 2. Решение по заявке на галочку: уведомление заявителю
create or replace function decide_verification(p_id bigint, p_approve boolean)
returns void language plpgsql security definer set search_path = public as $$
declare r verification_requests%rowtype;
begin
  if not is_staff('admin') then raise exception 'forbidden'; end if;
  select * into r from verification_requests where id = p_id and status = 'pending';
  if not found then raise exception 'request_not_found'; end if;
  update verification_requests set status = case when p_approve then 'approved' else 'rejected' end where id = p_id;
  if p_approve then
    if r.kind = 'studio' then
      update studios set badges = array_append(array_remove(badges, 'verified_studio'), 'verified_studio')
       where id = r.target_id::bigint;
    else
      update profiles set badges = array_append(array_remove(badges, 'verified_developer'), 'verified_developer')
       where id = r.user_id;
    end if;
  end if;
  insert into user_notifications (user_id, title, body)
  values (r.user_id,
          case when p_approve then 'Заявка одобрена' else 'Заявка отклонена' end,
          case when p_approve then 'Галочка выдана. Спасибо!' else 'Заявка на галочку отклонена. Можно отправить новую с подробностями.' end);
  insert into audit_log (actor_id, action, target, details)
  values (auth.uid(), case when p_approve then 'verification.approved' else 'verification.rejected' end,
          r.kind || ':' || r.target_id, jsonb_build_object('request', p_id));
end $$;
grant execute on function decide_verification(bigint, boolean) to authenticated;
notify pgrst, 'reload schema';
