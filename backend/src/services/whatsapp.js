export function createWhatsappService(config) {
  if (config.WHATSAPP_MODE === 'mock') {
    return {
      sendVerification: async (phone, code) => {
        console.log(`[WhatsApp Mock] Sending verification to ${phone}: ${code}`);
        return { message_id: `mock_verify_${Date.now()}` };
      },
      sendReminder: async (phone, title, time) => {
        console.log(`[WhatsApp Mock] Sending reminder to ${phone}: ${title} at ${time}`);
        return { message_id: `mock_reminder_${Date.now()}` };
      },
      sendText: async (phone, text) => {
        console.log(`[WhatsApp Mock] Sending text to ${phone}: ${text}`);
        return { message_id: `mock_text_${Date.now()}` };
      }
    };
  }

  // Real WhatsApp Cloud API
  const baseUrl = `https://graph.facebook.com/v19.0/${config.WHATSAPP_PHONE_NUMBER_ID}/messages`;

  const callApi = async (payload) => {
    const res = await fetch(baseUrl, {
      method: 'POST',
      headers: {
        'Authorization': `Bearer ${config.WHATSAPP_TOKEN}`,
        'Content-Type': 'application/json'
      },
      body: JSON.stringify(payload)
    });

    const data = await res.json();
    if (!res.ok) throw new Error(data.error?.message || 'Unknown WhatsApp API error');
    return { message_id: data.messages[0].id };
  };

  return {
    sendVerification: async (phone, code) => {
      return callApi({
        messaging_product: "whatsapp",
        to: phone,
        type: "template",
        template: {
          name: config.WHATSAPP_TEMPLATE_CODE,
          language: { code: config.WHATSAPP_TEMPLATE_LANG },
          components: [
            {
              type: "body",
              parameters: [{ type: "text", text: code }]
            },
            {
              type: "button",
              sub_type: "url",
              index: "0",
              parameters: [{ type: "text", text: code }]
            }
          ]
        }
      });
    },

    sendReminder: async (phone, title, time) => {
      return callApi({
        messaging_product: "whatsapp",
        to: phone,
        type: "template",
        template: {
          name: config.WHATSAPP_TEMPLATE_REMINDER,
          language: { code: config.WHATSAPP_TEMPLATE_LANG },
          components: [
            {
              type: "body",
              parameters: [
                { type: "text", text: title },
                { type: "text", text: time }
              ]
            }
          ]
        }
      });
    },

    sendText: async (phone, text) => {
      return callApi({
        messaging_product: "whatsapp",
        to: phone,
        type: "text",
        text: { body: text }
      });
    }
  };
}
