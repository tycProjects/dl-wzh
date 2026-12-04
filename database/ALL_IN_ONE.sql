-- DroidStore: ВСЯ база одним файлом, в правильном порядке. Выполнить целиком (Run). Безопасно повторно.

-- ===== 0. Пересоздание представлений =====
drop view if exists app_catalog cascade;
drop view if exists ratings_public cascade;

-- ===== 1. Базовая установка =====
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


-- ===== 2. Обновление v2 =====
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


-- ===== 3. Обновление v3 =====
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


-- ===== 4. Обновление v4 =====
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


-- ===== 5. Обновление v5 =====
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


-- ===== 6. Обновление v6 =====
-- DroidStore: обновление v6 — баннер студии. Выполнить целиком в SQL Editor (Run). Безопасно повторно.
alter table studios add column if not exists banner_path text;
grant update (banner_path) on studios to authenticated;
notify pgrst, 'reload schema';


-- ===== 7. Обновление v7 =====
-- DroidStore: обновление v7 — удаление черновиков владельцем. Выполнить целиком (Run). Безопасно повторно.
drop policy if exists apps_delete_owner on apps;
create policy apps_delete_owner on apps for delete to authenticated
  using (
    status in ('draft','changes_requested','rejected')
    and exists (select 1 from studios s where s.id = apps.studio_id and s.owner_id = auth.uid())
  );
grant delete on apps to authenticated;
notify pgrst, 'reload schema';


-- ===== 8. Обновление v8 =====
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


-- ===== 9. Обновление v9 =====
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


-- ===== Кэш API =====
notify pgrst, 'reload schema';

-- ===== Админ (после регистрации devsite09@gmail.com) =====
insert into profiles (id, name, role) select id, 'Admin', 'admin' from auth.users where email = 'devsite09@gmail.com' on conflict (id) do update set role = 'admin';