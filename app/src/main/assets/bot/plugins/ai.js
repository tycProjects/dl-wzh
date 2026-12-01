const axios = require('axios');
module.exports = async ({ args, reply, config }) => {
  const q = args.join(' ').trim();
  if (!q) return reply('Format: .ai <pertanyaan>');
  if (!config.aiEndpoint || !config.aiKey) return reply('AI belum disetel. Isi endpoint dan API key di AI Configuration.');
  try {
    const response = await axios.post(config.aiEndpoint.replace(/\/+$/, '') + '/chat/completions', {
      model: config.aiModel,
      messages: [
        { role: 'system', content: 'You are WormBot, a helpful and concise assistant. Follow safety rules.' },
        { role: 'user', content: q }
      ],
      temperature: 0.7
    }, {
      headers: { Authorization: 'Bearer ' + config.aiKey, 'Content-Type': 'application/json' },
      timeout: 60000
    });
    const answer = response.data?.choices?.[0]?.message?.content || 'AI tidak memberikan jawaban.';
    await reply(answer);
  } catch (e) {
    await reply('AI error: ' + (e.response?.status || e.message));
  }
};
