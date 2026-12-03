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
