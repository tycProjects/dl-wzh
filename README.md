# DroidStore

Магазин приложений для Android: пользователи находят и скачивают приложения, разработчики публикуют свои через студию, модераторы проверяют публикации.

Приложение работает напрямую с **Supabase** (PostgreSQL, Auth, Storage, Edge Functions). Собственного сервера не нужно.

## Что уже есть
- **Пользователи:** каталог с поиском, категориями и сортировкой (популярные, новинки, рейтинг), карточка приложения со скриншотами, оценки и отзывы, жалобы на мошенничество, профиль с аватаркой, туториал.
- **Разработчики:** создание студии, создание и редактирование приложений, загрузка APK, иконок и скриншотов, отправка на модерацию.
- **Модерация (модераторы и администраторы):** очередь проверки, одобрение, доработка, отклонение с причиной, публикация, жалобы, Featured и Official, журнал действий.
- **Безопасность APK:** SHA-256, проверка структуры APK и поиск хеша в VirusTotal (через Edge Function, ключ хранится в секретах Supabase).
- **Права доступа:** правила RLS в базе и защищённые функции. Скрытие вкладок в приложении не является защитой.
- **Оформление:** Material 3, фиолетовая палитра (Expressive-стиль), плавающая навигация, анимации карточек и заглушки загрузки.

## Технологии
Kotlin, Jetpack Compose, Material 3, Gradle (Kotlin DSL), Supabase (PostgreSQL + RLS, Auth, Storage, Edge Functions на Deno), `security-crypto`, `kotlinx.coroutines`.

## Структура
```
app/                     Android-приложение
  src/main/java/.../data     Api (клиент Supabase), Session, модели, Config
  src/main/java/.../ui       экраны, компоненты, тема, навигация
database/
  install_all.sql        полная установка базы (таблицы, RLS, Storage, функции)
  supabase.sql           схема и правила
  fix_and_admin.sql      представления каталога и функции администрирования
supabase/functions/scan-apk/   проверка APK (SHA-256, VirusTotal)
docs/SETUP.md            пошаговая настройка
```

## Настройка Supabase
1. Создайте проект на supabase.com.
2. SQL Editor → вставьте `database/install_all.sql` целиком → Run. Если появится ошибка, пришлите её первую строку.
3. Authentication → Providers → Email включён. В URL Configuration укажите Site URL.
4. Для проверки APK: `supabase secrets set VIRUSTOTAL_API_KEY=...` и `supabase functions deploy scan-apk`.
5. Назначить администратора: `update profiles set role = 'admin' where id = (select id from auth.users where email = 'адрес');`

Подробности: `docs/SETUP.md`.

## Сборка APK
Откройте папку проекта в Android Studio и выполните **Build → Build APK(s)**. Или в терминале: `./gradlew assembleDebug` (файл `gradle/wrapper/gradle-wrapper.jar` создаётся командой `gradle wrapper --gradle-version 8.11.1`). Также подходит workflow `.github/workflows/android.yml` (GitHub Actions).

## Известные ограничения
- Проверка APK не включает подпись и поведенческий анализ. Статус «безопасно» не выставляется: максимум `needs_review`.
- APK хранятся в приватном Storage, ссылки для скачивания действуют 1 час.
- Вход через Telegram и Google пока не подключён к Supabase Auth.
- Обновление свайпом вниз, полноценный экран статистики скачиваний и редактор версий пока не реализованы.
- Не все экраны переработаны в стиле Material 3 Expressive; часть проверена только по коду.
- Сборка и тесты (`./gradlew test`) не запускались в среде разработки, поэтому её результат на момент сдачи не подтверждён.
