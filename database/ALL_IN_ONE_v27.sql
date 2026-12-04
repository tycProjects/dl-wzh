-- DroidStore: ВСЁ ОДНИМ ФАЙЛОМ (install_all + обновления v2–v27 по порядку).
-- Выполнить целиком в SQL Editor (Run). Безопасно запускать повторно.
drop view if exists app_catalog cascade;
drop view if exists ratings_public cascade;

-- ===== install_all.sql =====
-- DroidStore: полная установка базы Supabase одним файлом.
-- SQL Editor → New query → вставить целиком → Run. Можно запускать повторно.

-- DroidStore: полная схема для Supabase (без собственного сервера).
-- SQL Editor → New query → Run. Повторный запуск безопасен.
-- ВАЖНО: замените email владельца в функции handle_new_user ниже.

create extension if not exists pgcrypto;

-- ---------- Таблицы ----------
create table if not exists profiles (
  id uuid primary key references auth.users(id) on delete cascade,
  name text not null default '',
  role text not null default 'user' check (role in ('user','developer','moderator','admin','owner')),
  blocked boolean not null default false,
  avatar_path text,
  created_at timestamptz not null default now()
);

create table if not exists studios (
  id bigserial primary key,
  owner_id uuid not null default auth.uid() references profiles(id),
  name text not null check (char_length(name) between 2 and 60),
  description text not null default '',
  contact_email text not null,
  website text not null default '',
  logo_path text,
  badges text[] not null default '{}',
  created_at timestamptz not null default now()
);

create table if not exists apps (
  id bigserial primary key,
  studio_id bigint not null references studios(id) on delete cascade,
  package_name text not null unique check (package_name ~ '^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$'),
  title text not null check (char_length(title) between 1 and 60),
  short_description text not null default '',
  description text not null default '',
  category text not null default 'other',
  website text not null default '',
  support_email text not null default '',
  privacy_policy_url text not null default '',
  icon_path text,
  banner_path text,
  screenshot_paths text[] not null default '{}',
  status text not null default 'draft' check (status in
    ('draft','security_scan','pending_review','changes_requested','approved','published','rejected','suspended')),
  badges text[] not null default '{}',
  downloads int not null default 0,
  security jsonb,
  published_at timestamptz,
  created_at timestamptz not null default now()
);

create table if not exists app_versions (
  id bigserial primary key,
  app_id bigint not null references apps(id) on delete cascade,
  version_code int not null check (version_code >= 1),
  version_name text not null,
  release_notes text not null default '',
  apk_path text not null,
  size_bytes bigint not null,
  sha256 text not null,
  uploaded_by uuid not null default auth.uid(),
  created_at timestamptz not null default now(),
  unique (app_id, version_code)
);

create table if not exists ratings (
  app_id bigint not null references apps(id) on delete cascade,
  user_id uuid not null default auth.uid() references profiles(id) on delete cascade,
  stars int not null check (stars between 1 and 5),
  comment text not null default '',
  updated_at timestamptz not null default now(),
  primary key (app_id, user_id)
);

create table if not exists reports (
  id bigserial primary key,
  app_id bigint not null references apps(id) on delete cascade,
  reporter_id uuid not null default auth.uid() references profiles(id),
  reason text not null,
  description text not null,
  status text not null default 'new_report',
  created_at timestamptz not null default now()
);

create table if not exists audit_log (
  id bigserial primary key,
  actor_id uuid,
  action text not null,
  target text,
  details jsonb,
  created_at timestamptz not null default now()
);

-- ---------- Роли ----------
create or replace function is_staff(min_role text default 'moderator')
returns boolean language sql stable security definer set search_path = public as $$
  select exists (
    select 1 from profiles p
    where p.id = auth.uid() and not p.blocked
      and array_position(array['user','developer','moderator','admin','owner'], p.role)
          >= array_position(array['user','developer','moderator','admin','owner'], min_role)
  );
$$;

-- Новый пользователь получает профиль автоматически. Владелец — по email.
create or replace function handle_new_user() returns trigger
language plpgsql security definer set search_path = public as $$
begin
  insert into profiles (id, name, role)
  values (
    new.id,
    coalesce(new.raw_user_meta_data->>'name', split_part(new.email, '@', 1)),
    case when lower(new.email) = lower('dev873295@gmail.com') then 'owner' else 'user' end
  )
  on conflict (id) do nothing;
  return new;
end $$;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created after insert on auth.users
  for each row execute function handle_new_user();

-- ---------- Права доступа (RLS) ----------
alter table profiles enable row level security;
alter table studios enable row level security;
alter table apps enable row level security;
alter table app_versions enable row level security;
alter table ratings enable row level security;
alter table reports enable row level security;
alter table audit_log enable row level security;

