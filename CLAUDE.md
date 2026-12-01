# CLAUDE.md — Avisame

App de Android de recordatorios por voz. El usuario dicta (o escribe) lo que quiere recordar. Gemini saca la tarea, la fecha, la hora y la importancia, y la app avisa con la insistencia de ese nivel: notificaciones, WhatsApp, alarma y Google Calendar.

## Contexto (léelo antes de empezar)
- Es el **proyecto de tesis** de Jesus Martin Gallardo (IT Step Academy, Tijuana, Seminario de Titulación). Título: *"Diseño, desarrollo y evaluación de una aplicación móvil de recordatorios por voz con inteligencia artificial que adapta la insistencia de los avisos según su urgencia"*.
- **Fecha límite: 16 de diciembre de 2026.** Antes de esa fecha hay que probar la app con participantes y juntar datos. Prioriza que funcione y que registre los datos de evaluación por encima del pulido visual.
- Es un **prototipo para evaluar**, no un producto para publicar en Play Store.
- La tesis evalúa dos cosas, y la app tiene que registrar datos para ambas (ver "Evaluación"):
  1. Qué tanto coincide el nivel que elige la IA con el que elige el usuario (kappa ponderado).
  2. Si la insistencia de los avisos se siente adecuada.
- Diseño (fuente de verdad de la UI): https://www.figma.com/design/G9Ro0YiP8yAxx0MdS3oBST/App-de-recordatorios-de-voz
- Repo: git local, sin GitHub por ahora.

## Cómo trabajar
- Construye el proyecto completo siguiendo las **Fases** del final, en orden. Al terminar cada fase: compila, corre las pruebas, haz commit y sigue con la siguiente.
- No te detengas a preguntar por detalles menores: elige lo más simple que cumpla este documento y anótalo en `DECISIONES.md`.
- Sí detente y pregunta si algo requiere una cuenta, una llave o una acción de Jesus (ver "Lo que hace Jesus").
- Todo lo que dependa de servicios externos (Gemini, WhatsApp) tiene un **modo simulado**, para poder desarrollar y probar sin llaves ni aprobaciones de Meta.
- Textos de la UI en español (México). Código, nombres de clases y mensajes de commit en inglés.

---

## Stack

| Capa | Tecnología |
|---|---|
| App | Kotlin, Jetpack Compose, Material 3, un solo módulo `app` |
| Arquitectura | MVVM (ViewModel + StateFlow), repositorios, inyección manual con un `AppContainer` (sin Hilt) |
| Navegación | Navigation Compose |
| BD local | Room |
| Preferencias | DataStore (configuración de niveles, número de WhatsApp, modo evaluación) |
| HTTP | Retrofit + kotlinx.serialization |
| Voz a texto | `SpeechRecognizer` de Android, idioma `es-MX` |
| Avisos | `AlarmManager` (`setAlarmClock` para alarmas, `setExactAndAllowWhileIdle` para notificaciones) |
| Calendario | `CalendarContract` (calendario de la cuenta de Google del teléfono) |
| IA | **Gemini**, llamado solo desde el backend con `@google/genai` y salida JSON estructurada |
| Backend | Node.js 20+, Express, SQLite (`better-sqlite3`), `node-cron`, `zod` |
| WhatsApp | WhatsApp Business Cloud API (Meta), desde el backend |
| Pruebas | JUnit + Turbine en la app, Vitest + Supertest en el backend |
| SDK | minSdk 26, targetSdk/compileSdk la última estable |

**Reglas de seguridad**
- Las llaves (`GEMINI_API_KEY`, `WHATSAPP_TOKEN`, `WHATSAPP_APP_SECRET`) viven solo en `backend/.env`. Nunca en el APK, nunca en git. Agrega `.env` al `.gitignore` antes del primer commit.
- La app se identifica con un `deviceId` (UUID que genera al instalarse) en el encabezado `X-Device-Id`, más una llave compartida `X-App-Key` (`APP_API_KEY` en el backend, `BuildConfig.APP_API_KEY` en la app). Es suficiente para un prototipo.

---

## Estructura del repo

