module.exports = async ({ sock, msg, from, reply }) => {
  const quoted = msg.message?.extendedTextMessage?.contextInfo?.quotedMessage;
  if (!quoted?.imageMessage) return reply('Balas pesan gambar dengan perintah .sticker.');
  try {
    const buffer = await sock.downloadMediaMessage({ ...msg, message: quoted });
    await sock.sendMessage(from, { sticker: buffer }, { quoted: msg });
  } catch (e) {
    await reply('Gagal membuat stiker: ' + e.message);
  }
};