-- Профиль: читать все, менять только имя и аватарку своего профиля
revoke update on profiles from anon, authenticated;
grant update (name, avatar_path) on profiles to authenticated;
drop policy if exists profiles_read on profiles;
create policy profiles_read on profiles for select to anon, authenticated using (true);
drop policy if exists profiles_update_own on profiles;
create policy profiles_update_own on profiles for update to authenticated
  using (id = auth.uid()) with check (id = auth.uid());

-- Студии: читать все, создавать и менять свои (badges меняет только admin через set_badge)
revoke update on studios from anon, authenticated;
grant update (name, description, contact_email, website, logo_path) on studios to authenticated;
drop policy if exists studios_read on studios;
create policy studios_read on studios for select to anon, authenticated using (true);
drop policy if exists studios_insert on studios;
create policy studios_insert on studios for insert to authenticated with check (owner_id = auth.uid());
drop policy if exists studios_update on studios;
create policy studios_update on studios for update to authenticated
  using (owner_id = auth.uid()) with check (owner_id = auth.uid());

-- Приложения: публичные только опубликованные; свои видит владелец студии; модераторы видят все
revoke update on apps from anon, authenticated;
grant update (title, short_description, description, category, website, support_email,
              privacy_policy_url, icon_path, banner_path, screenshot_paths) on apps to authenticated;
drop policy if exists apps_read on apps;
create policy apps_read on apps for select to anon, authenticated using (
  status = 'published'
  or is_staff('moderator')
  or exists (select 1 from studios s where s.id = apps.studio_id and s.owner_id = auth.uid())
);
drop policy if exists apps_insert on apps;
create policy apps_insert on apps for insert to authenticated with check (
  status = 'draft'
  and exists (select 1 from studios s where s.id = studio_id and s.owner_id = auth.uid())
);
drop policy if exists apps_update_owner on apps;
create policy apps_update_owner on apps for update to authenticated
  using (
    status in ('draft','changes_requested','rejected')
    and exists (select 1 from studios s where s.id = apps.studio_id and s.owner_id = auth.uid())
  )
  with check (
    exists (select 1 from studios s where s.id = apps.studio_id and s.owner_id = auth.uid())
  );

-- Версии (APK): видны вместе с приложением; добавлять может владелец в черновик
drop policy if exists versions_read on app_versions;
create policy versions_read on app_versions for select to anon, authenticated using (
  exists (
    select 1 from apps a
    where a.id = app_versions.app_id and (
      a.status = 'published'
      or is_staff('moderator')
      or exists (select 1 from studios s where s.id = a.studio_id and s.owner_id = auth.uid())
    )
  )
);
drop policy if exists versions_insert on app_versions;
create policy versions_insert on app_versions for insert to authenticated with check (
  uploaded_by = auth.uid()
  and exists (
    select 1 from apps a join studios s on s.id = a.studio_id
    where a.id = app_id and s.owner_id = auth.uid()
      and a.status in ('draft','changes_requested','rejected')
  )
);

-- Оценки: читать все; оценивать можно только опубликованные приложения
drop policy if exists ratings_read on ratings;
create policy ratings_read on ratings for select to anon, authenticated using (true);
drop policy if exists ratings_insert on ratings;
create policy ratings_insert on ratings for insert to authenticated with check (
  user_id = auth.uid() and exists (select 1 from apps a where a.id = app_id and a.status = 'published')
);
drop policy if exists ratings_update on ratings;
create policy ratings_update on ratings for update to authenticated
  using (user_id = auth.uid()) with check (user_id = auth.uid());

-- Жалобы: отправлять может любой вошедший, читать — модераторы
drop policy if exists reports_insert on reports;
create policy reports_insert on reports for insert to authenticated with check (reporter_id = auth.uid());
drop policy if exists reports_read on reports;
create policy reports_read on reports for select to authenticated using (is_staff('moderator'));

-- Журнал: только администраторы; пишется функциями
drop policy if exists audit_read on audit_log;
create policy audit_read on audit_log for select to authenticated using (is_staff('admin'));

-- ---------- Представления для каталога ----------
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

-- ---------- Функции (действия, которые нельзя делать напрямую) ----------
-- Счётчик скачиваний: только для опубликованных приложений
create or replace function increment_downloads(p_app_id bigint) returns void
language sql security definer set search_path = public as $$
  update apps set downloads = downloads + 1 where id = p_app_id and status = 'published';
$$;
grant execute on function increment_downloads(bigint) to anon, authenticated;