```
avisame/
├── CLAUDE.md
├── DECISIONES.md                 # decisiones menores que tomes tú
├── android/
│   └── app/src/main/java/com/avisame/
│       ├── AvisameApp.kt         # Application + AppContainer + canales de notificación
│       ├── MainActivity.kt
│       ├── ui/
│       │   ├── theme/            # Color.kt, Type.kt, Theme.kt
│       │   ├── components/       # SeverityChip, ReminderCard, BottomNav, Stepper, SettingRow, SectionLabel
│       │   ├── onboarding/       # 00 · Permisos
│       │   ├── home/             # 01 · Inicio
│       │   ├── listening/        # 02 · Escuchando
│       │   ├── confirm/          # 03 · Confirmar + 07 · Cambiar importancia (sheet) + datos faltantes
│       │   ├── history/          # 04 · Historial + 10 · Detalle del recordatorio
│       │   ├── profile/          # 05 · Perfil y ajustes + sección Evaluación
│       │   ├── levels/           # 06 · Editar nivel
│       │   ├── whatsapp/         # 08 · Conectar WhatsApp, 09 · Verificar número
│       │   ├── alarm/            # 11 · Alarma sonando (Activity de pantalla completa)
│       │   └── feedback/         # 12 · ¿Qué tal la insistencia? (sheet)
│       ├── domain/               # Reminder, Severity, LevelConfig, Channel, AlertPlan
│       ├── data/
│       │   ├── db/               # Room: entidades, DAOs, AppDatabase
│       │   ├── prefs/            # DataStore
│       │   ├── remote/           # Retrofit: AvisameApi
│       │   └── repo/             # ReminderRepository, SettingsRepository, EvaluationRepository
│       ├── scheduling/           # AlertPlanner (puro), AlertScheduler, AlertReceiver, BootReceiver, ActionReceiver
│       ├── calendar/             # CalendarWriter
│       ├── evaluation/           # EventLogger, CsvExporter
│       └── voice/                # SpeechController
└── backend/
    ├── package.json
    ├── .env.example
    └── src/
        ├── index.js
        ├── config.js             # lee .env y valida con zod
        ├── db.js                 # SQLite + migraciones
        ├── middleware/auth.js    # X-App-Key + X-Device-Id
        ├── routes/parse.js       # POST /parse
        ├── routes/reminders.js   # POST/PUT/DELETE /reminders
        ├── routes/whatsapp.js    # verificación del número
        ├── routes/webhook.js     # webhook de Meta
        ├── services/gemini.js
        ├── services/whatsapp.js  # modo real y modo simulado
        └── jobs/sender.js        # node-cron: manda los WhatsApp pendientes
```

---

## Diseño

### Tokens (de Figma)
- Pantalla base **360 × 800**, márgenes laterales **16 dp**, fuente **Inter**
- Índigo principal `#4F46E5` · índigo claro `#EEF2FF` · texto índigo oscuro `#3730A3`
- Fondo `#F7F7FB` · tarjetas `#FFFFFF` con borde `#E5E7EB` y radio 16 · botones radio 12
- Texto: principal `#111827`, secundario `#6B7280`, etiquetas de sección `#9CA3AF` (12 Semi Bold, mayúsculas)
- Verde claro `#DCFCE7` / verde texto `#166534` (estado "Conectado")
- Explicación de la IA: fondo `#FFF7ED`, texto `#9A3412`
- La pantalla 02 usa **fondo oscuro**
- Barra de estado 32 dp · Nav inferior 72 dp

Pon todo en `ui/theme/`. No escribas colores sueltos dentro de las pantallas.

### Componentes
- **`SeverityChip`**: píldora de 23 dp con punto de color + texto. Baja (verde), Media (amarillo), Alta (naranja), Crítica (rojo). Fondo claro del mismo tono.
- **`ReminderCard`**: 328 × 101 dp. Props `titulo`, `fecha`, `canal`, `severidad`, `completado` (atenuado si está completado).
- **`BottomNav`**: Historial · **Inicio** (centro) · Perfil.
- **`Stepper`** (− n +), **`SettingRow`** (ícono en caja de 36 dp + título + subtítulo + control a la derecha), **`SectionLabel`**, **`Switch`** índigo.

### Pantallas que ya están en Figma

**01 · Inicio**, con nav (Inicio activo)
- "Hola, {nombre}" + "¿Qué quieres que te recuerde?"
- Botón de micrófono grande (112 dp dentro de un halo de 150 dp) + "Toca para hablar" + ejemplo "Recuérdame llamar al dentista el sábado a las 10"
- Abajo, el campo "Escribe un recordatorio…" con botón enviar
- Micrófono → 02. Enviar → `/parse` → 03

