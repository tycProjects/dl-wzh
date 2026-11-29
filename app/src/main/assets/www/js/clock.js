'use strict';
/* Jam 24 jam real-time, zona waktu tetap Asia/Jakarta (WIB), tidak terpengaruh zona waktu perangkat. */
const Clock = (() => {
  const TZ = 'Asia/Jakarta';
  const DAYS = ['Minggu', 'Senin', 'Selasa', 'Rabu', 'Kamis', 'Jumat', 'Sabtu'];
  const MONTHS = ['Januari', 'Februari', 'Maret', 'April', 'Mei', 'Juni', 'Juli', 'Agustus', 'September', 'Oktober', 'November', 'Desember'];
  let tf = null, df = null, timer = null;
  try {
    tf = new Intl.DateTimeFormat('en-GB', { timeZone: TZ, hour12: false, hour: '2-digit', minute: '2-digit', second: '2-digit' });
    df = new Intl.DateTimeFormat('id-ID', { timeZone: TZ, weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
  } catch (e) { tf = df = null; }

  function parts(now) {
    if (tf && df) {
      let t = tf.format(now);
      if (t.slice(0, 2) === '24') t = '00' + t.slice(2);
      return { time: t, date: df.format(now) };
    }
    const w = new Date(now.getTime() + 7 * 3600000); // fallback manual UTC+7
    const p = n => String(n).padStart(2, '0');
    return { time: p(w.getUTCHours()) + ':' + p(w.getUTCMinutes()) + ':' + p(w.getUTCSeconds()),
      date: DAYS[w.getUTCDay()] + ', ' + w.getUTCDate() + ' ' + MONTHS[w.getUTCMonth()] + ' ' + w.getUTCFullYear() };
  }
  function paint() {
    const p = parts(new Date());
    document.querySelectorAll('.clk-t').forEach(e => { e.textContent = p.time + ' WIB'; });
    document.querySelectorAll('.clk-d').forEach(e => { e.textContent = p.date; });
  }
  function tick() { paint(); timer = setTimeout(tick, 1000 - (Date.now() % 1000) + 5); }
  function stop() { clearTimeout(timer); timer = null; }
  function start() { stop(); tick(); }
  document.addEventListener('visibilitychange', () => { if (document.hidden) stop(); else start(); });
  window.addEventListener('focus', start);
  return { start, stop, paint, parts };
})();