-- Отправка на модерацию: проверяет владельца, наличие APK, иконки и скриншотов
create or replace function submit_app(p_app_id bigint) returns text
language plpgsql security definer set search_path = public as $$
begin
  if not exists (
    select 1 from apps a join studios s on s.id = a.studio_id
    where a.id = p_app_id and s.owner_id = auth.uid()
      and a.status in ('draft','changes_requested','rejected')
  ) then raise exception 'forbidden'; end if;
  if not exists (select 1 from app_versions where app_id = p_app_id) then raise exception 'apk_required'; end if;
  if (select icon_path from apps where id = p_app_id) is null then raise exception 'icon_required'; end if;
  if coalesce(array_length((select screenshot_paths from apps where id = p_app_id), 1), 0) = 0 then
    raise exception 'screenshot_required';
  end if;
  update apps set status = 'security_scan' where id = p_app_id;
  return 'security_scan';
end $$;
grant execute on function submit_app(bigint) to authenticated;

-- Модерация: переходы статусов и запись в журнал
create or replace function moderate_app(p_app_id bigint, p_action text, p_reason text default null)
returns text language plpgsql security definer set search_path = public as $$
declare cur text; nxt text;
begin
  if not is_staff('moderator') then raise exception 'forbidden'; end if;
  select status into cur from apps where id = p_app_id;
  if cur is null then raise exception 'app_not_found'; end if;
  if p_action in ('reject','request_changes','suspend') and coalesce(trim(p_reason), '') = '' then
    raise exception 'reason_required';
  end if;
  nxt := case
    when p_action = 'approve' and cur = 'pending_review' then 'approved'
    when p_action = 'request_changes' and cur = 'pending_review' then 'changes_requested'
    when p_action = 'reject' and cur = 'pending_review' then 'rejected'
    when p_action = 'publish' and cur = 'approved' then 'published'
    when p_action = 'suspend' and cur in ('published','approved') then 'suspended'
    when p_action = 'unpublish' and cur = 'published' then 'approved'
    else null end;
  if nxt is null then raise exception 'invalid_transition'; end if;
  update apps set status = nxt,
                  published_at = case when nxt = 'published' then now() else published_at end
  where id = p_app_id;
  insert into audit_log (actor_id, action, target, details)
  values (auth.uid(), 'app.' || p_action, 'app:' || p_app_id,
          jsonb_build_object('from', cur, 'to', nxt, 'reason', p_reason));
  return nxt;
end $$;
grant execute on function moderate_app(bigint, text, text) to authenticated;

-- Галочки (badges): только администраторы
create or replace function set_badge(p_kind text, p_id bigint, p_badge text, p_on boolean)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not is_staff('admin') then raise exception 'forbidden'; end if;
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
grant execute on function set_badge(text, bigint, text, boolean) to authenticated;

-- ---------- Хранилище файлов ----------
-- public-media: аватарки, иконки, скриншоты (читать может любой)
-- apk: файлы приложений (читать может только владелец, модератор или любой, если приложение опубликовано)
insert into storage.buckets (id, name, public) values ('public-media', 'public-media', true)
  on conflict (id) do nothing;
insert into storage.buckets (id, name, public) values ('apk', 'apk', false)
  on conflict (id) do nothing;

drop policy if exists media_read on storage.objects;
create policy media_read on storage.objects for select to anon, authenticated
  using (bucket_id = 'public-media');
drop policy if exists media_insert on storage.objects;
create policy media_insert on storage.objects for insert to authenticated
  with check (bucket_id = 'public-media' and (storage.foldername(name))[1] = auth.uid()::text);

drop policy if exists apk_insert on storage.objects;
create policy apk_insert on storage.objects for insert to authenticated
  with check (bucket_id = 'apk' and (storage.foldername(name))[1] = auth.uid()::text);
drop policy if exists apk_read on storage.objects;
create policy apk_read on storage.objects for select to authenticated
  using (
    bucket_id = 'apk' and (
      (storage.foldername(name))[1] = auth.uid()::text
      or is_staff('moderator')
      or exists (
        select 1 from apps a
        where a.status = 'published'
          and a.id::text = (storage.foldername(name))[2]
      )
    )
  );

-- ===== исправления и администрирование =====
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


-- ===== UPDATE_v2.sql =====
-- DroidStore: обновление v2. Выполнить целиком в SQL Editor (Run). Безопасно запускать повторно.

-- 1. Отправка на модерацию без обязательных скриншотов и иконки (нужен только APK)
create or replace function submit_app(p_app_id bigint) returns text
language plpgsql security definer set search_path = public as $$
begin
  if not exists (
    select 1 from apps a join studios s on s.id = a.studio_id
    where a.id = p_app_id and s.owner_id = auth.uid()
      and a.status in ('draft','changes_requested','rejected')
  ) then raise exception 'forbidden'; end if;
  if not exists (select 1 from app_versions where app_id = p_app_id) then raise exception 'apk_required'; end if;
  update apps set status = 'security_scan' where id = p_app_id;
  return 'APP-' || p_app_id;
