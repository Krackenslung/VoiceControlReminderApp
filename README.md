# Avisame

App de Android de recordatorios por voz. El usuario dicta lo que quiere recordar, y Gemini saca la tarea, fecha, hora e importancia. La app avisa con notificaciones, alarma, calendario o Telegram según la importancia.

## Cómo correr el proyecto

### Backend
1. Crea un archivo `backend/.env` copiando `backend/.env.example` y rellena las claves (por ejemplo `GEMINI_API_KEY`, etc.).
2. Para desarrollo local:
   ```bash
   cd backend
   npm install
   npm start
   ```
3. Para correr pruebas en el backend:
   ```bash
   cd backend
   npm test
   ```
4. Para despliegue con Docker y HTTPS: ver "Despliegue" más abajo.

### App Android
1. Abre el proyecto en Android Studio.
2. Sincroniza Gradle.
3. Asegúrate de que el archivo `android/local.properties` tenga la URL correcta si corres en dispositivo físico:
   ```properties
   avisame.apiBaseUrl=http://<IP-DE-TU-PC>:3000/
   ```
4. Compila y ejecuta la aplicación en el dispositivo/emulador.

## Pruebas desde esta PC (PostgreSQL + backend + túnel)
Alternativa sin VM: todo corre en tu PC y un túnel de Cloudflare da una URL https. Requiere PostgreSQL portable en `%USERPROFILE%visame-pg` (con `pgsql\` y `data\`), `cloudflared.exe` en `%USERPROFILE%visame-tunnel` y `backend\.env` con `DATABASE_URL` y `ADMIN_PASSWORD`.

- **Arrancar todo:** doble clic en `scripts\start-all.cmd` (o `powershell -ExecutionPolicy Bypass -File scripts\start-all.ps1`). Arranca PostgreSQL, el backend y el túnel, espera a que respondan e imprime la URL pública y la del panel. Es seguro repetirlo: lo que ya corre no se reinicia.
- **La URL del túnel cambia cada vez que el túnel se reinicia** (por ejemplo al apagar la PC). El APK instalado queda apuntando a la URL vieja. Corre `scripts\start-all.ps1 -UpdateApp`: actualiza `android\local.properties`, compila debug y release, e instala el debug en el celular conectado. A los participantes hay que darles el APK nuevo.
- **Apagar todo:** `scripts\stop-all.cmd` (PostgreSQL se detiene de forma limpia y conserva los datos; `-KeepPostgres` lo deja corriendo).
- Los registros quedan en `%USERPROFILE%visame-logs`.
- Si el script se lanza desde una terminal canalizada (`| algo`), la terminal puede quedar esperando porque los procesos heredan la tubería; ejecútalo directo o con doble clic.

## Despliegue (VM con Docker + HTTPS)
Necesitas una VM Linux con Docker, un dominio (o subdominio) cuyo registro A apunte a la IP de la VM, y los puertos 80 y 443 abiertos en el firewall. Caddy consigue y renueva el certificado solo.

1. Copia el repo a la VM (`git clone` o `scp`).
2. `cp .env.example .env` y llena `DOMAIN` y `POSTGRES_PASSWORD` (`openssl rand -hex 24`).
3. `cp backend/.env.example backend/.env` y llena como mínimo:
   - `APP_API_KEY` (la misma que usa el APK) y `ADMIN_PASSWORD` (mínimo 8 caracteres).
   - `GEMINI_MODE=real` y `GEMINI_API_KEY`. (Sin llave: `GEMINI_MODE=mock`, solo para pruebas.)
   - `TELEGRAM_MODE=mock` hasta que tengas el bot; luego `real` con `TELEGRAM_BOT_TOKEN` (de @BotFather).
   - No hace falta tocar `DATABASE_URL`: `docker-compose.yml` la define hacia el contenedor de PostgreSQL.
4. `docker compose up -d --build`
5. Revisa: `curl https://<DOMAIN>/health` debe responder `{"ok":true}`; `docker compose logs -f backend` para ver errores.
6. Panel de evaluación: `https://<DOMAIN>/admin/` (contraseña = `ADMIN_PASSWORD`).
7. Telegram no necesita webhook ni URL pública: el servidor lee los mensajes por *long polling*.

**APK para los participantes:** en `android/local.properties` pon
```properties
avisame.apiBaseUrl=https://<DOMAIN>/
avisame.appApiKey=<el mismo APP_API_KEY del servidor>
```
y compila `./gradlew assembleRelease` (o `assembleDebug`). El APK queda en `android/app/build/outputs/apk/`. La llave va dentro del APK: es suficiente para un prototipo, pero no la reutilices en otros sistemas.

**Respaldo:** los datos están en los volúmenes `pgdata` (evaluación) y `backend/data` (SQLite de Telegram: dispositivos vinculados y envíos). Antes del análisis final: `docker compose exec db pg_dump -U avisame avisame > evaluacion.sql`.

**Actualizar:** `git pull && docker compose up -d --build`.

## Telegram (reemplazó a WhatsApp)
El modo por defecto es simulado (`TELEGRAM_MODE=mock`): el servidor no llama a Telegram, solo imprime los mensajes, y la app "conecta" al instante. Para mandar mensajes reales:

1. En Telegram habla con **@BotFather** → `/newbot` → elige nombre y usuario del bot. Te da un token (`123456789:AA...`).
2. Pégalo en `backend/.env` como `TELEGRAM_BOT_TOKEN=...` (no lo subas a git ni lo pegues en chats) y pon `TELEGRAM_MODE=real`.
3. Verifica: `cd backend && npm run telegram:check` (no manda mensajes; revisa el token, el bot y que no haya un webhook viejo).
4. Reinicia el servidor. En la app: Perfil → Telegram → «Abrir Telegram» → pulsa **Iniciar** en el chat con el bot.

Cada participante hace el paso 4 una vez. El bot solo puede escribirle a quien le dio Iniciar. Para dejar de recibir, el participante escribe `baja`; para marcar un recordatorio como hecho, escribe `listo`.
## Evaluación (app web + PostgreSQL)
La app guarda cada evento de evaluación en Room y lo envía al backend (`POST /evaluation/events`), que lo guarda en PostgreSQL. Si no hay red, los eventos quedan en el teléfono y se envían al abrir la app o al registrar el siguiente evento. El envío es idempotente: reenviar no duplica.

1. En `backend/.env` define `DATABASE_URL` (PostgreSQL) y `ADMIN_PASSWORD` (mínimo 8 caracteres). Con Docker: `POSTGRES_PASSWORD=<clave> docker-compose up -d --build` levanta PostgreSQL y el backend (la tabla `eval_events` se crea sola).
2. Abre `https://<tu-servidor>/admin/` (usuario cualquiera, contraseña = `ADMIN_PASSWORD`). Muestra kappa ponderado (lineal y cuadrático), coincidencia exacta, matriz de confusión IA vs usuario y los últimos recordatorios, con descarga de `avisame_recordatorios.csv` y `avisame_eventos.csv`.
3. Sin `DATABASE_URL` el backend arranca igual, pero rechaza la subida (503) y `/admin` no existe.

`analysis/kappa.py` sigue sirviendo para el análisis: `python analysis/kappa.py --reminders avisame_recordatorios.csv` con el CSV descargado del panel.