**02 · Escuchando**, sin nav, fondo oscuro
- "Escuchando…", micrófono con 3 halos animados (230/176/124 dp), onda de 16 barras que se mueve con `onRmsChanged`, transcripción en vivo con `onPartialResults`
- "Habla con naturalidad: la IA detecta la fecha, la hora y qué tan importante es."
- **Cancelar** regresa a 01. **Listo** (o el fin del habla) → `/parse` → 03
- Mientras espera la respuesta de `/parse`, muestra un indicador "Entendiendo tu recordatorio…"

**03 · Confirmar recordatorio**, sin nav
- Atrás + "Nuevo recordatorio", badge "La IA interpretó tu solicitud"
- Tarjeta: título, frase original, **Fecha y hora**, **Importancia** (chip + enlace **"Cambiar"** → 07)
- "Cómo te voy a avisar": los canales que salen de la `LevelConfig` del nivel, cada uno con su detalle (ej. "3 mensajes: 8:00, 8:30 y 9:00 AM")
- Caja con la explicación de la IA
- **Editar** permite cambiar título, fecha y hora con pickers de Material 3. **Guardar** guarda, programa los avisos y regresa a 01 con un snackbar "Recordatorio creado"

**04 · Historial**, con nav (Historial activo)
- "Historial" + "{n} recordatorios este mes", buscador, filtros Todos / Pendientes / Completados
- Secciones HOY, ESTA SEMANA, MÁS ADELANTE y ANTERIORES con `ReminderCard`
- Tocar una tarjeta → 10 · Detalle

**05 · Perfil y ajustes**, con nav (Perfil activo)
- Avatar con iniciales + nombre (editable) + "Perfil y preferencias"
- CONEXIONES: WhatsApp (→ 08, o "Conectado"), Google Calendar (pide permiso y deja elegir el calendario), Alarmas del sistema (estado del permiso de alarmas exactas)
- CÓMO AVISAR SEGÚN IMPORTANCIA: 4 filas → 06
- GENERAL: Idioma de voz (Español (MX)), Horario silencioso (switch + hora de inicio y fin, por defecto 22:00–07:00)
- **EVALUACIÓN** (no está en Figma, mismo estilo de filas): código de participante, "Preguntar qué tal la insistencia" (switch, encendido por defecto), "Elegir mi nivel antes de ver el de la IA" (switch, apagado por defecto), "Exportar datos (CSV)", "Borrar datos de evaluación"

**06 · Editar nivel**, sin nav
- Atrás + "Nivel" + chip
- NOTIFICACIONES: cantidad (stepper 0–5) + chips de cuándo (minutos antes: 0, 5, 10, 15, 30, 60, 120, 1440) + "+"
- ALARMA: switch
- WHATSAPP: switch, mensajes (stepper 1–5), cada (selector 5/10/15/30/60 min). Si WhatsApp no está conectado, el switch está deshabilitado y lleva un enlace a 08
- CALENDARIO: switch
- Vista previa en una frase para un ejemplo a las 9:00 AM
- **Restablecer** (vuelve a los valores por defecto) y **Guardar**

**07 · Cambiar importancia**: `ModalBottomSheet` sobre 03
- "Cambiar importancia" + "La IA sugirió {nivel}. Elige otro nivel si no estás de acuerdo."
- 4 opciones (chip + resumen generado de su `LevelConfig` + radio), **Aplicar**

**08 · Conectar WhatsApp**, sin nav
- Número con lada (+52 por defecto), casilla de consentimiento obligatoria ("Acepto recibir mensajes de recordatorio de Avisame por WhatsApp. Puedo dejar de recibirlos cuando quiera respondiendo BAJA."), **Enviar código**, "Ahora no"

**09 · Verificar número**, sin nav
- 6 cajas de dígitos, "Reenviar en 0:60" con cuenta regresiva, **Verificar** (habilitado con los 6 dígitos), "Cambiar número"
- Al verificar: guarda el número y regresa a 05 con WhatsApp "Conectado"

### Pantallas que no están en Figma (usa el mismo estilo)