end $$;
grant execute on function submit_app(bigint) to authenticated;

notify pgrst, 'reload schema';


-- ===== UPDATE_v3.sql =====
-- DroidStore: обновление v3 — галочки людям, оценки студий и людей (1–5), мягкое удаление приложений, переписка.
-- Выполнить целиком в SQL Editor (Run). Безопасно запускать повторно.

-- 1. Галочки для людей
alter table profiles add column if not exists badges text[] not null default '{}';

create or replace function set_person_badge(p_user uuid, p_badge text, p_on boolean)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not is_staff('admin') then raise exception 'forbidden'; end if;
  if p_badge not in ('verified_developer','new_developer','featured') then raise exception 'invalid_badge'; end if;
  update profiles set badges = case when p_on then array(select distinct unnest(badges || p_badge))
                                    else array_remove(badges, p_badge) end
  where id = p_user;
  insert into audit_log (actor_id, action, target, details)
  values (auth.uid(), 'person.badge_' || case when p_on then 'granted' else 'revoked' end,
          'user:' || p_user, jsonb_build_object('badge', p_badge));
end $$;
grant execute on function set_person_badge(uuid, text, boolean) to authenticated;

-- 2. Оценки 1–5 для студий и людей (ставит только администратор)
create table if not exists entity_ratings (
  kind text not null check (kind in ('studio','person')),
  target text not null,
  rater uuid not null default auth.uid() references profiles(id) on delete cascade,
  stars int not null check (stars between 1 and 5),
  updated_at timestamptz not null default now(),
  primary key (kind, target, rater)
);
alter table entity_ratings enable row level security;
drop policy if exists entity_ratings_read on entity_ratings;
create policy entity_ratings_read on entity_ratings for select to anon, authenticated using (true);
grant select on entity_ratings to anon, authenticated;

create or replace function set_entity_rating(p_kind text, p_target text, p_stars int)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not is_staff('admin') then raise exception 'forbidden'; end if;
  if p_stars < 1 or p_stars > 5 then raise exception 'invalid_stars'; end if;
  insert into entity_ratings (kind, target, rater, stars, updated_at)
  values (p_kind, p_target, auth.uid(), p_stars, now())
  on conflict (kind, target, rater) do update set stars = excluded.stars, updated_at = now();
end $$;
grant execute on function set_entity_rating(text, text, int) to authenticated;

-- 3. Мягкое удаление приложения администратором (с причиной или без)
alter table apps drop constraint if exists apps_status_check;
alter table apps add constraint apps_status_check check (status in
  ('draft','security_scan','pending_review','changes_requested','approved','published','rejected','suspended','removed'));

create or replace function remove_app(p_app_id bigint, p_reason text default null)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not is_staff('admin') then raise exception 'forbidden'; end if;
  update apps set status = 'removed' where id = p_app_id;
  if not found then raise exception 'app_not_found'; end if;
  insert into audit_log (actor_id, action, target, details)
  values (auth.uid(), 'app.removed', 'app:' || p_app_id, jsonb_build_object('reason', nullif(trim(coalesce(p_reason,'')), '')));
end $$;
grant execute on function remove_app(bigint, text) to authenticated;

-- 4. Переписка между пользователями
create table if not exists messages (
  id bigserial primary key,
  sender uuid not null default auth.uid() references profiles(id) on delete cascade,
  recipient uuid not null references profiles(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 2000),
  created_at timestamptz not null default now(),
  check (sender <> recipient)
);
create index if not exists messages_pair_idx on messages (sender, recipient, created_at);
alter table messages enable row level security;
drop policy if exists messages_read on messages;
create policy messages_read on messages for select to authenticated
  using (sender = auth.uid() or recipient = auth.uid());
drop policy if exists messages_insert on messages;
create policy messages_insert on messages for insert to authenticated
  with check (sender = auth.uid());
grant select, insert on messages to authenticated;

-- Публичная видимость рейтинга студий и людей уже есть через entity_ratings.
notify pgrst, 'reload schema';


-- ===== UPDATE_v4.sql =====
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


-- ===== UPDATE_v5.sql =====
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


-- ===== UPDATE_v6.sql =====
-- DroidStore: обновление v6 — баннер студии. Выполнить целиком в SQL Editor (Run). Безопасно повторно.
alter table studios add column if not exists banner_path text;
grant update (banner_path) on studios to authenticated;
notify pgrst, 'reload schema';


