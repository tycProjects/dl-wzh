-- DroidStore: обновление v5 — разработчик сам выбирает «бета» для своего приложения.
-- Выполнить целиком в SQL Editor (Run). Безопасно запускать повторно.

alter table apps add column if not exists is_beta boolean not null default false;
grant update (is_beta) on apps to authenticated;

-- Представление каталога с полем is_beta (добавлено в конец списка колонок)
create or replace view app_catalog with (security_invoker = true) as
select
  a.id, a.package_name, a.title, a.short_description, a.description, a.category,
  a.website, a.support_email, a.privacy_policy_url, a.icon_path, a.banner_path,
  a.screenshot_paths, a.status, a.badges, a.downloads, a.security, a.published_at,
  s.id as studio_id, s.name as studio_name, s.badges as studio_badges,
  (select v.version_name from app_versions v where v.app_id = a.id order by v.version_code desc limit 1) as version_name,
  (select round(avg(r.stars)::numeric, 1) from ratings r where r.app_id = a.id) as rating_avg,
  (select count(*) from ratings r where r.app_id = a.id) as rating_count,
  a.is_beta
from apps a join studios s on s.id = a.studio_id;

grant select on app_catalog to anon, authenticated;
notify pgrst, 'reload schema';
