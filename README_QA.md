# NEXPLAY V1.0 — Informe QA

## Entorno de verificación (limitaciones reales)
No hay Android SDK, Gradle ni acceso a dl.google.com / maven.google.com / repo.maven.apache.org, ni emulador ni dispositivo.
=> NO se compiló (Debug/Release), NO se generaron APK, NO se ejecutaron pruebas unitarias/UI/lint ni pruebas en dispositivo.

## Verificaciones realizadas (reales)
- Análisis sintáctico de los 25 archivos Kotlin con tree-sitter-kotlin: 0 errores de sintaxis (no valida tipos ni referencias).
- Script de comprobación de imports de ~60 símbolos de Compose/AndroidX: detectó los 2 imports faltantes de QA-01.
- Revisión manual de código (navegación, persistencia, ciclo de vida, permisos, manifiesto).

## Bugs
| ID | Sev. | Descripción | Archivo | Causa | Reproducir | Estado |
|----|------|-------------|---------|-------|-----------|--------|
| QA-01 | CRÍTICO | Error de compilación: faltan imports de MutableInteractionSource y collectIsFocusedAsState | HomeScreen.kt, AndroidScreen.kt | Introducido en 0.1.1 al sustituir el foco | Compilar | CORREGIDO (verificado por script de imports; compilación sin verificar) |
| QA-02 | MEDIO | Tecla Y/Menú en Portátil dejaba `menu=true` sin menú visible; el menú saltaba después y no se recuperaba el foco | HandheldScreen.kt | Se activaba sin elemento seleccionable | Mando: Y sobre botones inferiores | CORREGIDO (revisión de código) |
| QA-03 | BAJO | Ajustes abierto desde Play/Portátil volvía a Inicio en vez de al modo de origen | MainVM.kt, NexApp.kt, SettingsScreen.kt, Home/Play/Handheld | Navegación fija a Home | Play > engranaje > Atrás | CORREGIDO (revisión de código) |
| QA-04 | ALTO (riesgo) | Compilación Gradle nunca ejecutada: pueden existir errores de tipos/APIs no detectables sin compilador | todo | Sin SDK en el entorno | Compilar | PENDIENTE de verificación |
| QA-05 | MEDIO | Faltan gradlew y gradle-wrapper.jar | raíz | Sin red para generarlos | `./gradlew` | PENDIENTE (abrir con Android Studio o `gradle wrapper`) |
| QA-06 | BAJO | Menú contextual de tarjeta en Portátil (inicio) se ancla bajo la fila, no sobre la tarjeta | HandheldScreen.kt | Ancla en Box aparte | Mantener pulsada una tarjeta | PENDIENTE |
| QA-07 | BAJO | Sin favicon en sitios guardados (requeriría INTERNET) | SitesManager.kt | Decisión de permisos mínimos | — | PENDIENTE (decisión de producto) |
| QA-08 | BAJO | Perfiles solo visuales; fondo/tema compartidos entre entornos | PrefsRepo.kt | No implementado | — | PENDIENTE |
| QA-09 | BAJO | Sin pruebas automáticas (unit/UI) en el proyecto | — | No escritas ni ejecutables aquí | — | PENDIENTE |

## Funciones comprobadas
Ninguna en ejecución. Solo sintaxis (tree-sitter) e imports (script).

## Compatibilidad (por análisis, no probada)
minSdk 26, target/compile 34. RoleManager (API 29+) con alternativa ACTION_HOME_SETTINGS. Receptores con flags de exportación (API 34).
Permisos: ninguno declarado. Visibilidad de paquetes mediante <queries> (sin QUERY_ALL_PACKAGES).

## Ubicación de APK
No existen APK. Compilar con Android Studio: Build > Build APK(s), o `gradle assembleDebug` / `assembleRelease`
(release firmado con clave debug). Salida: app/build/outputs/apk/{debug,release}/.

## Registro para correcciones posteriores
Al recibir un bug: reproducir/inspeccionar archivo, corregir lo mínimo, anotar aquí (ID, causa, archivos) y entregar nuevo zip.