**00 · Permisos (onboarding)**: se muestra la primera vez, y otra vez si falta algún permiso crítico. Una tarjeta por permiso con su botón:
1. Micrófono (`RECORD_AUDIO`)
2. Notificaciones (`POST_NOTIFICATIONS`, Android 13+)
3. Alarmas exactas (si `canScheduleExactAlarms()` es falso → `ACTION_REQUEST_SCHEDULE_EXACT_ALARM`)
4. Pantalla completa para la alarma (Android 14+: si `canUseFullScreenIntent()` es falso → `ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`)
5. Sin ahorro de batería (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`), con un texto que explique que en Samsung y Xiaomi sin esto la alarma puede no sonar
6. Calendario (opcional)

Al final pide el nombre del usuario y, si está activo el modo evaluación, el código de participante. Botón **Empezar**.

**Datos faltantes (en 03)**: si `/parse` regresa `faltan`, antes de mostrar 03 aparece un sheet "Me falta {la fecha | la hora | la fecha y la hora}" con los pickers. Se registra en evaluación como `missing_fields`.

**10 · Detalle del recordatorio**: título, frase original, fecha y hora, chip, canales con su estado (programado / enviado / cancelado), y la explicación de la IA. Acciones: **Marcar como hecho**, **Editar** (reutiliza la edición de 03), **Cambiar importancia** (07), **Eliminar** (con confirmación). Cualquier cambio reprograma los avisos.

**11 · Alarma sonando**: Activity de pantalla completa que se ve con el teléfono bloqueado (`showWhenLocked`, `turnScreenOn`). Fondo oscuro, hora grande, título del recordatorio, chip. Botones **Ya lo hice** (lo completa) y **Posponer 10 min**. El sonido es el tono de alarma del sistema en bucle (`AudioAttributes.USAGE_ALARM`) más vibración, hasta que el usuario toque un botón. Si nadie responde en 5 min, deja de sonar y queda la notificación.

**12 · ¿Qué tal la insistencia?**: sheet que aparece al abrir la app después de que un recordatorio se completó o venció, si "Preguntar qué tal la insistencia" está activo. Se pregunta una vez por recordatorio.
- "¿Cómo te pareció la cantidad de avisos para *{título}*?" → **Muy pocos / Adecuados / Demasiados**
- "¿Qué tan importante era para ti?" → los 4 chips
- Opcional: "¿Te sirvió para no olvidarlo?" → Sí / No
- **Enviar** y "Omitir"

---

## Modelo de datos (Room)

```kotlin
enum class Severity { BAJA, MEDIA, ALTA, CRITICA }   // el orden importa para el kappa ponderado
enum class ReminderStatus { PENDIENTE, COMPLETADO, VENCIDO, ELIMINADO }
enum class InputMode { VOZ, TEXTO }

@Entity data class ReminderEntity(
  @PrimaryKey val id: String,             // UUID
  val title: String,
  val originalText: String,
  val dueAt: Long,                        // epoch millis
  val severity: Severity,                 // nivel final
  val aiSeverity: Severity,               // lo que sugirió la IA (no cambia)
  val aiExplanation: String,
  val inputMode: InputMode,
  val status: ReminderStatus,
  val calendarEventId: Long?,
  val whatsappSynced: Boolean,
  val createdAt: Long,
  val completedAt: Long?,
  val levelConfigSnapshot: String         // JSON de la LevelConfig usada (para la evaluación)
)

@Entity data class AlertEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val reminderId: String,
  val type: String,                       // NOTIFICATION | ALARM | WHATSAPP | CALENDAR
  val scheduledAt: Long,
  val firedAt: Long?,
  val state: String                       // PROGRAMADO | DISPARADO | CANCELADO
)

@Entity data class EvaluationEventEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val participantId: String,
  val reminderId: String?,
  val type: String,                       // ver "Eventos" en Evaluación
  val at: Long,
  val payload: String                     // JSON
)

