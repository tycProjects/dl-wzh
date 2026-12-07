# LatiKey

Un teclado latino. Una experiencia diferente.

Teclado Android en Kotlin con QWERTY latino, tecla Ñ siempre visible, símbolos ¿? ¡!,
acentos con pulsación larga, barra de sugerencias, tema claro/oscuro, estilo
cristal líquido (translúcido, con desenfoque en Android 12+) y ajustes.
Sin emojis. Sin permiso de internet: todo funciona en el dispositivo.

## Cómo abrirlo
1. Android Studio > File > Open > carpeta `LatiKey`.
2. Espera a que Gradle sincronice (genera el wrapper solo).
3. Conecta el móvil con depuración USB y pulsa Run.

## Cómo activarlo en el móvil
1. Abre la app LatiKey y pulsa "Activar LatiKey".
2. Pulsa "Elegir LatiKey como teclado".

## Generar el APK
`Build > Build Bundle(s) / APK(s) > Build APK(s)`
El archivo queda en `app/build/outputs/apk/debug/`.

## Estructura
- `app/src/main/java/com/latikey/keyboard/`
  - `LatiKeyService.kt`: servicio del teclado
  - `KeyboardLayouts.kt`: distribución de teclas
  - `SettingsActivity.kt`: pantalla de ajustes
  - `theme/`: colores y estilos
  - `data/`: preferencias y diccionario local
- `app/src/main/assets/words_es.txt`: lista de palabras para sugerencias

## Consejos
- Mantén pulsada la barra espaciadora para cambiar de teclado.
- El desenfoque real del fondo depende de Android 12+ y de que el sistema lo permita.

## Icono
Icono adaptativo: tecla blanca con la ñ sobre fondo azul (`res/drawable/ic_launcher_*.xml`).
Requiere Android 8.0 o superior (minSdk 26).
