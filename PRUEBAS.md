# Pruebas Manuales (Criterios de Aceptación)

1. **Fecha y Hora:** Si digo la fecha y la hora (ej: "Recuérdame llamar al dentista mañana a las 3"), el recordatorio se guarda con la fecha y hora correctas en la zona America/Tijuana.
2. **Alarma Crítica:** Si el recordatorio es CRÍTICO, la alarma suena con el teléfono bloqueado y la pantalla apagada.
3. **Nivel:** Si cambio la configuración de un nivel en 06, los recordatorios nuevos usan la configuración nueva y los que ya existen no cambian.
4. **Importancia:** Si cambio el nivel en 07, los canales de 03 se actualizan y se registra el evento `level_changed`.
5. **Reinicio:** Al reiniciar el teléfono, los avisos pendientes siguen programados correctamente (`BootReceiver`).
6. **Hecho:** Al marcar como hecho (en la app, en la notificación, en la alarma o por Telegram), se cancelan los avisos que faltan.
7. **Eventos de Evaluación:** Los eventos de evaluación quedan registrados (`reminder_created` con `aiSeverity` y `finalSeverity`). 
8. **Sin red:** Sin red, la app no se cae y deja crear el recordatorio a mano usando el formulario manual.
9. **Modo Simulado Telegram:** El backend en modo simulado (`TELEGRAM_MODE=mock`) deja probar todo el flujo de Telegram: Perfil → Telegram → «Abrir Telegram» y la app queda "Conectada" sola, sin bot ni token.
