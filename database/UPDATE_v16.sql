-- DroidStore: обновление v16 — приостановленные приложения видны в каталоге с причиной. Выполнить целиком (Run).
alter table apps add column if not exists restriction_reason text;

create or replace function set_app_suspended(p_app_id bigint, p_suspend boolean, p_reason text)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not is_staff('admin') then raise exception 'forbidden'; end if;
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
end $$;
grant execute on function set_app_suspended(bigint, boolean, text) to authenticated;

-- Каталог: добавляем причину ограничения в конец списка колонок
create or replace view app_catalog with (security_invoker = true) as
select
  a.id, a.package_name, a.title, a.short_description, a.description, a.category,
  a.website, a.support_email, a.privacy_policy_url, a.icon_path, a.banner_path,
  a.screenshot_paths, a.status, a.badges, a.downloads, a.security, a.published_at,
  s.id as studio_id, s.name as studio_name, s.badges as studio_badges,
  (select v.version_name from app_versions v where v.app_id = a.id order by v.version_code desc limit 1) as version_name,
  (select round(avg(r.stars)::numeric, 1) from ratings r where r.app_id = a.id) as rating_avg,
  (select count(*) from ratings r where r.app_id = a.id) as rating_count,
  a.is_beta,
  a.restriction_reason
from apps a join studios s on s.id = a.studio_id;
grant select on app_catalog to anon, authenticated;
notify pgrst, 'reload schema';
