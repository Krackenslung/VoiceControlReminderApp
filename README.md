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

## Evaluación
Se ha implementado una evaluación sin interfaz. 
Las métricas se pueden extraer ejecutando:
```bash
python analysis/kappa.py --reminders avisame_recordatorios.csv
```
Para exportar, se invoca manualmente la clase `CsvExporter` en el código.