-- ===== UPDATE_v7.sql =====
-- DroidStore: обновление v7 — удаление черновиков владельцем. Выполнить целиком (Run). Безопасно повторно.
drop policy if exists apps_delete_owner on apps;
create policy apps_delete_owner on apps for delete to authenticated
  using (
    status in ('draft','changes_requested','rejected')
    and exists (select 1 from studios s where s.id = apps.studio_id and s.owner_id = auth.uid())
  );
grant delete on apps to authenticated;
notify pgrst, 'reload schema';


-- ===== UPDATE_v8.sql =====
-- DroidStore: обновление v8 — удаление любого своего приложения, кроме опубликованного, и его файлов.
-- Выполнить целиком (Run). Безопасно повторно.
drop policy if exists apps_delete_owner on apps;
create policy apps_delete_owner on apps for delete to authenticated
  using (
    status <> 'published'
    and exists (select 1 from studios s where s.id = apps.studio_id and s.owner_id = auth.uid())
  );

drop policy if exists apk_delete_owner on storage.objects;
create policy apk_delete_owner on storage.objects for delete to authenticated
  using (bucket_id = 'apk' and (storage.foldername(name))[1] = auth.uid()::text);

notify pgrst, 'reload schema';


-- ===== UPDATE_v9.sql =====
-- DroidStore: обновление v9 — владелец выпускает обновление опубликованного приложения.
-- Выполнить целиком (Run). Безопасно повторно.

-- Метаданные: владелец может менять приложение в любом статусе, кроме удалённого
drop policy if exists apps_update_owner on apps;
create policy apps_update_owner on apps for update to authenticated
  using (
    status <> 'removed'
    and exists (select 1 from studios s where s.id = apps.studio_id and s.owner_id = auth.uid())
  )
  with check (
    exists (select 1 from studios s where s.id = apps.studio_id and s.owner_id = auth.uid())
  );

-- Новая версия (APK): можно добавить к приложению в любом статусе, кроме удалённого
drop policy if exists versions_insert on app_versions;
create policy versions_insert on app_versions for insert to authenticated
  with check (
    uploaded_by = auth.uid()
    and exists (
      select 1 from apps a join studios s on s.id = a.studio_id
      where a.id = app_id and s.owner_id = auth.uid()
        and a.status not in ('removed','security_scan')
    )
  );

-- Отправка на проверку: теперь и для опубликованного приложения (выпуск обновления)
create or replace function submit_app(p_app_id bigint) returns text
language plpgsql security definer set search_path = public as $$
begin
  if not exists (
    select 1 from apps a join studios s on s.id = a.studio_id
    where a.id = p_app_id and s.owner_id = auth.uid()
      and a.status in ('draft','changes_requested','rejected','published','approved')
  ) then raise exception 'forbidden'; end if;
  if not exists (select 1 from app_versions where app_id = p_app_id) then raise exception 'apk_required'; end if;
  update apps set status = 'security_scan' where id = p_app_id;
  return 'APP-' || p_app_id;
end $$;
grant execute on function submit_app(bigint) to authenticated;

notify pgrst, 'reload schema';


-- ===== UPDATE_v10.sql =====
-- DroidStore: обновление v10 — события и подборки (создаёт администратор). Выполнить целиком (Run). Безопасно повторно.
create table if not exists events (
  id bigserial primary key,
  title text not null check (char_length(title) between 1 and 120),
  body text not null default '',
  kind text not null check (kind in ('custom','top_downloads','top_rated','newest')),
  app_ids bigint[] not null default '{}',
  active boolean not null default true,
  created_at timestamptz not null default now()
);
alter table events enable row level security;
drop policy if exists events_read on events;
create policy events_read on events for select to anon, authenticated using (active = true);
drop policy if exists events_admin on events;
create policy events_admin on events for all to authenticated
  using (is_staff('admin')) with check (is_staff('admin'));
grant select on events to anon, authenticated;
grant insert, update, delete on events to authenticated;
grant usage, select on sequence events_id_seq to authenticated;
notify pgrst, 'reload schema';


-- ===== UPDATE_v11.sql =====
-- DroidStore: обновление v11 — токены устройств для уведомлений. Выполнить целиком (Run). Безопасно повторно.
create table if not exists push_tokens (
  token text primary key,
  user_id uuid not null references profiles(id) on delete cascade,
  updated_at timestamptz not null default now()
);
alter table push_tokens enable row level security;
drop policy if exists push_tokens_own on push_tokens;
create policy push_tokens_own on push_tokens for all to authenticated
  using (user_id = auth.uid()) with check (user_id = auth.uid());
grant select, insert, update, delete on push_tokens to authenticated;
notify pgrst, 'reload schema';


