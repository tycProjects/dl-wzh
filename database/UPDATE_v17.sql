-- DroidStore: обновление v17 — уведомления пользователям. Выполнить целиком (Run). Безопасно повторно.
create table if not exists user_notifications (
  id bigserial primary key,
  user_id uuid not null references profiles(id) on delete cascade,
  title text not null,
  body text not null default '',
  is_read boolean not null default false,
  created_at timestamptz not null default now()
);
alter table user_notifications enable row level security;
drop policy if exists user_notifications_own on user_notifications;
create policy user_notifications_own on user_notifications for select to authenticated using (user_id = auth.uid());
drop policy if exists user_notifications_mark on user_notifications;
create policy user_notifications_mark on user_notifications for update to authenticated using (user_id = auth.uid()) with check (user_id = auth.uid());
grant select, update on user_notifications to authenticated;

-- Приостановка приложения: владелец студии получает уведомление с причиной
create or replace function set_app_suspended(p_app_id bigint, p_suspend boolean, p_reason text)
returns void language plpgsql security definer set search_path = public as $$
declare owner_id uuid; app_title text;
begin
  if not is_staff('admin') then raise exception 'forbidden'; end if;
  select s.owner_id, a.title into owner_id, app_title from apps a join studios s on s.id = a.studio_id where a.id = p_app_id;
  if p_suspend then
    update apps set status = 'suspended',
                    restriction_reason = nullif(trim(coalesce(p_reason,'')), '')
     where id = p_app_id and status = 'published';
  else
    update apps set status = 'published', restriction_reason = null
     where id = p_app_id and status = 'suspended';
  end if;
  if not found then raise exception 'app_not_changed'; end if;
  insert into audit_log (actor_id, action, target, details)
  values (auth.uid(), case when p_suspend then 'app.suspended' else 'app.restored' end,
          'app:' || p_app_id, jsonb_build_object('reason', nullif(trim(coalesce(p_reason,'')), '')));
  insert into user_notifications (user_id, title, body)
  values (owner_id,
          case when p_suspend then 'Приложение ограничено' else 'Ограничение снято' end,
          case when p_suspend
               then '«' || app_title || '» ограничено администрацией. Причина: ' || coalesce(nullif(trim(coalesce(p_reason,'')), ''), 'не указана') || '.'
               else '«' || app_title || '» снова доступно в каталоге.' end);
end $$;
grant execute on function set_app_suspended(bigint, boolean, text) to authenticated;

-- Тестовое уведомление самому себе (для проверки)
create or replace function send_test_notification() returns void
language sql security definer set search_path = public as $$
  insert into user_notifications (user_id, title, body)
  values (auth.uid(), 'Тестовое уведомление', 'Если вы видите это в шторке телефона, уведомления работают.');
$$;
grant execute on function send_test_notification() to authenticated;
notify pgrst, 'reload schema';
