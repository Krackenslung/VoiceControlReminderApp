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
- (Reemplazado el 30 nov: ver "Cambio · Evaluación sin interfaz".)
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

## Cambio · Evaluación sin interfaz (pedido por Jesus, 30 nov 2026)
- Se quitó el código de participante de todo el proyecto: campo en 00, fila en Perfil, ajuste en DataStore y columna `participantId` de `evaluation_events`. Room pasa a la versión 2 con una migración automática que borra esa columna, así no se pierden datos en teléfonos que ya tenían la app.
- Se quitó toda la interfaz de evaluación: la sección EVALUACIÓN de Perfil (preguntar insistencia, modo ciego, exportar CSV, borrar datos), la pantalla 12 y el paso de "elige tu nivel antes de ver el de la IA" en 03. También sus ajustes en DataStore.
- Los eventos (`reminder_created`, `level_changed`, `alert_fired`, etc.) se siguen registrando por dentro. Las tablas `evaluation_events` y `feedback` se quedan (la de feedback queda sin uso).
- Pendiente de Jesus: cómo sacar los datos del teléfono sin botón de exportar.

## Fase 6 (backend /parse)
- Modelo por defecto `gemini-3.8-flash`: el changelog de Google (oct 2026) dice que 3.7 quedó obsoleto y se redirige a 3.8.
- Además del reintento por respuesta inválida (uno), el servicio reintenta hasta 2 veces con espera corta si Gemini contesta 503/429 (picos de demanda). Un timeout (15 s) no se reintenta: regresa 504.
- Validación extra en el esquema: si `missing` trae algo, `dueAt` debe ser null; si `missing` está vacío, `dueAt` es obligatorio.
- Texto vacío → 400 `EMPTY_TEXT`. Error de Gemini no relacionado con la respuesta (red, cuota) → 502 `AI_UNAVAILABLE`.
- El modo simulado resuelve fechas con la zona horaria dada (incluye horario de verano) y, sin AM/PM, asume 1–6 → tarde y 7–11 → mañana.

## Cambio · Evaluación a una app web con PostgreSQL (pedido por Jesus, 12 dic 2026)
- Los eventos se siguen guardando en Room y además se suben a `POST /evaluation/events`. La app recuerda en SharedPreferences el id del último evento subido (`last_uploaded_id`); si el servidor rechaza un evento con 400/422 se omite solo ese, para que uno malo no bloquee los demás.
- PostgreSQL: tabla `eval_events` con llave `(device_id, local_id)` para que reenviar sea idempotente. Los recordatorios y el kappa se calculan al leer, a partir de los eventos (`services/report.js`).
- La app web es una página servida por el mismo backend en `/admin`, con HTTP Basic (contraseña `ADMIN_PASSWORD`). No es un servicio aparte, para no desplegar más cosas antes del 16 de dic. Se puede cambiar.
- El panel contiene el texto original de lo que dictaron los participantes: debe ir detrás de HTTPS y con una contraseña fuerte. Los CSV neutralizan fórmulas (`=`, `+`, `-`, `@`).
- La app no tiene interfaz de evaluación (sigue vigente la decisión del 30 nov); la subida es automática.
- Las pruebas del SQL de PostgreSQL usan PGlite (PostgreSQL en WASM) como dependencia de desarrollo; en esta PC no hay Docker ni PostgreSQL.

## Cambio · Horas relativas y horario silencioso (pedido por Jesus, 12 dic 2026)
- Un recordatorio que vence en menos de 1 hora (contado desde que se planean los avisos) ignora el horario silencioso, para que "recuérdame sacar la basura en un minuto" suene aunque sea de noche. Desde 1 hora o más, la regla de CLAUDE.md sigue igual (Baja y Media se mueven al final del horario; Alta y Crítica nunca).
- La regla vive en `AlertPlanner` (constante `SOON`) y se decide por el tiempo que falta, no por cómo lo dijo el usuario, así que también aplica si lo escribe como "hoy a las 11:30" con menos de una hora de margen.
- Si la hora que dio la IA pasa mientras el usuario confirma, se guarda y avisa a los 10 s (en vez de "Esa fecha ya pasó"). Una fecha pasada elegida a mano sigue rechazándose.