-- ===== UPDATE_v12.sql =====
-- DroidStore: обновление v12 — фото и видео в событиях, технические работы. Выполнить целиком (Run). Безопасно повторно.
alter table events add column if not exists image_path text;
alter table events add column if not exists video_path text;

create table if not exists app_settings (
  key text primary key,
  value jsonb not null default '{}'::jsonb,
  updated_at timestamptz not null default now()
);
alter table app_settings enable row level security;
drop policy if exists app_settings_read on app_settings;
create policy app_settings_read on app_settings for select to anon, authenticated using (true);
drop policy if exists app_settings_admin on app_settings;
create policy app_settings_admin on app_settings for all to authenticated
  using (is_staff('admin')) with check (is_staff('admin'));
grant select on app_settings to anon, authenticated;
grant insert, update, delete on app_settings to authenticated;
notify pgrst, 'reload schema';

-- Пример: последняя версия приложения для проверки обновления (замените version и url на свои)
-- insert into app_settings (key, value) values ('app_update', '{"version":"0.11.0","url":"https://example.com/droidstore-0.11.0.apk"}') on conflict (key) do update set value = excluded.value;


-- ===== UPDATE_v13.sql =====
-- DroidStore: обновление v13 — блокировка записи в базе для заблокированных и статистика скачиваний по дням.
-- Выполнить целиком (Run). Безопасно повторно.

-- 1. Активен ли текущий пользователь (не заблокирован)
create or replace function is_active() returns boolean
language sql stable security definer set search_path = public as $$
  select not coalesce((select blocked from profiles where id = auth.uid()), false)
$$;
grant execute on function is_active() to authenticated;

-- 2. Заблокированный не может писать ни в одну таблицу (ограничение действует вместе с остальными правилами)
do $$
declare t text;
begin
  foreach t in array array['messages','reports','ratings','apps','studios','app_versions','push_tokens','events'] loop
    execute format('drop policy if exists block_writes_%1$s on %1$s', t);
    execute format('create policy block_writes_%1$s on %1$s as restrictive for insert to authenticated with check (is_active())', t);
    execute format('drop policy if exists block_updates_%1$s on %1$s', t);
    execute format('create policy block_updates_%1$s on %1$s as restrictive for update to authenticated using (is_active()) with check (is_active())', t);
  end loop;
end $$;

-- 3. Журнал скачиваний: каждое скачивание записывается, админ видит график по дням
create table if not exists download_events (
  id bigserial primary key,
  app_id bigint not null references apps(id) on delete cascade,
  created_at timestamptz not null default now()
);
alter table download_events enable row level security;
drop policy if exists download_events_admin on download_events;
create policy download_events_admin on download_events for select to authenticated using (is_staff('admin'));
grant select on download_events to authenticated;

create or replace function increment_downloads(p_app_id bigint) returns void
language plpgsql security definer set search_path = public as $$
begin
  update apps set downloads = downloads + 1 where id = p_app_id and status = 'published';
  if found then
    insert into download_events (app_id) values (p_app_id);
  end if;
end $$;
grant execute on function increment_downloads(bigint) to anon, authenticated;

notify pgrst, 'reload schema';


-- ===== UPDATE_v14.sql =====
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


-- ===== UPDATE_v15.sql =====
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


-- ===== UPDATE_v16.sql =====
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


-- ===== UPDATE_v17.sql =====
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


-- ===== UPDATE_v18.sql =====
-- DroidStore: обновление v18 — честный счётчик скачиваний (один пользователь — один раз) и кубки. Выполнить целиком (Run).

-- 1. Скачивания: один пользователь засчитывается один раз на приложение; владелец не засчитывается
alter table download_events add column if not exists user_id uuid;
delete from download_events where user_id is null;
create unique index if not exists download_events_user_app on download_events(app_id, user_id);

create or replace function increment_downloads(p_app_id bigint) returns void
language plpgsql security definer set search_path = public as $$
begin
  if auth.uid() is null then return; end if;
  if not exists (select 1 from apps where id = p_app_id and status in ('published','suspended')) then return; end if;
  if exists (select 1 from apps a join studios s on s.id = a.studio_id
             where a.id = p_app_id and s.owner_id = auth.uid()) then return; end if;
  insert into download_events (app_id, user_id) values (p_app_id, auth.uid())
  on conflict (app_id, user_id) do nothing;
  if found then
    update apps set downloads = downloads + 1 where id = p_app_id;
  end if;
end $$;
grant execute on function increment_downloads(bigint) to authenticated;

