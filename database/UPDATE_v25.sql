-- DroidStore: обновление v25 — дата последнего входа, приветственное уведомление при регистрации. Выполнить целиком (Run). Безопасно повторно.
alter table profiles add column if not exists last_seen timestamptz;

-- Приложение отмечает активность пользователя (при запуске и раз в минуту)
create or replace function touch_last_seen() returns void
language sql security definer set search_path = public as $$
  update profiles set last_seen = now() where id = auth.uid()
$$;
grant execute on function touch_last_seen() to authenticated;

-- Приветствие при регистрации (приходит в «Уведомления» и в шторку телефона)
create or replace function welcome_new_user() returns trigger
language plpgsql security definer set search_path = public as $$
begin
  insert into user_notifications (user_id, title, body)
  values (new.id, 'Добро пожаловать в DroidStore!',
          'Спасибо, что с нами. Здесь вы найдёте приложения, оценки и кубки. Если что-то непонятно, откройте «Помощник» в настройках.');
  return new;
end $$;

drop trigger if exists trg_welcome_new_user on profiles;
create trigger trg_welcome_new_user after insert on profiles
  for each row execute function welcome_new_user();
notify pgrst, 'reload schema';