@Entity data class FeedbackEntity(
  @PrimaryKey val reminderId: String,
  val insistence: String,                 // MUY_POCOS | ADECUADOS | DEMASIADOS
  val userImportance: Severity,
  val helped: Boolean?,
  val answeredAt: Long
)
```

`LevelConfig` se guarda en DataStore como JSON, una por nivel:

```kotlin
@Serializable data class LevelConfig(
  val notifications: Int,
  val minutesBefore: List<Int>,          // tamaño = notifications; 0 = a la hora
  val alarm: Boolean,
  val whatsapp: Boolean,
  val whatsappMessages: Int,
  val whatsappIntervalMin: Int,          // el último mensaje sale a la hora del recordatorio
  val calendar: Boolean
)
```

Valores por defecto:
| Nivel | Notificaciones | Alarma | WhatsApp | Calendario |
|---|---|---|---|---|
| BAJA | 1: `[0]` | no | no | sí |
| MEDIA | 2: `[30, 0]` | no | no | sí |
| ALTA | 2: `[30, 0]` | no | 1 mensaje | sí |
| CRITICA | 2: `[30, 0]` | sí | 3 mensajes cada 30 min | sí |

---

## Lógica de avisos

### `AlertPlanner` (función pura, con pruebas unitarias)
`plan(dueAt, LevelConfig, now, quietHours, whatsappConnected): List<PlannedAlert>`
- Una notificación por cada valor de `minutesBefore` → `dueAt - minutos`
- Alarma → `dueAt`
- WhatsApp → `whatsappMessages` envíos que terminan en `dueAt`, separados por `whatsappIntervalMin` (3 cada 30 min a las 9:00 → 8:00, 8:30, 9:00). Solo si `whatsappConnected`.
- Descarta los avisos que ya pasaron. Si todos pasaron, programa una notificación en `now + 1 min`.
- Horario silencioso: las notificaciones de BAJA y MEDIA que caigan dentro se mueven al final del horario. ALTA y CRITICA no se mueven.
- Pruebas unitarias para cada nivel, para avisos que ya pasaron y para el horario silencioso.

### Programación en Android
- Canales: `baja`, `media`, `alta` (importancia alta, con sonido) y `critica_alarma` (importancia máxima, sonido de alarma).
- Notificaciones: `setExactAndAllowWhileIdle` → `AlertReceiver` → notificación con acciones **Hecho** y **Posponer 10 min** (las atiende `ActionReceiver`).
- Alarma: `setAlarmClock` → `AlertReceiver` → notificación de pantalla completa que abre 11.
- `BootReceiver` (`BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `TIME_SET`, `TIMEZONE_CHANGED`) reprograma todos los `AlertEntity` en estado PROGRAMADO.
- Al completar, editar o eliminar un recordatorio: cancela sus alarmas locales, actualiza o borra el evento de calendario y hace `PUT` o `DELETE` en el backend para el WhatsApp.
- Un recordatorio PENDIENTE pasa a VENCIDO 2 h después de `dueAt` si nadie lo marcó como hecho (revisión al abrir la app y en cada `AlertReceiver`).
- Posponer: mueve **solo el aviso actual** 10 min. No cambia `dueAt`.

### Google Calendar
- `CalendarContract.Events`, permisos `READ_CALENDAR` y `WRITE_CALENDAR`.
- El calendario se elige en Perfil. Por defecto, el primer calendario de la cuenta `@gmail.com` que tenga permiso de escritura.
- El evento dura 30 min, con título = título del recordatorio y descripción = "Creado por Avisame · Importancia {nivel}".
- Guarda `calendarEventId` para editarlo o borrarlo.

---

## IA: `POST /parse` (Gemini)

**Entrada**
```json
{ "text": "Recuérdame pagar la renta mañana a las 9, es muy importante", "now": "2026-11-30T18:00:00-08:00", "timezone": "America/Tijuana" }
```

**Salida** (validada con zod)
```json
{
  "title": "Pagar la renta",
  "dueAt": "2026-12-01T09:00:00-08:00",
  "severity": "CRITICA",
  "explanation": "Dijiste \"muy importante\" y es un pago con fecha.",
  "missing": []
}
```
- `missing` ⊆ `["date","time"]`. Si falta la fecha o la hora, `dueAt` es `null`.
- `title`: corto, en infinitivo, sin "recuérdame".
- `explanation`: una oración en español, de máximo 140 caracteres, que mencione la pista que usó.

**Implementación**
- `@google/genai`, `config: { responseMimeType: "application/json", responseSchema }`, `temperature: 0.2`.
- Modelo en `GEMINI_MODEL`. Por defecto `gemini-3.7-flash`; antes de fijarlo, revisa en https://ai.google.dev/gemini-api/docs/models cuál es el Flash estable más nuevo.
- Si la respuesta no pasa la validación: reintenta una vez. Si vuelve a fallar → `502 { error: "AI_INVALID" }`.
- Timeout de 15 s → `504`.
- `GEMINI_MODE=mock` regresa una respuesta fija calculada con reglas simples (palabras clave + "mañana"/"hoy"/hora). Sirve para desarrollar sin llave.

