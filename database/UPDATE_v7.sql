-- DroidStore: обновление v7 — удаление черновиков владельцем. Выполнить целиком (Run). Безопасно повторно.
drop policy if exists apps_delete_owner on apps;
create policy apps_delete_owner on apps for delete to authenticated
  using (
    status in ('draft','changes_requested','rejected')
    and exists (select 1 from studios s where s.id = apps.studio_id and s.owner_id = auth.uid())
  );
grant delete on apps to authenticated;
notify pgrst, 'reload schema';
