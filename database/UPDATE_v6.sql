-- DroidStore: обновление v6 — баннер студии. Выполнить целиком в SQL Editor (Run). Безопасно повторно.
alter table studios add column if not exists banner_path text;
grant update (banner_path) on studios to authenticated;
notify pgrst, 'reload schema';