**Prompt de sistema** (en `services/gemini.js`; guárdalo también como `backend/prompts/parse.md` para la tesis):
> Eres el asistente de una app de recordatorios en español de México. Recibes una frase del usuario, la fecha y hora actuales y su zona horaria. Extrae: un título corto en infinitivo; la fecha y hora del recordatorio en ISO 8601 con zona horaria; y el nivel de importancia.
> Niveles:
> - BAJA: algo opcional o sin consecuencia si se olvida (ej. ver una serie, comprar algo no urgente).
> - MEDIA: tareas normales del día con algo de consecuencia (ej. llamar a alguien, entregar algo sin penalización fuerte).
> - ALTA: compromisos con otras personas o con consecuencia clara (citas, juntas, entregas con fecha, pagos sin recargo inmediato).
> - CRITICA: salud, dinero con recargo o multa, trámites con fecha límite, o cuando el usuario dice que es muy importante o urgente.
> Las palabras del usuario ("urgente", "muy importante", "no se me puede olvidar") suben el nivel. "Si puedes" o "cuando sea" lo bajan.
> Resuelve las fechas relativas (hoy, mañana, el sábado, en 2 horas) con la fecha actual que se te da. Si dice "el sábado", es el próximo sábado. Si dice una hora sin AM/PM, elige la más lógica para la tarea. Si no hay fecha o no hay hora, ponlas en "missing" y no las inventes.
> Explica en una oración por qué elegiste el nivel.
> Responde solo con el JSON del esquema.

**En la app**: sin red o con un error de `/parse` → mensaje "No pude entender tu recordatorio. Revisa tu conexión o escríbelo tú." y un formulario manual (título, fecha, hora, nivel). Se registra `ai_error`.

**Validaciones** (actividad de clase "tabla de flujo"):
- Petición vacía → **"Escribe o dicta tu recordatorio"** (no se llama a `/parse`)
- Sin fecha u hora → **"Falta la fecha o la hora"** (sheet de datos faltantes)
- Fecha en el pasado → **"Esa fecha ya pasó"**

---

## Backend

### Endpoints
Todos piden `X-App-Key` y `X-Device-Id`, excepto `/webhook` y `/health`.

| Método | Ruta | Qué hace |
|---|---|---|
| GET | `/health` | `{ ok: true }` |
| POST | `/parse` | Gemini → JSON (arriba) |
| POST | `/whatsapp/verify/start` | `{ phone }` → genera un código de 6 dígitos (vence en 10 min) y lo manda con la plantilla de autenticación |
| POST | `/whatsapp/verify/check` | `{ phone, code }` → marca el número como verificado para ese `deviceId` |
| DELETE | `/whatsapp` | desconecta el número |
| POST | `/reminders` | `{ id, title, dueAt, sends: [ISO...] }` → guarda los envíos pendientes |
| PUT | `/reminders/:id` | reemplaza los envíos pendientes |
| DELETE | `/reminders/:id` | cancela los envíos pendientes |
| GET | `/webhook` | verificación de Meta (`hub.verify_token`) |
| POST | `/webhook` | mensajes entrantes. Valida la firma `X-Hub-Signature-256` con `WHATSAPP_APP_SECRET` |

### SQLite
- `devices(device_id, phone, verified, opted_out, created_at)`
- `verifications(phone, code_hash, expires_at, attempts)`: máximo 5 intentos
- `reminders(id, device_id, title, due_at, status)`
- `sends(id, reminder_id, send_at, state, sent_at, wa_message_id, error)`

### Envío
- `jobs/sender.js`: cada minuto toma los `sends` con `send_at <= now` y `state = PENDIENTE`, los manda con la plantilla `recordatorio_avisame` ("Recordatorio: {{1}} a las {{2}}.") y los marca ENVIADO o ERROR. Un solo reintento.
- No manda nada si el dispositivo tiene `opted_out` o el número no está verificado.
- Webhook entrante:
  - "listo", "hecho" o "ya" → marca el recordatorio más próximo como completado, cancela sus envíos pendientes y contesta "¡Listo! Lo marqué como hecho." (es texto libre, dentro de la ventana de 24 h).
  - "BAJA" → `opted_out = true` y lo confirma.
  - La app consulta `GET /reminders/status?ids=...` al abrir, para sincronizar los que se completaron por WhatsApp.
- `WHATSAPP_MODE=mock`: no llama a Meta; imprime en consola y guarda como ENVIADO. El código de verificación en modo simulado siempre es `123456`.

