/**
 * Checks the WhatsApp setup against Meta's API and reports what is missing, without sending any message.
 * Returns a list of { status: 'ok' | 'warn' | 'fail', label, detail }. Never includes secrets.
 */
export async function checkMeta(config, { fetchImpl = fetch } = {}) {
  const out = [];
  const add = (status, label, detail = '') => out.push({ status, label, detail });
  const base = `https://graph.facebook.com/${config.WHATSAPP_API_VERSION}`;

  if (config.WHATSAPP_MODE !== 'real') add('warn', 'WHATSAPP_MODE', 'Esta en "mock": no se mandan mensajes reales. Cambialo a "real" cuando todo lo de abajo este en OK.');
  else add('ok', 'WHATSAPP_MODE', 'real');

  const required = ['WHATSAPP_TOKEN', 'WHATSAPP_PHONE_NUMBER_ID', 'WHATSAPP_APP_SECRET', 'WHATSAPP_VERIFY_TOKEN'];
  const missing = required.filter((k) => !config[k]);
  for (const k of required) add(config[k] ? 'ok' : 'fail', k, config[k] ? 'definida' : 'vacia');
  add('ok', 'WHATSAPP_API_VERSION', config.WHATSAPP_API_VERSION);

  const get = async (path) => {
    try {
      const res = await fetchImpl(`${base}${path}`, { headers: { Authorization: `Bearer ${config.WHATSAPP_TOKEN}` } });
      const body = await res.json().catch(() => ({}));
      return { ok: res.ok, body };
    } catch (err) {
      return { ok: false, body: { error: { message: `sin conexion con Meta (${err.message})` } } };
    }
  };
  const why = (body) => {
    const e = body?.error ?? {};
    const hint = e.code === 190 ? ' El token expiro o es invalido: los tokens temporales duran 24 h; usa uno permanente (usuario del sistema).' : '';
    return `${e.message ?? 'error desconocido'}${e.code ? ` (code ${e.code})` : ''}.${hint}`;
  };

  if (config.WHATSAPP_TOKEN && config.WHATSAPP_PHONE_NUMBER_ID) {
    const r = await get(`/${config.WHATSAPP_PHONE_NUMBER_ID}?fields=display_phone_number,verified_name,quality_rating,code_verification_status`);
    if (r.ok) {
      add('ok', 'Numero de WhatsApp', `${r.body.display_phone_number} · ${r.body.verified_name ?? 'sin nombre verificado'} · calidad ${r.body.quality_rating ?? 'n/d'}`);
    } else add('fail', 'Numero de WhatsApp', why(r.body));
  } else if (missing.length) add('warn', 'Conexion con Meta', 'No se probo: faltan llaves.');

  if (!config.WHATSAPP_WABA_ID) {
    add('warn', 'Plantillas', 'No se pudo revisar: define WHATSAPP_WABA_ID (ID de la cuenta de WhatsApp Business) para ver si estan aprobadas.');
  } else if (config.WHATSAPP_TOKEN) {
    const r = await get(`/${config.WHATSAPP_WABA_ID}/message_templates?fields=name,status,language,category&limit=100`);
    if (!r.ok) add('fail', 'Plantillas', why(r.body));
    else {
      const wanted = [
        [config.WHATSAPP_TEMPLATE_REMINDER, 'UTILITY'],
        [config.WHATSAPP_TEMPLATE_CODE, 'AUTHENTICATION'],
      ];
      for (const [name, category] of wanted) {
        const found = (r.body.data ?? []).filter((t) => t.name === name);
        const inLang = found.find((t) => t.language === config.WHATSAPP_TEMPLATE_LANG);
        if (!found.length) add('fail', `Plantilla ${name}`, `No existe. Crea una de categoria ${category} en ${config.WHATSAPP_TEMPLATE_LANG}.`);
        else if (!inLang) add('fail', `Plantilla ${name}`, `Existe en ${found.map((t) => t.language).join(', ')}, pero no en ${config.WHATSAPP_TEMPLATE_LANG}.`);
        else if (inLang.status !== 'APPROVED') add(inLang.status === 'PENDING' ? 'warn' : 'fail', `Plantilla ${name}`, `Estado ${inLang.status}: hasta que sea APPROVED no se puede enviar.`);
        else if (inLang.category !== category) add('warn', `Plantilla ${name}`, `Aprobada, pero su categoria es ${inLang.category} (se esperaba ${category}).`);
        else add('ok', `Plantilla ${name}`, `APPROVED · ${inLang.category} · ${inLang.language}`);
      }
    }
  }
  return out;
}
