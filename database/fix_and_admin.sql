-- DroidStore: исправление представлений + функции администрирования.
-- Выполните целиком в SQL Editor. Безопасно запускать повторно.

-- 1. Представления каталога (если их не было, ошибка "could not find the table app_catalog")
create or replace view app_catalog with (security_invoker = true) as
select
  a.id, a.package_name, a.title, a.short_description, a.description, a.category,
  a.website, a.support_email, a.privacy_policy_url, a.icon_path, a.banner_path,
  a.screenshot_paths, a.status, a.badges, a.downloads, a.security, a.published_at,
  s.id as studio_id, s.name as studio_name, s.badges as studio_badges,
  (select v.version_name from app_versions v where v.app_id = a.id order by v.version_code desc limit 1) as version_name,
  (select round(avg(r.stars)::numeric, 1) from ratings r where r.app_id = a.id) as rating_avg,
  (select count(*) from ratings r where r.app_id = a.id) as rating_count
from apps a join studios s on s.id = a.studio_id;

create or replace view ratings_public with (security_invoker = true) as
select r.app_id, r.stars, r.comment, r.updated_at, p.name as user_name
from ratings r join profiles p on p.id = r.user_id;

grant select on app_catalog, ratings_public to anon, authenticated;

-- 2. Статус жалобы (только модераторы)
create or replace function set_report_status(p_id bigint, p_status text)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not is_staff('moderator') then raise exception 'forbidden'; end if;
  if p_status not in ('new_report','under_investigation','confirmed','rejected','resolved') then
    raise exception 'invalid_status';
  end if;
  update reports set status = p_status where id = p_id;
  insert into audit_log (actor_id, action, target, details)
  values (auth.uid(), 'report.status', 'report:' || p_id, jsonb_build_object('to', p_status));
end $$;
grant execute on function set_report_status(bigint, text) to authenticated;

-- 3. Роль и блокировка пользователя.
-- Администратор может блокировать и выдавать user/developer. Модератора и администратора назначает только owner.
create or replace function set_user_role(p_user uuid, p_role text, p_blocked boolean)
returns void language plpgsql security definer set search_path = public as $$
declare me_role text; target_role text;
begin
  if not is_staff('admin') then raise exception 'forbidden'; end if;
  if p_user = auth.uid() then raise exception 'cannot_change_self'; end if;
  select role into me_role from profiles where id = auth.uid();
  select role into target_role from profiles where id = p_user;
  if target_role is null then raise exception 'user_not_found'; end if;
  if target_role = 'owner' then raise exception 'cannot_change_owner'; end if;
  if p_role not in ('user','developer','moderator','admin') then raise exception 'invalid_role'; end if;
  if p_role in ('moderator','admin') and me_role <> 'owner' then raise exception 'only_owner_assigns_staff'; end if;
  update profiles set role = p_role, blocked = p_blocked where id = p_user;
  insert into audit_log (actor_id, action, target, details)
  values (auth.uid(), 'user.role_changed', 'user:' || p_user,
          jsonb_build_object('from', target_role, 'to', p_role, 'blocked', p_blocked));
end $$;
grant execute on function set_user_role(uuid, text, boolean) to authenticated;

-- 4. Права на чтение для администрирования
drop policy if exists profiles_read on profiles;
create policy profiles_read on profiles for select to anon, authenticated using (true);

-- 5. Обновить кэш схемы PostgREST, иначе API не увидит новые объекты
notify pgrst, 'reload schema';

-- 6. Назначить администратора devsite09@gmail.com.
-- Сначала этот человек должен зарегистрироваться в приложении. Затем выполните:
-- update profiles set role = 'admin'
-- where id = (select id from auth.users where email = 'devsite09@gmail.com');