### `.env.example`
```
PORT=3000
APP_API_KEY=
GEMINI_API_KEY=
GEMINI_MODEL=gemini-3.7-flash
GEMINI_MODE=real            # real | mock
WHATSAPP_MODE=mock          # real | mock
WHATSAPP_TOKEN=
WHATSAPP_PHONE_NUMBER_ID=
WHATSAPP_APP_SECRET=
WHATSAPP_VERIFY_TOKEN=
WHATSAPP_TEMPLATE_REMINDER=recordatorio_avisame
WHATSAPP_TEMPLATE_CODE=codigo_avisame
WHATSAPP_TEMPLATE_LANG=es_MX
DB_PATH=./data/avisame.db
TZ=America/Tijuana
```

### Conexión desde la app
- `BuildConfig.API_BASE_URL`. Debug en emulador: `http://10.0.2.2:3000`. Teléfono real: la IP de la PC o un túnel (ngrok / cloudflared), que también sirve para el webhook de Meta.
- Para las pruebas con participantes, el backend tiene que estar desplegado con HTTPS (un VM con Docker + Caddy). Incluye `backend/Dockerfile` y `docker-compose.yml`.

---

## Evaluación (tesis)

La app registra todo en `EvaluationEventEntity`, siempre (no solo en modo evaluación). Cada evento lleva el `participantId` (vacío si no hay).

### Eventos
| type | Cuándo | payload |
|---|---|---|
| `reminder_created` | al guardar | `inputMode`, `originalText`, `aiSeverity`, `finalSeverity`, `changedLevel`, `missingFields`, `parseLatencyMs`, `levelConfig` |
| `level_changed` | en 07 o en el detalle | `from`, `to`, `where` (`confirm` \| `detail`) |
| `user_pre_rating` | si está activo "Elegir mi nivel antes de ver el de la IA" | `userSeverity` (se elige en 03 antes de mostrar el chip de la IA) |
| `alert_fired` | en cada aviso | `alertType`, `scheduledAt`, `firedAt`, `index` (1..n) |
| `alert_action` | Hecho / Posponer / Apagar | `action`, `alertType`, `secondsSinceFired` |
| `reminder_completed` | al completar | `via` (`app` \| `notificacion` \| `alarma` \| `whatsapp`), `alertsBeforeCompletion`, `minutesFromDue` |
| `reminder_expired` | al vencer | `alertsFired` |
| `feedback` | en 12 | `insistence`, `userImportance`, `helped` |
| `ai_error` | error de `/parse` | `code` |
| `level_config_changed` | en 06 | `level`, `before`, `after` |

### Exportar
- Perfil › Evaluación › **Exportar datos (CSV)** genera dos archivos y los comparte con `ACTION_SEND` (FileProvider):
  - `avisame_{participante}_recordatorios.csv`: una fila por recordatorio: `participant_id, reminder_id, created_at, input_mode, original_text, ai_severity, user_pre_rating, final_severity, changed_level, missing_fields, parse_latency_ms, due_at, status, completed_via, alerts_fired, alerts_before_completion, minutes_from_due, feedback_insistence, feedback_user_importance, feedback_helped`
  - `avisame_{participante}_eventos.csv`: todos los eventos crudos
- Fechas en ISO 8601 con zona horaria. Severidades como texto **y** como número (BAJA=1 … CRITICA=4), para calcular el kappa ponderado.
- **Borrar datos de evaluación** pide confirmación y borra eventos y feedback, no los recordatorios.

### Para el análisis
- Concordancia IA–usuario: `ai_severity` contra `user_pre_rating` (si se usó el modo ciego) o contra `final_severity`, más `feedback_user_importance`.
- Insistencia percibida: distribución de `feedback_insistence` por nivel.
- Incluye `analysis/README.md` con un script `analysis/kappa.py` (pandas + scikit-learn, `cohen_kappa_score(weights="quadratic")` y `"linear"`) que lee los CSV y saca: kappa ponderado, matriz de confusión IA vs usuario y la tabla de insistencia por nivel.

---

## Permisos (AndroidManifest)
`RECORD_AUDIO`, `INTERNET`, `POST_NOTIFICATIONS`, `USE_EXACT_ALARM`, `SCHEDULE_EXACT_ALARM` (con `maxSdkVersion="32"`), `USE_FULL_SCREEN_INTENT`, `RECEIVE_BOOT_COMPLETED`, `VIBRATE`, `WAKE_LOCK`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `READ_CALENDAR`, `WRITE_CALENDAR`.
Agrega `<queries>` con `android.speech.RecognitionService` para que `SpeechRecognizer` funcione en Android 11+.

---

