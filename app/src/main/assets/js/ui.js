'use strict';
const $ = s => document.querySelector(s);
const esc = s => String(s ?? '').replace(/[&<>"']/g, c => `&#${c.charCodeAt(0)};`);
const money = c => new Intl.NumberFormat('pt-BR', { style: 'currency', currency: S.settings.currency }).format(c / 100);
const val = c => `<span class="v">${S.settings.hide ? '••••' : money(c)}</span>`;
const fmtDate = s => s.split('-').reverse().join('/');
const monthName = (ym, opt = { month: 'long', year: 'numeric' }) => toDate(ym + '-01').toLocaleDateString('pt-BR', opt);

const ICONS = {
  home: 'M3 11l9-8 9 8M5 10v10h5v-6h4v6h5V10',
  wallet: 'M3 7a2 2 0 012-2h13v4M3 7v11a2 2 0 002 2h15V9H5a2 2 0 01-2-2zM16 14.5h.01',
  calendar: 'M4 6h16v15H4zM4 10h16M8 3v5M16 3v5',
  chart: 'M4 20V10M10 20V4M16 20v-7M22 20H2',
  user: 'M12 12a4 4 0 100-8 4 4 0 000 8zM4 21c0-4 4-6 8-6s8 2 8 6',
  plus: 'M12 5v14M5 12h14', minus: 'M5 12h14',
  food: 'M6 3v7a3 3 0 006 0V3M9 3v18M18 3c-2 2-3 5-3 8h3v10',
  car: 'M4 16v-4l2-5h12l2 5v4zM4 12h16M7 16v3M17 16v3',
  bulb: 'M9 18h6M10 21h4M12 3a6 6 0 00-3.500 11c.7.6.5 1.3.5 1.500h6c0-.2-.2-.9.500-1.500A6 6 0 0012 3z',
  game: 'M7 8h10a5 5 0 015 5v2a3 3 0 01-5.500 1.700L15 15H9l-1.500 1.700A3 3 0 012 15v-2a5 5 0 015-5zM7 10.500v3M5.500 12h3M16 12h.01',
  bag: 'M5 8h14l-1 13H6zM9 10V6a3 3 0 016 0v4',
  phone: 'M7 2h10v20H7zM11 18h2',
  health: 'M12 21S3 15.500 3 8.500A4.500 4.500 0 0112 6a4.500 4.500 0 019 2.500C21 15.500 12 21 12 21zM12 9v6M9 12h6',
  book: 'M12 6C9 4 5 4 3 5v14c2-1 6-1 9 1 3-2 7-2 9-1V5c-2-1-6-1-9 1zM12 6v14',
  piggy: 'M5 11a7 6 0 0112-3l3-1v4l1 1v4h-3l-2 2v2h-3v-2h-3v2H7v-3a6 6 0 01-2-6zM15.500 12h.01',
  target: 'M12 21a9 9 0 100-18 9 9 0 000 18zM12 16a4 4 0 100-8 4 4 0 000 8zM12 12h.01',
  dots: 'M5 12h.01M12 12h.01M19 12h.01',
  star: 'M12 3l2.700 5.600 6.100.9-4.400 4.300 1 6.100L12 17l-5.400 2.900 1-6.100L3.200 9.500l6.100-.9z',
  gift: 'M4 11h16v10H4zM3 7h18v4H3zM12 7v14M12 7C9 7 7 6 7 4.500S10 2 12 7c2-5 5-4 5-2.500S15 7 12 7z',
  plane: 'M3 13l18-9-6 17-3-7zM12 14l9-10',
  paw: 'M8 11h.01M16 11h.01M10 6h.01M14 6h.01M8 18c0-3 2-4 4-4s4 1 4 4-8 3-8 0z',
  swap: 'M7 4L3 8l4 4M3 8h14M17 12l4 4-4 4M21 16H7',
  up: 'M12 19V5M6 11l6-6 6 6', down: 'M12 5v14M6 13l6 6 6-6',
  grid: 'M4 4h6v6H4zM14 4h6v6h-6zM4 14h6v6H4zM14 14h6v6h-6z',
  list: 'M8 6h13M8 12h13M8 18h13M3.500 6h.01M3.500 12h.01M3.500 18h.01',
  spark: 'M12 3l2 7 7 2-7 2-2 7-2-7-7-2 7-2z',
  alert: 'M12 3L2 21h20zM12 9v5M12 17.500h.01',
  back: 'M15 5l-7 7 7 7', next: 'M9 5l7 7-7 7', close: 'M6 6l12 12M18 6L6 18',
  edit: 'M4 20h4L20 8l-4-4L4 16zM13 7l4 4', trash: 'M4 7h16M9 7V4h6v3M6 7l1 14h10l1-14M10 11v6M14 11v6',
  eye: 'M2 12s4-7 10-7 10 7 10 7-4 7-10 7S2 12 2 12zM12 15a3 3 0 100-6 3 3 0 000 6z',
  check: 'M4 12l5 5L20 6', lock: 'M5 11h14v10H5zM8 11V7a4 4 0 018 0v4',
  bell: 'M6 17v-6a6 6 0 0112 0v6l2 2H4zM10 22h4', file: 'M6 3h8l5 5v13H6zM14 3v5h5M9 13h7M9 17h7',
  cloud: 'M12 3v12M7 10l5 5 5-5M4 17v4h16v-4', upload: 'M12 15V3M7 8l5-5 5 5M4 17v4h16v-4',
  moon: 'M20 14A8 8 0 0110 4a8 8 0 1010 10z', coin: 'M12 21a9 9 0 100-18 9 9 0 000 18zM12 7v10M15 9c-1-1.500-6-1.500-6 1s6 1.500 6 4-5 2.500-6 1'
};
const icon = (n, cls = '') => `<svg class="i ${cls}" viewBox="0 0 24 24"><path d="${ICONS[n] || ICONS.dots}"/></svg>`;
const badge = (n, color = '#2878F0') => `<span class="badge" style="--c:${color}">${icon(n)}</span>`;

const btn = (label, a, ic, cls = '', id = '') => `<button class="btn ${cls}" data-a="${a}" data-id="${id}">${ic ? icon(ic) : ''}${label}</button>`;
const iconBtn = (ic, a, id = '', label = '') => `<button class="ib" data-a="${a}" data-id="${id}" aria-label="${label || a}">${icon(ic)}</button>`;
const section = (title, body, action = '') => `<section><header><h2>${title}</h2>${action}</header>${body}</section>`;
const link = (label, a, id = '') => `<button class="link" data-a="${a}" data-id="${id}">${label}</button>`;
const empty = (ic, text, action = '') => `<div class="card empty">${badge(ic)}<p>${text}</p>${action}</div>`;
const bar = (v, max, color) => `<div class="bar ${v > max ? 'over' : ''}"><i style="width:${max ? Math.min(100, Math.max(0, v / max * 100)) : v ? 100 : 0}%;${color ? 'background:' + color : ''}"></i></div>`;
const row = ({ ic, color, title, sub, right = '', a = '', id = '', extra = '' }) =>
  `<div class="row" ${a ? `data-a="${a}" data-id="${id}" role="button" tabindex="0"` : ''}>${badge(ic, color)}<div class="grow"><b>${esc(title)}</b>${sub ? `<small>${esc(sub)}</small>` : ''}${extra}</div><div class="right">${right}</div></div>`;
const chips = (opts, current, a) => `<div class="chips">${opts.map(([k, l]) => `<button class="${k === current ? 'on' : ''}" data-a="${a}" data-id="${k}">${l}</button>`).join('')}</div>`;

/* Gráficos SVG */
function donut(items, center, sub) {
  const t = sum(items, i => i.value);
  let off = 25;
  const arcs = items.filter(i => i.value > 0).map(i => {
    const p = i.value / t * 100, a = `<circle r="15.915" cx="21" cy="21" stroke="${i.color}" stroke-dasharray="${Math.max(p - (items.length > 1 ? .6 : 0), .3)} ${100 - Math.max(p - .6, .3)}" stroke-dashoffset="${off}"/>`;
    off -= p; return a;
  }).join('');
  return `<div class="donut"><svg viewBox="0 0 42 42"><circle class="track" r="15.915" cx="21" cy="21"/>${arcs}</svg><div><b>${center}</b><small>${sub}</small></div></div>`;
}
const legend = items => `<ul class="legend">${items.map(i => `<li><i style="background:${i.color}"></i><span>${esc(i.label)}</span>${val(i.value)}<em>${i.pct}%</em></li>`).join('')}</ul>`;
const short = c => S.settings.hide ? '••' : new Intl.NumberFormat('pt-BR', { notation: 'compact', maximumFractionDigits: 1 }).format(c / 100);
function axis(min, max, W, H) {
  return [0, .5, 1].map(f => { const y = H - 20 - f * (H - 34); return `<line x1="38" x2="${W}" y1="${y}" y2="${y}"/><text x="0" y="${y + 3}">${short(min + (max - min) * f)}</text>`; }).join('');
}
function barChart(labels, series) {
  const W = 340, H = 170, max = Math.max(1, ...series.flatMap(s => s.values)), step = (W - 42) / labels.length;
  const w = Math.min(14, step * .75 / series.length);
  const bars = labels.map((l, i) => {
    const x = 42 + i * step + (step - w * series.length) / 2;
    return series.map((s, j) => { const h = s.values[i] / max * (H - 34); return `<rect x="${x + j * w}" y="${H - 20 - h}" width="${w - 1.5}" height="${h}" rx="${Math.min(3, w / 3)}" fill="${s.color}"><title>${s.name}: ${money(s.values[i])}</title></rect>`; }).join('') +
      (labels.length <= 12 || i % 5 === 0 ? `<text class="m" x="${42 + i * step + step / 2}" y="${H - 5}">${l}</text>` : '');
  }).join('');
  return `<svg class="chart" viewBox="0 0 ${W} ${H}">${axis(0, max, W, H)}${bars}</svg><div class="keys">${series.map(s => `<span><i style="background:${s.color}"></i>${s.name}</span>`).join('')}</div>`;
}
function lineChart(labels, values) {
  const W = 340, H = 160, min = Math.min(0, ...values), max = Math.max(min + 1, ...values);
  const step = (W - 50) / Math.max(1, values.length - 1);
  const pts = values.map((v, i) => [44 + i * step, H - 20 - (v - min) / (max - min) * (H - 34)]);
  const d = pts.map((p, i) => (i ? 'L' : 'M') + p.map(n => n.toFixed(1)).join(' ')).join('');
  const every = labels.length <= 12 ? 1 : 5;
  return `<svg class="chart" viewBox="0 0 ${W} ${H}"><defs><linearGradient id="g" x1="0" y1="0" x2="0" y2="1"><stop stop-color="#2878F0" stop-opacity=".35"/><stop offset="1" stop-color="#2878F0" stop-opacity="0"/></linearGradient></defs>${axis(min, max, W, H)}
  <path d="${d}L${pts.at(-1)[0]} ${H - 20}L${pts[0][0]} ${H - 20}Z" fill="url(#g)"/><path class="l" d="${d}"/>
  <circle cx="${pts.at(-1)[0]}" cy="${pts.at(-1)[1]}" r="4" fill="#8CBBFF"/>${labels.map((l, i) => i % every ? '' : `<text class="m" x="${pts[i][0]}" y="${H - 5}">${l}</text>`).join('')}</svg>`;
}

/* Folhas, formulários e avisos */
let toastTimer;
function toast(msg) {
  const t = $('#toast'); t.textContent = msg; t.className = 'on';
  clearTimeout(toastTimer); toastTimer = setTimeout(() => t.className = '', 2600);
}
function sheet(title, body, full) {
  $('#sheet').innerHTML = `<div class="veil" data-a="close"></div><div class="panel ${full ? 'full' : ''}" role="dialog"><header><h2>${esc(title)}</h2>${iconBtn('close', 'close', '', 'Fechar')}</header>${body}</div>`;
  $('#sheet').className = 'on';
}
const closeSheet = () => { $('#sheet').className = ''; $('#sheet').innerHTML = ''; };
let onConfirm;
function ask(title, text, fn, label = 'Confirmar') {
  onConfirm = fn;
  sheet(title, `<p class="muted">${esc(text)}</p><div class="two">${btn('Cancelar', 'close', '', 'ghost')}${btn(label, 'confirm', '', 'primary')}</div>`);
}
const maskMoney = digits => (Number(digits) / 100).toLocaleString('pt-BR', { minimumFractionDigits: 2 });
const toCents = s => Number(String(s).replace(/\D/g, '') || 0);
const moneyInput = (name, v, extra = '') => `<input name="${name}" class="money" inputmode="numeric" autocomplete="off" placeholder="0,00" value="${v ? maskMoney(v) : ''}" ${extra}>`;

function field(f) {
  const v = f.value ?? '';
  const opts = () => f.options.map(([k, l]) => `<option value="${esc(k)}" ${k == v ? 'selected' : ''}>${esc(l)}</option>`).join('');
  let input;
  if (f.type === 'money') input = moneyInput(f.name, v);
  else if (f.type === 'select') input = `<select name="${f.name}">${opts()}</select>`;
  else if (f.type === 'textarea') input = `<textarea name="${f.name}" rows="2" maxlength="300">${esc(v)}</textarea>`;
  else if (f.type === 'pick') return `<fieldset><legend>${f.label}</legend><div class="pick">${f.options.map(([k, l]) => `<label><input type="radio" name="${f.name}" value="${k}" ${k === v ? 'checked' : ''}><span ${f.color ? `style="--c:${k}"` : ''}>${l}</span></label>`).join('')}</div></fieldset>`;
  else input = `<input name="${f.name}" type="${f.type || 'text'}" value="${esc(v)}" maxlength="60" ${f.max ? `max="${f.max}"` : ''} ${f.mode ? `inputmode="${f.mode}"` : ''} placeholder="${f.hint || ''}">`;
  return `<label class="field"><span>${f.label}</span>${input}</label>`;
}
let submitForm, formFields;
function form(title, fields, submit, label = 'Salvar', extra = '') {
  formFields = fields; submitForm = submit;
  sheet(title, `<form novalidate>${fields.map(field).join('')}<p class="error" role="alert"></p><button class="btn primary" type="submit">${label}</button>${extra}</form>`);
}
document.addEventListener('submit', e => {
  e.preventDefault();
  const data = Object.fromEntries(new FormData(e.target));
  let error = '';
  for (const f of formFields) {
    if (f.type === 'money') data[f.name] = toCents(data[f.name]);
    else data[f.name] = String(data[f.name] ?? '').trim();
    if (f.req && !data[f.name]) { error = f.type === 'money' ? `Informe um valor maior que zero em "${f.label}".` : `Preencha "${f.label}".`; break; }
    if (f.type === 'money' && data[f.name] > 1e13) { error = 'Valor alto demais.'; break; }
    if (f.type === 'date' && f.max && data[f.name] > f.max) { error = 'A data não pode ser futura. Use o Planejamento para programar.'; break; }
  }
  error = error || submitForm(data) || '';
  const box = e.target.querySelector('.error');
  if (box) box.textContent = error;
});
document.addEventListener('input', e => {
  if (!e.target.classList.contains('money')) return;
  const digits = e.target.value.replace(/\D/g, '').slice(0, 13);
  e.target.value = Number(digits) ? maskMoney(digits) : '';
});
