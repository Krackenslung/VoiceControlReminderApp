# Decisiones menores

Decisiones que tomó Claude Code al construir el proyecto, para no detenerse a preguntar. Cualquiera se puede cambiar.

## Fase 1 · Proyecto
- Se borró el prototipo anterior (Java + vistas XML) por indicación de Jesus. El proyecto Android vive en `android/` y el backend en `backend/`.
- Toolchain Android: AGP 9.3.3 (Kotlin integrado en AGP), Gradle 9.5, Kotlin 2.4.21, KSP 2.3.14, Compose BOM 2026.11.01.
- `compileSdk` = 37.1 (Compose 1.13 lo exige), `targetSdk` = 37, `minSdk` = 26.
- `API_BASE_URL` y `APP_API_KEY` se leen de `android/local.properties` (`avisame.apiBaseUrl`, `avisame.appApiKey`), que no va en git. Por defecto: `http://10.0.2.2:3000/` y `dev-app-key`.
- El build `release` se firma con la llave de debug: es un prototipo para instalar a mano, no para Play Store.
- Backend: ESM, Express 5, zod 4. `createApp()` está separado de `index.js` para probarlo con Supertest.
- `GEMINI_MODE` por defecto es `mock` si no viene en `.env` (así arranca sin llave). `.env.example` lo deja en `real`, como pide CLAUDE.md.
- La tabla `verifications` guarda también `device_id`, y `sends` guarda `attempts` (para el único reintento).

## Fase 2 · Tema y componentes
- Fuente Inter incluida como fuente variable (`res/font/inter.ttf`, licencia OFL) para no depender de Google Fonts descargables.
- Colores de los chips de severidad (Figma no da tokens): Baja `#DCFCE7/#22C55E/#166534`, Media `#FEF9C3/#EAB308/#854D0E`, Alta `#FFEDD5/#F97316/#9A3412`, Crítica `#FEE2E2/#EF4444/#991B1B` (fondo/punto/texto).
- Fondo oscuro de 02 y 11: `#0F172A`.
- Íconos: Material Icons Extended (outlined), los más parecidos a los de Figma.
- Componentes extra además de los de CLAUDE.md: `AvisameCard`, `PrimaryButton`, `SecondaryButton`, `TopBar`, `AiNote`, `AiBadge`, `StatusPill`, `FilterPill`, `OptionPill`, `IconBox`.

## Fase 3 · Pantallas
- Las pantallas son composables sin estado (`XxxScreen(state, callbacks)`) y cada una tiene su ViewModel con `StateFlow`. Los ViewModels se crean con `appViewModel { container, savedState -> ... }`.
- Navegación con rutas de texto (`Routes`). Las pestañas (Inicio, Historial, Perfil) comparten la `BottomNav`.
- El resultado de `/parse` pasa de 01/02 a 03 por `DraftHolder` (en el `AppContainer`), no por argumentos de navegación.
- `AlertPlanner` se escribió desde esta fase porque 03 necesita los horarios de los canales; las pruebas llegan en la Fase 8. Recibe también la severidad (la regla del horario silencioso depende de ella).
- El código de participante se pide siempre en 00 como opcional ("si te lo dieron"), así no hace falta un interruptor de "modo evaluación".
- Permisos críticos (si faltan, 00 vuelve a aparecer): notificaciones, alarmas exactas y pantalla completa. Micrófono, batería y calendario no bloquean.
- Evento extra `missing_fields` cuando `/parse` regresa campos faltantes (CLAUDE.md lo menciona en "Datos faltantes").
- Historial: HOY = mismo día; ESTA SEMANA = misma semana lunes–domingo; MÁS ADELANTE = después; ANTERIORES = antes. "{n} recordatorios este mes" cuenta por `dueAt`.
- 10 · Detalle: estado por canal = Programado si queda alguno programado, Enviado si ya se disparó alguno, si no Cancelado.
- 06 · Editar nivel: la cantidad de notificaciones y los chips de "cuándo" siempre coinciden (`notifications = minutesBefore.size`). Al subir la cantidad se agrega la siguiente opción de `[0, 30, 60, 15, 10, 5, 120, 1440]`; al bajarla se quita la más lejana. "Restablecer" pone los valores por defecto en pantalla y se guardan con "Guardar".
- El emulador no arranca en esta PC (driver de la Intel UHD 620), así que la revisión visual se hace en un teléfono real.

## Fase 4 · Room, DataStore y repositorios
- `RoomReminderRepository` es la única puerta para cambiar recordatorios: guarda, planea los avisos, los programa, escribe el calendario, sincroniza WhatsApp con el backend y registra los eventos de evaluación. Lo externo va detrás de interfaces (`AlertScheduler`, `CalendarWriter`, `RemoteReminders`) para poder probarlo con fakes.
- Editar un recordatorio vuelve a planear con su `levelConfigSnapshot` (criterio 3). Cambiar su nivel toma la configuración actual del nivel nuevo y la guarda como nuevo snapshot.
- Al completar, eliminar o vencer, los avisos programados quedan como CANCELADO (se conservan para el historial y la evaluación). Al editar, los programados se borran y se crean de nuevo.
- Completar no borra el evento del calendario (ya pasó); eliminar sí lo borra.
- Si el backend no acepta los envíos de WhatsApp, `whatsappSynced` queda en falso y se reintenta al abrir la app.
- `reminder_created` lleva además `userPreRating` y `aiFailed` (si `/parse` falló, `aiSeverity` va vacío para no contar como acuerdo en el kappa).
- Las pruebas de los repositorios usan DAOs falsos en memoria y un DataStore real en un archivo temporal (corren en la JVM, sin emulador).
- En esta PC las pruebas de Gradle fallan si `GRADLE_USER_HOME` está en una ruta con acentos (`JESÚS…`). Desde la terminal se usa `GRADLE_USER_HOME=C:/AndroidProyectos/.gradle-home`.

## Fase 5 · Voz
- `AndroidSpeechController` usa `SpeechRecognizer` en es-MX con resultados parciales y RMS. Si el reconocedor termina con silencio pero hay texto parcial, se usa el parcial.
- "Listo" detiene la escucha y espera el resultado final hasta 2 s; si no llega, usa el parcial.