-- 2. Кубки (награды) для приложений и студий
create table if not exists trophies (
  id bigserial primary key,
  target_kind text not null check (target_kind in ('app','studio')),
  target_id bigint not null,
  title text not null check (char_length(title) between 1 and 80),
  created_at timestamptz not null default now()
);
alter table trophies enable row level security;
drop policy if exists trophies_read on trophies;
create policy trophies_read on trophies for select to anon, authenticated using (true);
drop policy if exists trophies_admin on trophies;
create policy trophies_admin on trophies for all to authenticated
  using (is_staff('admin')) with check (is_staff('admin'));
grant select on trophies to anon, authenticated;
grant insert, update, delete on trophies to authenticated;
grant usage, select on sequence trophies_id_seq to authenticated;
notify pgrst, 'reload schema';


-- ===== UPDATE_v19.sql =====
-- DroidStore: обновление v19 — голосование в событиях. Выполнить целиком (Run). Безопасно повторно.
alter table events add column if not exists options text[] not null default '{}';
alter table events drop constraint if exists events_kind_check;
alter table events add constraint events_kind_check check (kind in ('custom','top_downloads','top_rated','newest','vote'));

create table if not exists event_votes (
  event_id bigint not null references events(id) on delete cascade,
  user_id uuid not null references profiles(id) on delete cascade,
  option_index int not null check (option_index >= 0),
  created_at timestamptz not null default now(),
  primary key (event_id, user_id)
);
alter table event_votes enable row level security;
drop policy if exists event_votes_insert on event_votes;
create policy event_votes_insert on event_votes for insert to authenticated
  with check (user_id = auth.uid() and is_active());
drop policy if exists event_votes_update on event_votes;
create policy event_votes_update on event_votes for update to authenticated
  using (user_id = auth.uid() and is_active()) with check (user_id = auth.uid() and is_active());
drop policy if exists event_votes_select on event_votes;
create policy event_votes_select on event_votes for select to authenticated using (user_id = auth.uid());
grant select, insert, update on event_votes to authenticated;

-- Итоги голосования: сколько голосов у каждого варианта (видно всем, без имён)
create or replace function event_vote_counts(p_event_id bigint)
returns table(option_index int, votes bigint)
language sql stable security definer set search_path = public as $$
  select v.option_index, count(*) from event_votes v where v.event_id = p_event_id group by v.option_index
$$;
grant execute on function event_vote_counts(bigint) to anon, authenticated;

-- Закрыть или открыть событие (только администратор)
drop policy if exists events_admin on events;
create policy events_admin on events for all to authenticated
  using (is_staff('admin')) with check (is_staff('admin'));
notify pgrst, 'reload schema';


