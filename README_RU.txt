ROapkZIPER — Android-проект

Это исходный проект Android-приложения для APK Builder/Android Studio.
Возможности первой версии:
- выбор ZIP/APK через системный файловый менеджер;
- просмотр списка файлов внутри ZIP/APK;
- извлечение выбранного архива в папку приложения;
- интерфейс подготовки Android-проекта к сборке.

ВАЖНО:
Обычный ZIP не является готовым Android-приложением. Для получения APK из ZIP
внутри архива должен находиться Android-проект (settings.gradle(.kts),
build.gradle(.kts), app/src/main/AndroidManifest.xml и исходники).
Для компиляции необходимы Android SDK, Gradle и Android Gradle Plugin.
Приложение не притворяется, что переименование ZIP в APK является сборкой.

Импорт:
1. Откройте проект в совместимом Android APK Builder или Android Studio.
2. Соберите APK.
3. Установите полученный APK.