## Cambio · Modelo de Gemini por defecto (12 dic 2026)
- El modelo por defecto pasa de `gemini-3.8-flash` a `gemini-3.6-flash`. Midiendo con la llave de Jesus, 3.8 tardó entre 11 y 27 s para una frase simple y dio 504 (el límite del backend es 15 s); 3.6 y 3.5 responden en unos 3 s con la hora correcta. 3.7 respondió 503 por alta demanda.
- Se descartó `gemini-3.5-flash-lite`: es rápido pero puso mal la zona horaria (`21:29:19-08:00` en vez de `13:29:19-08:00`).
- `GEMINI_MODEL` en `.env` sigue mandando sobre el valor por defecto.

## Cambio · Tiempo límite de respuesta de Gemini (12 dic 2026)
- Gemini llegó a tardar 28–43 s por frase (saturación del servicio) y el límite de 15 s de CLAUDE.md dejaba a los participantes en el formulario manual. El límite del backend sube a 45 s y es configurable con `GEMINI_TIMEOUT_MS`; sigue regresando 504 al pasarse.
- La app espera hasta 60 s (lectura), más que el backend, para ver su respuesta en vez de rendirse antes. Un `SocketTimeoutException` ahora se registra como `TIMEOUT` (antes `NETWORK`), para no ensuciar el análisis de errores de IA.
- Costo: con Gemini lento, el participante puede esperar hasta ~45 s con "Entendiendo tu recordatorio…". Esa latencia queda en `parseLatencyMs`.

## Cambio · Paso de Xiaomi en la pantalla 00 (12 dic 2026)
- Prueba con un Black Shark (MIUI 13, Android 12): con el teléfono bloqueado, MIUI rechazaba abrir `AlarmActivity` (`Permission Denied Activity KeyguardLocked`) porque el permiso propio "Mostrar en pantalla de bloqueo" (app op `10020`) estaba en "ignorar". Con ese permiso concedido la alarma despertó la pantalla y sonó. "Mostrar ventanas emergentes en segundo plano" ya venía permitido por defecto.
- Se agrega a 00 una tarjeta "Pantalla de bloqueo (Xiaomi)" que solo aparece en MIUI/HyperOS. MIUI se detecta por la presencia de `com.miui.securitycenter` (declarado en `<queries>`) o por la marca (xiaomi, redmi, poco, blackshark): Black Shark se reporta como `blackshark`, no como Xiaomi.
- El botón abre el editor de permisos de MIUI para la app (`miui.intent.action.APP_PERM_EDITOR`) y, si no existe en ese teléfono, los datos de la app.
- El estado se lee por reflexión (`AppOpsManager.checkOpNoThrow(10020)`); si no se puede leer, la tarjeta sigue mostrando "Permitir". **No bloquea "Empezar"**: no es crítico porque la lectura depende de MIUI y no queremos atrapar a nadie por un falso negativo.
- MIUI restablece estos permisos cuando se reinstala el APK: quien reciba un APK nuevo tendrá que volver a activarlo. Además, la pantalla 00 solo reaparece si falta un permiso crítico estándar, así que en un teléfono que ya hizo el onboarding la tarjeta no se vuelve a mostrar.

## Cambio · Panel /admin sin contraseña desde la misma PC (12 dic 2026)
- Pedido de Jesus: en local no debe pedir contraseña. Se considera "local" solo si la conexión viene de 127.0.0.1/::1, **no** trae cabeceras de proxy (`X-Forwarded-For`, `X-Real-Ip`, `Forwarded`, `Cf-Connecting-Ip`, `Cf-Ray`, `Cf-Visitor`) y el `Host` es `localhost`, `127.0.0.1` o `[::1]`.
- Motivo: `cloudflared` entrega las peticiones del túnel al backend desde 127.0.0.1, así que mirar solo la dirección del socket dejaría el panel público sin contraseña. Cloudflare siempre agrega sus cabeceras y un visitante remoto no puede quitarlas; la comprobación del `Host` evita ataques de DNS rebinding desde una página abierta en el navegador local.
- Por el túnel, por Caddy/Docker o desde cualquier otra máquina sigue pidiendo `ADMIN_PASSWORD`. `ADMIN_LOCAL_NO_AUTH=false` desactiva el atajo. Si no hay `ADMIN_PASSWORD`, el panel solo es accesible desde la misma PC.
- Limitación: cualquier persona con sesión en esta PC puede abrir el panel sin contraseña.