## Criterios de aceptación (pruébalos todos antes de dar el proyecto por terminado)
1. Si digo la fecha y la hora, el recordatorio se guarda con la fecha y hora correctas (zona America/Tijuana).
2. Si es CRÍTICO, la alarma suena con el teléfono bloqueado y la pantalla apagada.
3. Si cambio la configuración de un nivel, los recordatorios nuevos usan la configuración nueva y los que ya existen no cambian.
4. Si cambio el nivel en 07, los canales de 03 se actualizan y se registra `level_changed`.
5. Al reiniciar el teléfono, los avisos pendientes siguen programados.
6. Al marcar como hecho (en la app, en la notificación, en la alarma o por WhatsApp), se cancelan los avisos que faltan.
7. El CSV exportado trae una fila por recordatorio, con `ai_severity` y `final_severity`.
8. Sin red, la app no se cae y deja crear el recordatorio a mano.
9. El backend en modo simulado deja probar todo el flujo de WhatsApp, incluida la verificación con `123456`.

Deja en `PRUEBAS.md` una lista de pruebas manuales en un teléfono real (Samsung o Xiaomi si es posible) con estos 9 puntos.

---

## Fases (en este orden; commit al final de cada una)

| # | Fase | Listo cuando |
|---|---|---|
| 1 | Proyecto Android + backend vacío, `.gitignore`, `.env.example`, `git init` | compilan los dos, `/health` responde |
| 2 | Tema + componentes con `@Preview` | se ven igual que en Figma |
| 3 | Pantallas 01–12 + 00 con datos falsos + navegación | se puede recorrer toda la app |
| 4 | Room + DataStore + repositorios | crear, editar, completar y borrar persisten |
| 5 | Voz (`SpeechController`) | se dicta y la transcripción aparece en 02 |
| 6 | Backend `/parse` con Gemini + modo simulado + pruebas | 10 frases de ejemplo regresan JSON válido |
| 7 | Conectar app ↔ `/parse` + validaciones + datos faltantes + formulario manual | flujo completo voz → 03 → guardar |
| 8 | `AlertPlanner` + pruebas unitarias | pasan las pruebas de los 4 niveles |
| 9 | Notificaciones, alarma (11), acciones, BootReceiver, permisos (00) | criterios 1, 2, 5 y 6 |
| 10 | Configuración de niveles (06) y cambio de nivel (07) | criterios 3 y 4 |
| 11 | Google Calendar | se crea, edita y borra el evento |
| 12 | Backend WhatsApp (verificación, envíos, webhook, modo simulado) + pantallas 08/09 | criterio 9 |
| 13 | Evaluación: eventos, feedback (12), exportar CSV, `analysis/kappa.py` | criterio 7 |
| 14 | Docker del backend, `PRUEBAS.md`, README con cómo correr todo | se puede instalar el APK y usarlo con el backend desplegado |

Si el tiempo no alcanza, este es el orden de lo que se puede recortar: primero Google Calendar, luego el webhook de "listo", luego la búsqueda del historial. **No se recorta**: la alarma, el `AlertPlanner`, el registro de evaluación ni el CSV.

---

## Lo que hace Jesus (Claude Code no puede)
- Crear la llave de Gemini en Google AI Studio y ponerla en `backend/.env`.
- Crear la cuenta de Meta Business y la app en Meta for Developers, conseguir el número de prueba, registrar los teléfonos de prueba (hasta 5) y mandar a aprobar las plantillas `recordatorio_avisame` (utility) y `codigo_avisame` (authentication).
- Desplegar el backend con HTTPS y configurar el webhook en Meta.
- Instalar el APK en teléfonos reales y probar la alarma con el teléfono bloqueado.

## Decisiones tomadas
1. 4 niveles (Baja, Media, Alta, Crítica) que el usuario puede modificar.
2. Google Calendar sí entra (vía `CalendarContract`).
3. WhatsApp Business Cloud API (no Telegram).
4. IA: **Gemini**, desde el backend.
5. Sin GitHub por ahora.
6. Fecha límite: 16 de diciembre de 2026.

## Pendiente (no bloquea el desarrollo)
- La metodología de la tesis todavía no define cuál comparación cuenta para el kappa (nivel elegido antes de ver a la IA, nivel final o importancia en el feedback). Por eso la app registra las tres.
- Número de participantes y solicitudes por participante: no cambian el código.
- La pantalla 01 del Figma ya no tiene la lista "Próximos"; no la agregues.
