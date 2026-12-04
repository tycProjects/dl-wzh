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