## Cambio · Preparar WhatsApp para Meta real (12 dic 2026)
- La versión de la Graph API deja de estar fija en `v19.0` (retirada): `WHATSAPP_API_VERSION`, por defecto `v26.0` (vigente desde el 29 jul 2026 según el changelog de Meta).
- Los teléfonos se envían a Meta solo con dígitos (sin `+` ni espacios). En el webhook, el remitente se busca con las dos formas mexicanas (`52`+10 y `521`+10), porque las fuentes consultadas se contradicen sobre cuál usa Meta y no hay cuenta real para comprobarlo. Lo guardado en `devices.phone` no se cambia.
- El error de Meta conserva su código (`err.code`) para distinguir destinatario no permitido, token vencido o plantilla no aprobada.
- `npm run meta:check` revisa llaves, el número y el estado de las plantillas contra Meta sin mandar mensajes (necesita `WHATSAPP_WABA_ID` para las plantillas). La guía de configuración está en `docs/META-WHATSAPP.md`.
- Límite: sin URL fija, el webhook de Meta se rompe cada vez que el túnel rápido cambia de dirección. Los mensajes salientes y la verificación del número no dependen de eso.

- Calendario elegido en Perfil: el selector lista los calendarios con permiso de escritura (cuenta incluida, porque los nombres se repiten) y `CalendarWriterImpl` usa el elegido; si ya no existe, cae al primer `@gmail.com`. Se agregó la opción "Predeterminado" para volver atrás. Un evento ya creado se queda en su calendario aunque cambies de calendario (Android no permite moverlo).
- Desconectar WhatsApp en Perfil ahora avisa al backend (`DELETE /whatsapp`); antes solo olvidaba el número en la app.

## Telegram reemplaza a WhatsApp (13 dic 2026)
Jesús no pudo completar el alta de Meta (el número de prueba de WhatsApp Cloud API daba "Couldn't create the test account"), así que el canal de mensajes pasó a **Telegram**. La lógica de niveles, el `AlertPlanner` y la evaluación no cambian.
- **Vinculación:** un bot no puede escribirle a un número de teléfono; solo a quien le dio «Iniciar». Por eso se quitaron las pantallas 08/09 (número + código de 6 dígitos) y hay una sola pantalla «Conectar Telegram»: la app pide `POST /telegram/link/start`, abre `https://t.me/<bot>?start=<codigo>`, la persona pulsa Iniciar y la app sondea `GET /telegram/link/status` cada 2 s (máx. 10 min, lo que dura el código). El código es de un solo uso.
- **Sin webhook:** el servidor lee los mensajes con *long polling* (`getUpdates`). No hace falta URL pública fija, así que el túnel rápido de Cloudflare ya no rompe nada. Al arrancar borra cualquier webhook viejo (si no, `getUpdates` falla).
- **Respuestas del bot:** `listo`/`hecho`/`ya` marca como hecho el recordatorio más cercano; `baja` (o `/stop`) deja de enviar. Los chats que no están vinculados reciben silencio. Un mismo chat solo puede estar vinculado a un dispositivo (si se reinstala, el nuevo reemplaza al viejo).
- **Modo simulado:** `TELEGRAM_MODE=mock` no llama a Telegram; en `link/status` un enlace pendiente cuenta como confirmado, para probar todo sin bot.
- **Base de datos (migración 2):** `devices` gana `chat_id` y `tg_username`; nueva tabla `telegram_links`; se elimina `verifications`; `sends.wa_message_id` pasa a `sends.message_id`. Los dispositivos que estaban verificados por WhatsApp quedan `verified=0` y deben vincularse otra vez.
- **Variables:** `TELEGRAM_MODE` y `TELEGRAM_BOT_TOKEN` reemplazan a todas las `WHATSAPP_*`. `npm run telegram:check` reemplaza a `meta:check` (revisa token, bot y webhook sin mandar mensajes). Se borraron `phone.js`, `metaCheck.js`, `docs/META-WHATSAPP.md` y sus pruebas (siguen en el historial de git).
- **Nombres internos sin cambiar:** en la app el texto visible dice Telegram, pero `LevelConfig.whatsapp*`, `Channel.WHATSAPP` y la preferencia `whatsapp_connected` conservan su nombre, porque están guardados en Room/DataStore y en el JSON de evaluación; renombrarlos rompería los datos ya registrados. `settings.whatsappPhone` ahora guarda el `@usuario` de Telegram (o «Telegram»).
- **Límite:** el mensaje de recordatorio es texto simple (sin botones). Telegram limita a ~30 mensajes/segundo en total, de sobra para el estudio.