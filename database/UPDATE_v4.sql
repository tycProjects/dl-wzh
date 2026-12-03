-- DroidStore: обновление v4 — бейджи «Скам», «Бета», «ТЛТ» для людей, студий и приложений.
-- Выполнить целиком в SQL Editor (Run). Безопасно запускать повторно.

create or replace function set_person_badge(p_user uuid, p_badge text, p_on boolean)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not is_staff('admin') then raise exception 'forbidden'; end if;
  if p_badge not in ('verified_developer','new_developer','featured','scam','beta') then
    raise exception 'invalid_badge';
  end if;
  update profiles set badges = case when p_on then array(select distinct unnest(badges || p_badge))
                                    else array_remove(badges, p_badge) end
  where id = p_user;
  insert into audit_log (actor_id, action, target, details)
  values (auth.uid(), 'person.badge_' || case when p_on then 'granted' else 'revoked' end,
          'user:' || p_user, jsonb_build_object('badge', p_badge));
end $$;

create or replace function set_badge(p_kind text, p_id bigint, p_badge text, p_on boolean)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not is_staff('admin') then raise exception 'forbidden'; end if;
  if p_badge not in ('verified_developer','verified_studio','official_app','security_checked',
                     'featured','new_developer','scam','beta') then
    raise exception 'invalid_badge';
  end if;
  if p_kind = 'studio' then
    update studios set badges = case when p_on then array(select distinct unnest(badges || p_badge))
                                     else array_remove(badges, p_badge) end where id = p_id;
  elsif p_kind = 'app' then
    update apps set badges = case when p_on then array(select distinct unnest(badges || p_badge))
                                  else array_remove(badges, p_badge) end where id = p_id;
  else raise exception 'invalid_kind'; end if;
  insert into audit_log (actor_id, action, target, details)
  values (auth.uid(), 'badge.' || case when p_on then 'granted' else 'revoked' end,
          p_kind || ':' || p_id, jsonb_build_object('badge', p_badge));
end $$;

notify pgrst, 'reload schema';
