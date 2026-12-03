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
