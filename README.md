# NEXPLAY V0.1 (código fuente)

ESTADO: código escrito, NO compilado ni probado (el entorno donde se generó no tiene Android SDK ni acceso a Maven/Google).

Compilar: abrir esta carpeta en Android Studio (Koala o superior, JDK 17) -> Build > Build APK(s),
o `gradle assembleRelease` (el APK sale en app/build/outputs/apk/release/, firmado con clave debug).

Implementado: onboarding (7 pasos), Home horizontal (ANDROID / PLAY / PORTÁTIL + Ajustes / Chrome / Google Play),
apps instaladas con actualización por broadcast, favoritos/ocultas/juegos/emuladores, Chrome con sitios guardados
(menú largo propio, validación de URL), ajustes (General, Apariencia, Multimedia, Apps, Juegos, Sitios, Sistema),
persistencia con DataStore, rol HOME para launcher predeterminado.

Limitaciones conocidas: PLAY y PORTÁTIL son solo visuales (por diseño); sin favicon (requeriría permiso INTERNET);
no hay "crear accesos directos" del sistema, los favoritos cumplen ese papel; sin tests automáticos.

## Revisión ETAPA 1 (V0.1.1) — revisión de código, sin compilar
Corregido por inspección (NO verificado en dispositivo):
- Foco D-pad/mando: onFocusChanged en el padre nunca se activaba; ahora usa InteractionSource (tarjetas, accesos, tiles).
- Escritura de estado durante la composición en ConsoleCard (riesgo de recomposición en bucle): eliminada.
- Asignación dentro de if/else en PrefsRepo.setBg (posible error de compilación): reescrita.
- Helper `run` de MainVM renombrado a `edit` (ambigüedad con stdlib/receptor).
- importBackground: simplificado (return@runCatching ambiguo).
- Atrás del sistema durante la configuración inicial retrocede de paso.
- Tarjetas principales adaptan glifo/subtítulo a pantallas bajas.
Pendiente: compilar, probar en dispositivo, gradlew/wrapper jar ausente, ETAPAS 2-5 sin iniciar (requieren etapa 1 verificada).

## V0.2.0 — Modos PLAY y PORTÁTIL (código nuevo, SIN compilar ni probar)
- PLAY: pestañas (Inicio/Juegos/Aplicaciones/Biblioteca), fila horizontal con tarjeta seleccionada ampliada (220 ms),
  fondo teñido por color dominante del icono, panel de detalle, menú de opciones, información (versión/fechas), recientes y favoritos.
- PORTÁTIL: tema claro, perfiles visuales (hasta 4, editables), fila de tarjetas con anillo pulsante, fila de botones
  redondos (Chrome, Google Play, Todas las apps, Ajustes, Inicio), biblioteca con filtros, hora y batería reales.
- Sonidos originales sintetizados en código (Sfx.kt), desactivables en Ajustes > General.
- Navegación con mando/teclado (D-pad, A, B, Y, X, L1/R1) y táctil. Cambio de entorno desde la pantalla principal.
- "Fidelidad": se reproducen principios de composición y navegación; tiempos de animación son estimaciones propias,
  no medidas de las consolas reales. Sin recursos, logos ni sonidos de Sony/Nintendo.
Pendiente: compilar/probar (posibles errores de API), ajustar tiempos en dispositivo, preferencias independientes por entorno
(hoy comparten fondo/tema; perfiles solo visuales), sin tests automáticos.
