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
