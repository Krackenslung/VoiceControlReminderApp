/** WhatsApp identifies people by digits only: country code + number, without "+", spaces or dashes. */
export const digitsOnly = (phone) => String(phone ?? '').replace(/\D/g, '');

/**
 * Equivalent ids for the same person. Mexico has two forms for mobiles: 52 + 10 digits and
 * 521 + 10 digits. Meta's webhooks and the number the user typed may use different ones, so
 * every lookup must try both.
 */
export function phoneVariants(phone) {
  const d = digitsOnly(phone);
  if (d.length === 12 && d.startsWith('52')) return [d, `521${d.slice(2)}`];
  if (d.length === 13 && d.startsWith('521')) return [d, `52${d.slice(3)}`];
  return d ? [d] : [];
}

/** SQL expression that strips formatting from the stored phone so it can be compared with phoneVariants(). */
export const SQL_PHONE_DIGITS = `REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(phone,'+',''),' ',''),'-',''),'(',''),')','')`;
