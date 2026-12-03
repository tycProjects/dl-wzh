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
