# Avisame

App de Android de recordatorios por voz. El usuario dicta lo que quiere recordar, y Gemini saca la tarea, fecha, hora e importancia. La app avisa con notificaciones, alarma, calendario o WhatsApp según la importancia.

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
4. Para despliegue con Docker:
   ```bash
   docker-compose up -d --build
   ```

### App Android
1. Abre el proyecto en Android Studio.
2. Sincroniza Gradle.
3. Asegúrate de que el archivo `android/local.properties` tenga la URL correcta si corres en dispositivo físico:
   ```properties
   avisame.apiBaseUrl=http://<IP-DE-TU-PC>:3000/
   ```
4. Compila y ejecuta la aplicación en el dispositivo/emulador.

## Evaluación (app web + PostgreSQL)
La app guarda cada evento de evaluación en Room y lo envía al backend (`POST /evaluation/events`), que lo guarda en PostgreSQL. Si no hay red, los eventos quedan en el teléfono y se envían al abrir la app o al registrar el siguiente evento. El envío es idempotente: reenviar no duplica.

1. En `backend/.env` define `DATABASE_URL` (PostgreSQL) y `ADMIN_PASSWORD` (mínimo 8 caracteres). Con Docker: `POSTGRES_PASSWORD=<clave> docker-compose up -d --build` levanta PostgreSQL y el backend (la tabla `eval_events` se crea sola).
2. Abre `https://<tu-servidor>/admin/` (usuario cualquiera, contraseña = `ADMIN_PASSWORD`). Muestra kappa ponderado (lineal y cuadrático), coincidencia exacta, matriz de confusión IA vs usuario y los últimos recordatorios, con descarga de `avisame_recordatorios.csv` y `avisame_eventos.csv`.
3. Sin `DATABASE_URL` el backend arranca igual, pero rechaza la subida (503) y `/admin` no existe.

`analysis/kappa.py` sigue sirviendo para el análisis: `python analysis/kappa.py --reminders avisame_recordatorios.csv` con el CSV descargado del panel.
