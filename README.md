# LauncherX

Launcher Android ligero con interfaz oscura tipo glass/UI, cajón de aplicaciones, búsqueda, grupos personalizados y acceso a proveedores de widgets.

## Importante sobre la compilación desde el móvil

Este ZIP contiene un **proyecto Android fuente** (Java + Gradle), el `AndroidManifest.xml` y un `apktool.yml` de referencia. No es un proyecto decompilado de Apktool: Apktool reconstruye APKs a partir de recursos y código Smali extraídos de un APK existente; no convierte por sí solo archivos `.java`/Gradle en DEX. Por eso, una app móvil que únicamente acepte proyectos Apktool no podrá compilar este ZIP directamente.

Para compilarlo sin PC, usa una app Android que admita proyectos Gradle/Android (por ejemplo, un IDE Android móvil con SDK instalado). Abre la carpeta `LauncherX`, sincroniza Gradle y genera el APK. Si tu conversor solo admite Apktool, necesitarás una herramienta que compile Java/Gradle a DEX antes de empaquetar, o una plantilla Apktool ya compilada.

## Requisitos

- Android SDK Platform 35
- Android Gradle Plugin 8.7.3
- JDK 17
- Android 6.0 o posterior (API 23+)

## Instalación y uso

1. Descomprime el ZIP conservando la estructura de carpetas.
2. Abre la carpeta del proyecto en un IDE Android compatible con Gradle.
3. Espera la sincronización y compila la variante `debug`.
4. Instala `app/build/outputs/apk/debug/app-debug.apk`.
5. En Android, ve a **Ajustes > Aplicaciones predeterminadas > Aplicación de inicio** y selecciona **LauncherX**.

## Funciones

- Cajón de aplicaciones con búsqueda y lanzamiento.
- Iconos originales de las aplicaciones instaladas.
- Creación de grupos y selección de aplicaciones para cada grupo.
- Añadir apps a un grupo manteniendo pulsado su icono en el cajón.
- Listado de proveedores de widgets e intento de vinculación con confirmación del sistema.
- Transiciones de aparición y paneles con fondos translúcidos.

## Límites reales de Android

- Un launcher no puede acelerar el procesador, ampliar RAM ni eliminar el peso de las aplicaciones del fabricante. LauncherX está diseñado para ser sencillo y evitar procesos y servicios permanentes innecesarios.
- Los widgets dependen de los permisos y proveedores que exponga cada aplicación y versión de Android. El sistema puede pedir confirmación.
- Android no permite que una aplicación fuerce todas las animaciones del sistema ni sustituya la pantalla de bloqueo o los ajustes del fabricante.
- Esta primera versión guarda los grupos durante la sesión; el almacenamiento persistente de grupos y la colocación de widgets en una cuadrícula propia quedan para una siguiente versión.

## Estructura

```text
LauncherX/
├── app/
│   ├── build.gradle
│   └── src/main/
│       ├── AndroidManifest.xml
│       └── java/com/launcherx/MainActivity.java
├── apktool.yml
├── build.gradle
├── gradle.properties
├── settings.gradle
└── README.md
```