-- ===== UPDATE_v20.sql =====
-- DroidStore: обновление v20 — избранное и уведомления о новых версиях. Выполнить целиком (Run). Безопасно повторно.
create table if not exists favorites (
  user_id uuid not null references profiles(id) on delete cascade,
  app_id bigint not null references apps(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (user_id, app_id)
);
alter table favorites enable row level security;
drop policy if exists favorites_own on favorites;
create policy favorites_own on favorites for all to authenticated
  using (user_id = auth.uid()) with check (user_id = auth.uid());
grant select, insert, delete on favorites to authenticated;

-- Новая версия приложения: уведомляем всех, у кого оно в избранном
create or replace function notify_favorites_new_version() returns trigger
language plpgsql security definer set search_path = public as $$
declare app_title text;
begin
  select title into app_title from apps where id = new.app_id;
  insert into user_notifications (user_id, title, body)
  select f.user_id,
         'Обновление в избранном',
         '«' || coalesce(app_title, 'Приложение') || '» вышла версия ' || coalesce(new.version_name, '') || '.'
  from favorites f
  where f.app_id = new.app_id;
  return new;
end $$;

drop trigger if exists trg_notify_favorites on app_versions;
create trigger trg_notify_favorites
  after insert on app_versions
  for each row execute function notify_favorites_new_version();
notify pgrst, 'reload schema';


-- ===== UPDATE_v21.sql =====
-- DroidStore: обновление v21 — разработчик не может оценивать свои приложения. Выполнить целиком (Run). Безопасно повторно.
drop policy if exists block_own_rating_insert on ratings;
create policy block_own_rating_insert on ratings as restrictive for insert to authenticated
  with check (not exists (
    select 1 from apps a join studios s on s.id = a.studio_id
    where a.id = ratings.app_id and s.owner_id = auth.uid()
  ));
drop policy if exists block_own_rating_update on ratings;
create policy block_own_rating_update on ratings as restrictive for update to authenticated
  using (not exists (
    select 1 from apps a join studios s on s.id = a.studio_id
    where a.id = ratings.app_id and s.owner_id = auth.uid()
  )) with check (not exists (
    select 1 from apps a join studios s on s.id = a.studio_id
    where a.id = ratings.app_id and s.owner_id = auth.uid()
  ));
notify pgrst, 'reload schema';


-- ===== UPDATE_v22.sql =====
-- DroidStore: обновление v22 — заявки на галочку, публичный профиль с уровнем. Выполнить целиком (Run). Безопасно повторно.

-- 1. Заявки на галочку (студия или человек)
create table if not exists verification_requests (
  id bigserial primary key,
  user_id uuid not null references profiles(id) on delete cascade,
  kind text not null check (kind in ('studio','person')),
  target_id text not null,
  message text not null default '' check (char_length(message) <= 1000),
  status text not null default 'pending' check (status in ('pending','approved','rejected')),
  created_at timestamptz not null default now()
);
alter table verification_requests enable row level security;
drop policy if exists verification_insert on verification_requests;
create policy verification_insert on verification_requests for insert to authenticated
  with check (user_id = auth.uid() and is_active());
drop policy if exists verification_select on verification_requests;
create policy verification_select on verification_requests for select to authenticated
  using (user_id = auth.uid() or is_staff('admin'));
grant select, insert on verification_requests to authenticated;
grant usage, select on sequence verification_requests_id_seq to authenticated;

-- Решение администратора: одобрить (выдаёт галочку) или отклонить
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
  insert into audit_log (actor_id, action, target, details)
  values (auth.uid(), case when p_approve then 'verification.approved' else 'verification.rejected' end,
          r.kind || ':' || r.target_id, jsonb_build_object('request', p_id));
end $$;
grant execute on function decide_verification(bigint, boolean) to authenticated;

-- 2. Публичный профиль: имя, галочки, число оценок и уровень (растёт с активностью)
create or replace function user_public_profile(p_user uuid)
returns table(name text, badges text[], ratings_count bigint, level int)
language sql stable security definer set search_path = public as $$
  select p.name, p.badges,
         (select count(*) from ratings r where r.user_id = p.id) as ratings_count,
         1 + floor(sqrt((select count(*) from ratings r where r.user_id = p.id)))::int as level
  from profiles p where p.id = p_user and not p.blocked
$$;
grant execute on function user_public_profile(uuid) to anon, authenticated;
notify pgrst, 'reload schema';


-- ===== UPDATE_v23.sql =====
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


-- ===== UPDATE_v24.sql =====
-- DroidStore: обновление v24 — отчёты об ошибках приложения (видит администратор). Выполнить целиком (Run). Безопасно повторно.
create table if not exists crash_reports (
  id bigserial primary key,
  user_id uuid references profiles(id) on delete set null,
  app_version text not null default '',
  device text not null default '',
  android text not null default '',
  message text not null default '' check (char_length(message) <= 8000),
  created_at timestamptz not null default now()
);
alter table crash_reports enable row level security;
drop policy if exists crash_reports_insert on crash_reports;
create policy crash_reports_insert on crash_reports for insert to anon, authenticated with check (true);
drop policy if exists crash_reports_admin on crash_reports;
create policy crash_reports_admin on crash_reports for select to authenticated using (is_staff('admin'));
grant insert on crash_reports to anon, authenticated;
grant select on crash_reports to authenticated;
grant usage, select on sequence crash_reports_id_seq to anon, authenticated;
notify pgrst, 'reload schema';


-- ===== UPDATE_v25.sql =====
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


-- ===== UPDATE_v26.sql =====
-- DroidStore: обновление v26 — администратор закрывает версии приложения. Выполнить целиком (Run). Безопасно повторно.
alter table app_versions add column if not exists closed boolean not null default false;
alter table app_versions add column if not exists closed_reason text;

-- Закрыть или открыть версию может только администратор
create or replace function set_version_closed(p_version_id bigint, p_closed boolean, p_reason text)
returns void language plpgsql security definer set search_path = public as $$
begin
  if not is_staff('admin') then raise exception 'forbidden'; end if;
  update app_versions
     set closed = p_closed,
         closed_reason = case when p_closed then nullif(trim(coalesce(p_reason,'')), '') else null end
   where id = p_version_id;
  if not found then raise exception 'version_not_found'; end if;
  insert into audit_log (actor_id, action, target, details)
  values (auth.uid(), case when p_closed then 'version.closed' else 'version.opened' end,
          'version:' || p_version_id, jsonb_build_object('reason', nullif(trim(coalesce(p_reason,'')), '')));
end $$;
grant execute on function set_version_closed(bigint, boolean, text) to authenticated;
notify pgrst, 'reload schema';


-- ===== UPDATE_v27.sql =====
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


notify pgrst, 'reload schema';
