# Prompt para Gemini (Android Studio)

Pega esto en el chat/agente de Gemini en Android Studio:

---

Lee `CLAUDE.md` en la raíz del proyecto: es la especificación completa de la app "Avisame" y manda sobre cualquier otra cosa. También lee `DECISIONES.md`.

Estado: las Fases 1 a 6 ya están hechas y con commit (Android: tema, pantallas, Room/DataStore, voz; backend: `/health` y `/parse` con Gemini y modo simulado). `AlertPlanner.kt` existe pero está sin revisar ni commitear.

Termina el proyecto siguiendo las Fases 7 a 14 de `CLAUDE.md`, en orden:
7. Conectar app ↔ `/parse` (Retrofit), validaciones, datos faltantes y formulario manual.
8. Revisar `AlertPlanner` y sus pruebas unitarias (4 niveles, avisos pasados, horario silencioso).
9. Notificaciones, alarma (pantalla 11), acciones, `BootReceiver`, permisos (pantalla 00).
10. Configuración de niveles (06) y cambio de nivel (07) con lógica real.
11. Google Calendar (`CalendarContract`).
12. Backend de WhatsApp (verificación, envíos, webhook, modo simulado) + pantallas 08/09.
13. Evaluación sin interfaz: revisar eventos, `CsvExporter` sin UI, `analysis/kappa.py`.
14. Dockerfile, `docker-compose.yml`, `PRUEBAS.md` y README.

Reglas:
- Al terminar cada fase: compila, corre las pruebas (`./gradlew test` y `npm test` en `backend/`), haz commit en inglés y sigue.
- No agregues pantallas, botones ni switches de evaluación (decisión de Jesus, ver CLAUDE.md).
- Textos de la UI en español (México); código y commits en inglés.
- Las llaves van solo en `backend/.env`. Nunca las pongas en el código, en el APK ni en git. No leas ni imprimas el contenido de `.env`.
- Decisiones menores: elige lo más simple y anótalas en `DECISIONES.md`. Si algo requiere una cuenta o una acción de Jesus, detente y pregunta.
- Prioridad: que funcione y que registre datos de evaluación, por encima del pulido visual. Fecha límite: 16 de diciembre de 2026.
- Si Gemini API responde 503 al probar `/parse`, es saturación temporal: usa `GEMINI_MODE=mock` para desarrollar.
- No hagas `git add` de `build/`, `.gradle/` ni de los `.hprof`.
