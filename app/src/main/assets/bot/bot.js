const baileys = require('@whiskeysockets/baileys');
const makeWASocket = baileys.default;
const {
  useMultiFileAuthState, DisconnectReason, fetchLatestBaileysVersion,
  makeCacheableSignalKeyStore
} = baileys;
const pino = require('pino');
const fs = require('fs');
const path = require('path');

const AUTH_DIR = path.join(__dirname, 'auth');
const PLUGIN_DIR = path.join(__dirname, 'plugins');
const CONFIG_PATH = path.join(__dirname, 'config.json');
const log = (...a) => console.log('[WormBot]', ...a);
let sock = null, stopping = false, connecting = false;
let reconnectTimer = null;
const lastCommandAt = new Map();
const lastGroupAt = new Map();

function config() { return JSON.parse(fs.readFileSync(CONFIG_PATH, 'utf8')); }
function listPlugins() {
  return fs.existsSync(PLUGIN_DIR)
    ? fs.readdirSync(PLUGIN_DIR).filter(x => x.endsWith('.js')).map(x => x.slice(0, -3))
    : [];
}
function menuText() {
  const c = config();
  return `*${c.botName}*\n\n${c.prefix}menu\n${c.prefix}ping\n${c.prefix}alive\n${c.prefix}owner\n${c.prefix}ai <pertanyaan>\n${c.prefix}sticker (balas gambar)\n\nPlugin aktif: ${listPlugins().join(', ') || 'tidak ada'}`;
}
function getText(m) {
  const x = m.message || {};
  return x.conversation || x.extendedTextMessage?.text ||
    x.imageMessage?.caption || x.videoMessage?.caption || '';
}

async function startBot(phone) {
  if (stopping || connecting) return;
  connecting = true;
  try {
    const { state, saveCreds } = await useMultiFileAuthState(AUTH_DIR);
    const { version } = await fetchLatestBaileysVersion();
    sock = makeWASocket({
      version,
      auth: { creds: state.creds, keys: makeCacheableSignalKeyStore(state.keys, pino({ level: 'silent' })) },
      printQRInTerminal: false,
      logger: pino({ level: 'silent' }),
      browser: ['WormBot V2 Ultra', 'Chrome', '2.0.0'],
      markOnlineOnConnect: false,
      syncFullHistory: false
    });
    sock.ev.on('creds.update', saveCreds);
    sock.ev.on('connection.update', async update => {
      const { connection, lastDisconnect } = update;
      if (connection === 'open') {
        connecting = false;
        console.log('Connected!');
      }
      if (connection === 'close') {
        connecting = false;
        const statusCode = lastDisconnect?.error?.output?.statusCode;
        console.log('CONNECTION_CLOSED:' + statusCode);
        const loggedOut = statusCode === DisconnectReason.loggedOut;
        if (!stopping && !loggedOut && config().autoReconnect) {
          clearTimeout(reconnectTimer);
          reconnectTimer = setTimeout(() => startBot(phone), config().reconnectDelayMs || 5000);
        }
      }
    });
    if (phone && !state.creds.registered) {
      try {
        const code = await sock.requestPairingCode(phone);
        console.log('PAIRING_CODE:' + code);
      } catch (e) { console.log('PAIRING_ERROR:' + (e.message || e)); }
    }
    sock.ev.on('messages.upsert', async ({ messages, type }) => {
      if (type !== 'notify') return;
      for (const msg of messages) {
        try { await handleMessage(msg); }
        catch (e) { log('message handler error:', e.message); }
      }
    });
    log('Ready. Plugins:', listPlugins().join(', '));
  } catch (e) {
    connecting = false;
    log('start error:', e.stack || e.message);
    if (!stopping && config().autoReconnect) {
      clearTimeout(reconnectTimer);
      reconnectTimer = setTimeout(() => startBot(phone), config().reconnectDelayMs || 5000);
    }
  }
}

async function handleMessage(msg) {
  if (!msg.message || msg.key.fromMe) return;
  const body = getText(msg).trim();
  if (!body) return;
  const c = config(), prefix = c.prefix || '.';
  if (!body.startsWith(prefix)) return;
  const from = msg.key.remoteJid;
  const sender = msg.key.participant || from;
  const isGroup = from.endsWith('@g.us');
  const now = Date.now();
  const key = `${from}:${sender}`;
  if (now - (lastCommandAt.get(key) || 0) < (c.commandCooldownMs || 1500)) return;
  if (isGroup && now - (lastGroupAt.get(from) || 0) < (c.groupCooldownMs || 2500)) return;
  lastCommandAt.set(key, now);
  if (isGroup) lastGroupAt.set(from, now);

  const args = body.slice(prefix.length).trim().split(/\s+/);
  const cmd = (args.shift() || '').toLowerCase();
  const reply = text => sock.sendMessage(from, { text: String(text).slice(0, 3500) }, { quoted: msg });

  if (cmd === 'ping') return reply('Pong! ' + new Date().toISOString());
  if (cmd === 'menu') return reply(menuText());
  if (cmd === 'alive') return reply('WormBot aktif di perangkat.');
  if (cmd === 'owner') return reply('WormBot V2 Ultra — instance pribadi.');
  const pluginPath = path.join(PLUGIN_DIR, cmd + '.js');
  if (!fs.existsSync(pluginPath)) return;
  try {
    const plugin = require(pluginPath);
    await plugin({ sock, msg, from, sender, isGroup, args, body, reply, config: c, prefix });
  } catch (e) { log('plugin error:', e.message); await reply('Plugin gagal: ' + e.message); }
}

const phone = process.argv[2] || '';
process.on('SIGTERM', () => { stopping = true; clearTimeout(reconnectTimer); try { sock?.end(undefined); } catch (_) {} });
process.on('SIGINT', () => { stopping = true; clearTimeout(reconnectTimer); try { sock?.end(undefined); } catch (_) {} });
startBot(phone);
