# Conectar WhatsApp real con Meta

El backend ya sabe hablar con la WhatsApp Cloud API. Lo que falta son cosas que solo se pueden crear en tu cuenta de Meta. Esta guía te dice cuáles y dónde va cada dato. Los nombres de los menús de Meta cambian con frecuencia; si algo no coincide, busca el equivalente.

Cuando termines, corre `npm run meta:check` (en `backend/`). Revisa tus llaves y tus plantillas contra Meta sin mandar ningún mensaje.

## 1. Crear la app
1. Entra a <https://developers.facebook.com/apps> y crea una app de tipo **Business** (necesitas un portafolio comercial de Meta; se puede crear en el momento).
2. Agrega el producto **WhatsApp**.
3. En **WhatsApp → API Setup (Configuración de la API)** Meta te da un **número de prueba** gratuito. Anota:
   - **Phone number ID** → `WHATSAPP_PHONE_NUMBER_ID`
   - **WhatsApp Business Account ID** → `WHATSAPP_WABA_ID`
4. En esa misma pantalla, en "To" agrega los **teléfonos de los participantes** (hasta 5 con el número de prueba). Cada uno recibe un código de Meta para confirmarlo. Los números que no estén aquí no reciben nada.

## 2. Token permanente
El token que aparece en API Setup **expira en 24 horas**. Para las pruebas con participantes necesitas uno permanente:
1. **Business Settings → Users → System users** → crea un usuario del sistema (rol Admin).
2. Asígnale tu app y tu cuenta de WhatsApp con control total.
3. **Generate new token**, elige tu app, marca los permisos `whatsapp_business_messaging` y `whatsapp_business_management`, y copia el token → `WHATSAPP_TOKEN`.

## 3. App Secret
**App settings → Basic → App secret** → `WHATSAPP_APP_SECRET`. Con él el backend comprueba la firma `X-Hub-Signature-256` de cada mensaje que Meta le manda.

## 4. Plantillas (la aprobación tarda: hazlo primero)
En **WhatsApp Manager → Message templates → Create template**. Idioma **Spanish (Mexico) / `es_MX`** en las dos:

| Nombre | Categoría | Contenido |
|---|---|---|
| `recordatorio_avisame` | **Utility** | `Recordatorio: {{1}} a las {{2}}.` (da ejemplos: `Pagar la renta` y `9:00 a. m.`) |
| `codigo_avisame` | **Authentication** | El texto lo fija Meta; agrega el botón **Copy code**. El código es el único parámetro. |

Los nombres deben ser exactamente esos (o cambia `WHATSAPP_TEMPLATE_REMINDER` y `WHATSAPP_TEMPLATE_CODE`). Meta puede tardar de minutos a horas, y puede rechazar o recategorizar una plantilla Utility; `npm run meta:check` te dice el estado.

## 5. Webhook (para "listo" y "BAJA")
En **WhatsApp → Configuration → Webhook**:
- **Callback URL:** `https://<tu-dominio>/webhook`
- **Verify token:** el valor que pongas en `WHATSAPP_VERIFY_TOKEN` (inventa uno largo)
- Después de verificarlo, suscríbete al campo **`messages`**.

El backend tiene que estar encendido y accesible por internet en el momento de guardar, porque Meta hace una petición de verificación.

> **Importante: la URL tiene que ser estable.** El túnel rápido de `cloudflared` cambia de URL cada vez que se reinicia, y con eso Meta deja de encontrar tu webhook. Para que el "listo" y el "BAJA" funcionen durante las pruebas necesitas una URL fija: una VM con dominio (ver el README, sección Despliegue), un túnel con nombre de Cloudflare sobre un dominio tuyo, u otro servicio de túnel con dominio fijo (revisa si tu plan lo incluye). Sin URL fija, los mensajes salientes y la verificación del número funcionan igual; solo se rompe lo que el usuario contesta.

## 6. Pegar todo en `backend/.env`
```
WHATSAPP_MODE=real
WHATSAPP_TOKEN=...
WHATSAPP_PHONE_NUMBER_ID=...
WHATSAPP_WABA_ID=...
WHATSAPP_APP_SECRET=...
WHATSAPP_VERIFY_TOKEN=...
WHATSAPP_API_VERSION=v26.0
```
Reinicia el backend y corre `npm run meta:check`: no debe quedar ninguna **FALLA**.

## 7. Probar de punta a punta
1. En la app: Perfil → WhatsApp → escribe el número de un teléfono que registraste en el paso 1. Debe llegar el código por WhatsApp (en modo real ya no vale `123456`).
2. Crea un recordatorio de importancia **Alta** o **Crítica** para dentro de unos minutos: manda mensajes de WhatsApp según la configuración del nivel.
3. Contesta **listo**: debe marcarlo como hecho y responderte "¡Listo! Lo marqué como hecho." Contesta **BAJA** para dejar de recibir.

## Cosas que conviene saber
- **Teléfonos de México.** Las fuentes que consulté se contradicen sobre si Meta espera `52` + 10 dígitos o `521` + 10 dígitos al enviar. Los webhooks de Meta suelen traer `521…`. El backend ya acepta las dos formas al **recibir** (si el usuario guardó `+52…` y Meta reporta `521…`, lo reconoce). Al **enviar** usa exactamente lo que el usuario escribió, solo sin `+` ni espacios. Si un mensaje a un número mexicano falla, prueba conectándolo escribiendo el número con la otra forma. Esto no lo pude comprobar sin una cuenta real.
- **Errores de Meta.** El backend conserva el código de error en el registro. `131030` = el destinatario no está en la lista de permitidos (paso 1.4); `190` = el token expiró (paso 2); `132001` = la plantilla no existe o no está aprobada en ese idioma.
- **Ventana de 24 horas.** Los mensajes fuera de plantilla (como "¡Listo!…") solo se pueden mandar dentro de las 24 horas siguientes a que el usuario te escribió. Los recordatorios y el código usan plantillas, así que no dependen de eso.
- **Costos.** Meta cobra por conversación/mensaje de plantilla según el país y la categoría; revisa su tabla de precios vigente antes de la prueba con participantes.
- **Versión de la API.** Se configura con `WHATSAPP_API_VERSION` (por defecto `v26.0`, vigente desde julio de 2026). La anterior `v19.0` ya fue retirada.
