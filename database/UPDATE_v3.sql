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
