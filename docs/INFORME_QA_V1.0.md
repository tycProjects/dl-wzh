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

---
# V1.1.0 — Rediseño de PLAY y PORTÁTIL según imágenes de referencia
Copia de seguridad previa: docs/backup_antes_rediseno/ (PlayScreen.kt.bak, HandheldScreen.kt.bak).
Verificación realizada: análisis sintáctico tree-sitter (0 errores) + script de imports. NO compilado, NO probado en dispositivo, NO hay APK.

PLAY (ref. 2): pestañas Juegos/Aplicaciones, búsqueda (abre biblioteca con filtro de texto), ajustes, perfil (menú) y hora; fila superior de iconos pequeños con
seleccionado ampliado y anclado a la izquierda + nombre a su derecha; fondo a pantalla completa con fundido (arte original teñido + icono HD + título grande);
fila inferior de tarjetas apaisadas con rótulo Recientes/Favoritos/Todas (L2/R2 o tocar el rótulo); A/pulsar = panel de opciones (Abrir, Favorito, Información, Ocultar).
PORTÁTIL (ref. 1): fondo gris claro, perfiles arriba-izquierda, hora AM/PM + Wi-Fi + batería reales arriba-derecha, fila de tarjetas con huecos vacíos y anillo pulsante,
barra-píldora inferior con 10 accesos (Inicio, Chrome, Novedades, Google Play, Biblioteca, Favoritos, Mandos [ajustes Bluetooth], Sitios, Ajustes, Modo Android)
con el seleccionado ampliado, anillo y nombre debajo; marca NEXPLAY y pista "A OK".
Común: selección por modo conservada en MainVM (sobrevive a Ajustes), stick analógico -> cruceta (MainActivity), permiso nuevo ACCESS_NETWORK_STATE (normal, sin diálogo).
Iconos, arte y sonidos: originales (Canvas/código); no se usan logos ni imágenes de las referencias.

Pendientes/riesgos: compilar y ajustar proporciones en dispositivo real (porcentajes derivados de las imágenes en 1366x768 y 1000x563);
iconos pequeños en teléfonos (ancho ~800dp); QA-04/05/09 siguen abiertos; QA-06 queda resuelto (menú anclado a la tarjeta).
Nota: "open" es palabra clave suave de Kotlin; los métodos se renombraron a launchApp para evitar ambigüedades.

---
# V1.2.0 — Ajustes tras la primera prueba del usuario
- Navegación juego por juego: el scroll libre se desactivó en las filas; deslizar avanza un elemento por cada tramo de arrastre (Modifier.swipeStep),
  y flechas, stick, L1/R1 mueven de uno en uno. Play: L2/R2 = pestañas, Select = cambiar fila inferior. Portátil: L2/R2 = perfil.
- Maquetación en columnas (sin posiciones absolutas) en Play y Portátil para evitar superposiciones; iconos de Play más grandes y con más separación;
  nombre del seleccionado bajo su icono; título grande en su propia zona.
- Menú principal minimalista (bloques planos, icono de línea, accesos sin cajas, fondo sobrio).
Verificación: solo sintaxis tree-sitter (0 errores) y script de imports. Sin compilar ni probar en dispositivo.
