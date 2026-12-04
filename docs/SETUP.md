# Установка DroidStore (Supabase, без собственного сервера)

## 1. База данных
1. Откройте проект Supabase → SQL Editor → New query.
2. Вставьте содержимое `database/supabase.sql` и нажмите Run.
3. В той же функции `handle_new_user` замените email владельца, если нужен другой.

## 2. Вход по email
Authentication → Providers → Email: включено. Для подтверждения почты Supabase отправляет письмо со ссылкой. В Authentication → URL Configuration укажите Site URL (например, ваш сайт или `https://supabase.com`). Подтвердив почту, вернитесь в приложение и войдите.

## 3. Хранилище
Таблица создаёт два bucket автоматически: `public-media` (публичный, аватарки, иконки, скриншоты) и `apk` (приватный). Ничего вручную делать не нужно.

## 4. Антивирус (Edge Function)
1. Установите Supabase CLI и войдите: `supabase login`.
2. Задайте ключ VirusTotal: `supabase secrets set VIRUSTOTAL_API_KEY=ваш_ключ` (ключ можно получить бесплатно на virustotal.com).
3. Деплой: `supabase functions deploy scan-apk --project-ref jgcrvnwoxlupzreonhzd`.
Без ключа приложения проверяются по структуре, а статус будет Unknown.

## 5. Приложение
Адрес и публичный ключ уже в `Config.kt`. Секретный service_role ключ в приложение не кладётся и нигде не используется.

## Что проверяется и что нет
- Проверяется: SHA-256, структура APK, поиск хеша в VirusTotal, права доступа через RLS.
- Не проверяется: подпись APK и поведение приложения. Это потребует отдельного анализа.

## 6. Исправление каталога и админка
Если приложение пишет «Could not find the table app_catalog», выполните `database/fix_and_admin.sql` в SQL Editor. Файл пересоздаёт представления и обновляет кэш PostgREST.

Админка доступна во вкладке «Админка» модераторам и администраторам. Чтобы назначить администратора devsite09@gmail.com:
1. Этот человек регистрируется в приложении и подтверждает почту.
2. В SQL Editor выполните:
   `update profiles set role = 'admin' where id = (select id from auth.users where email = 'devsite09@gmail.com');`

Роль администратора и модератора назначает владелец, поэтому роль владельца должна быть у вашего аккаунта (dev873295@gmail.com по умолчанию в `handle_new_user`). Администратор может блокировать пользователей и выдавать роли user и developer.
