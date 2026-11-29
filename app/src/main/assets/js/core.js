'use strict';
const KEY = 'lifinance';
const CATS = [
  ['moradia', 'Moradia', 'home', '#2878F0', 'need', 40],
  ['alimentacao', 'Alimentação', 'food', '#5B9BFF', 'need', 25],
  ['transporte', 'Transporte', 'car', '#8CBBFF', 'need', 15],
  ['contas', 'Contas e serviços', 'bulb', '#38BDF8', 'need', 12],
  ['saude', 'Saúde', 'health', '#2DD4BF', 'need', 5],
  ['educacao', 'Educação', 'book', '#818CF8', 'need', 3],
  ['lazer', 'Lazer e entretenimento', 'game', '#A78BFA', 'want', 40],
  ['compras', 'Compras', 'bag', '#F472B6', 'want', 35],
  ['assinaturas', 'Assinaturas', 'phone', '#FBBF24', 'want', 15],
  ['outros', 'Outros', 'dots', '#94A3B8', 'want', 10],
  ['economias', 'Economias', 'piggy', '#34D399', 'save', 100],
  ['objetivos', 'Objetivos', 'target', '#FB923C', 'goal', 100]
];
const GROUPS = { need: 'Necessidades', want: 'Desejos', save: 'Poupança e investimentos', goal: 'Objetivos pessoais' };
const WALLET_TYPES = { cash: 'Dinheiro físico', bank: 'Conta bancária', digital: 'Carteira digital', savings: 'Poupança', other: 'Outra conta' };
const INCOME_KINDS = ['Salário', 'Comissão', 'Renda extra', 'Outro'];
const PAY_METHODS = ['Pix', 'Débito', 'Crédito', 'Dinheiro', 'Boleto', 'Transferência'];
const RECUR = { none: 'Não repete', weekly: 'Semanal', monthly: 'Mensal', yearly: 'Anual' };

const blank = () => ({
  v: 1,
  user: { name: '', photo: '' },
  settings: { currency: 'BRL', theme: 'dark', notify: false, daysBefore: 3, pin: '', hide: false, secure: false },
  wallets: [],
  categories: CATS.map(([id, name, icon, color, group, weight]) => ({ id, name, icon, color, group, weight, custom: false })),
  txs: [], transfers: [], adjusts: [], goals: [], bills: [], plans: {}
});

let S = blank();

const uid = () => Date.now().toString(36) + Math.random().toString(36).slice(2, 7);
const pad = n => String(n).padStart(2, '0');
const iso = d => `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
const today = () => iso(new Date());
const toDate = s => new Date(s + 'T12:00:00');
const ymOf = s => s.slice(0, 7);
const addDays = (s, n) => { const d = toDate(s); d.setDate(d.getDate() + n); return iso(d); };
function addMonths(s, n, day) {
  const d = toDate(s), want = day || d.getDate();
  d.setDate(1); d.setMonth(d.getMonth() + n);
  d.setDate(Math.min(want, new Date(d.getFullYear(), d.getMonth() + 1, 0).getDate()));
  return iso(d);
}
const monthEnd = ym => addDays(addMonths(ym + '-01', 1), -1);
const daysBetween = (a, b) => Math.round((toDate(b) - toDate(a)) / 864e5);
const sum = (list, f = x => x) => list.reduce((t, x) => t + f(x), 0);

const cat = id => S.categories.find(c => c.id === id) || S.categories.find(c => c.id === 'outros');
const isSaving = id => ['save', 'goal'].includes(cat(id).group);
const wallet = id => S.wallets.find(w => w.id === id);

function balance(walletId, upTo = '9999') {
  const ws = S.wallets.filter(w => !walletId || w.id === walletId);
  let total = sum(ws, w => w.created <= upTo ? w.initial : 0);
  for (const t of S.txs) if (t.date <= upTo && (!walletId || t.wallet === walletId)) total += t.type === 'income' ? t.amount : -t.amount;
  if (walletId) for (const t of S.transfers) if (t.date <= upTo) {
    if (t.to === walletId) total += t.amount;
    if (t.from === walletId) total -= t.amount;
  }
  return total;
}

/* Reservas das categorias de poupança/objetivos, calculadas em ordem cronológica */
function pools(upTo = '9999') {
  const ev = [];
  const push = (date, c, v) => { if (date <= upTo && isSaving(c)) ev.push({ date, c: cat(c).id, v }); };
  for (const t of S.txs) {
    if (t.type === 'income') for (const [c, v] of Object.entries(t.alloc || {})) push(t.date, c, v);
    else push(t.date, t.cat, -t.amount);
  }
  S.adjusts.forEach(a => push(a.date, a.cat, a.amount));
  S.goals.forEach(g => g.contribs.forEach(k => k.from !== 'free' && push(k.date, k.from, -k.amount)));
  ev.sort((a, b) => a.date.localeCompare(b.date) || b.v - a.v);
  const p = {};
  S.categories.forEach(c => { if (isSaving(c.id)) p[c.id] = 0; });
  ev.forEach(e => p[e.c] = Math.max(0, (p[e.c] || 0) + e.v));
  return p;
}
const goalSaved = (g, upTo = '9999') => sum(g.contribs, k => k.date <= upTo ? k.amount : 0);
const reserved = upTo => sum(Object.values(pools(upTo))) + sum(S.goals, g => goalSaved(g, upTo));
const available = () => balance() - reserved();

const txBetween = (type, a, b) => S.txs.filter(t => t.type === type && t.date >= a && t.date <= b);
const total = (type, a, b) => sum(txBetween(type, a, b), t => t.amount);
function byCategory(a, b) {
  const r = {};
  txBetween('expense', a, b).forEach(t => { const id = cat(t.cat).id; r[id] = (r[id] || 0) + t.amount; });
  return r;
}
const spent = (c, ym) => byCategory(ym + '-01', monthEnd(ym))[c] || 0;
function budget(c, ym) {
  const manual = S.plans[ym]?.cats?.[c];
  if (manual != null) return manual;
  return sum(txBetween('income', ym + '-01', monthEnd(ym)), t => t.alloc?.[c] || 0);
}
const unorganized = ym => sum(txBetween('income', ym + '-01', monthEnd(ym)), t => t.amount - sum(Object.values(t.alloc || {})));

const nextDue = (due, b) => b.recur === 'weekly' ? addDays(due, 7) : addMonths(due, b.recur === 'yearly' ? 12 : 1, b.day);
function occurrences(end) {
  const list = [];
  for (const b of S.bills) {
    if (b.done) continue;
    let due = b.due;
    for (let i = 0; due <= end && i < 600; i++) {
      list.push({ bill: b, due, amount: b.amount, next: i === 0 });
      if (b.recur === 'none') break;
      due = nextDue(due, b);
    }
  }
  return list.sort((a, b) => a.due.localeCompare(b.due));
}
const pendingUntil = end => sum(occurrences(end), o => o.amount);
const canSpend = () => available() - pendingUntil(monthEnd(ymOf(today())));

function payBill(b, walletId, date) {
  S.txs.push({ id: uid(), type: 'expense', name: b.name, amount: b.amount, cat: b.cat, wallet: walletId, method: b.method, fixed: b.fixed, note: b.note, date, billId: b.id, billDue: b.due });
  if (b.recur === 'none') b.done = true; else b.due = nextDue(b.due, b);
}
function removeTx(id) {
  const t = S.txs.find(x => x.id === id);
  if (!t) return;
  const b = S.bills.find(x => x.id === t.billId);
  if (b && (b.done || b.due > t.billDue)) { b.due = t.billDue; b.done = false; }
  S.txs = S.txs.filter(x => x !== t);
}

/* Divide um valor em centavos conforme pesos, sem perder nenhum centavo */
function split(amount, weights) {
  const keys = Object.keys(weights), w = sum(keys, k => weights[k]);
  const out = {};
  if (!w) return out;
  const parts = keys.map(k => { const x = amount * weights[k] / w; out[k] = Math.floor(x); return [k, x - out[k]]; });
  let rest = amount - sum(Object.values(out));
  parts.sort((a, b) => b[1] - a[1]).forEach(([k]) => { if (rest > 0) { out[k]++; rest--; } });
  return out;
}
const weightsOf = groups => Object.fromEntries(S.categories.filter(c => groups.includes(c.group)).map(c => [c.id, c.weight ?? 10]));

function distribution(method, amount, save = 0) {
  const parts = (shares) => {
    const values = split(amount, Object.fromEntries(shares.map((s, i) => [i, s[0]])));
    return Object.assign({}, ...shares.map((s, i) => split(values[i] || 0, weightsOf(s[1]))));
  };
  if (method === '503020') return parts([[50, ['need']], [30, ['want']], [20, ['save']]]);
  if (method === '702010') return parts([[70, ['need', 'want']], [20, ['save']], [10, ['goal']]]);
  if (method === 'first') return { ...split(save, weightsOf(['save'])), ...split(amount - save, weightsOf(['need', 'want'])) };
  return {};
}

function insights() {
  const t = today(), ym = ymOf(t), prev = ymOf(addMonths(ym + '-01', -1)), out = [];
  const now = byCategory(ym + '-01', t), before = byCategory(prev + '-01', addMonths(t, -1));
  for (const [id, v] of Object.entries(now)) if (before[id] && v > before[id])
    out.push({ icon: cat(id).icon, tone: 'warn', text: `Você gastou mais com ${cat(id).name.toLowerCase()} neste mês: ${money(v - before[id])} acima do mesmo período do mês anterior.` });
  S.categories.filter(c => !isSaving(c.id)).forEach(c => {
    const b = budget(c.id, ym), s = spent(c.id, ym);
    if (!b) return;
    if (s > b) out.push({ icon: c.icon, tone: 'bad', text: `O orçamento de ${c.name.toLowerCase()} foi ultrapassado em ${money(s - b)}.` });
    else if (s >= b * .8) out.push({ icon: c.icon, tone: 'warn', text: `Seu orçamento de ${c.name.toLowerCase()} está quase esgotado: restam ${money(b - s)}.` });
  });
  S.goals.forEach(g => {
    const s = goalSaved(g), left = g.target - s;
    if (left <= 0) out.push({ icon: 'target', tone: 'good', text: `Meta "${g.name}" concluída!` });
    else if (s >= g.target * .8) out.push({ icon: 'target', tone: 'good', text: `Você está próximo de atingir a meta "${g.name}": faltam ${money(left)}.` });
    else if (g.deadline > t) {
      const months = Math.max(1, Math.ceil(daysBetween(t, g.deadline) / 30));
      out.push({ icon: 'target', tone: 'info', text: `Para "${g.name}", guarde cerca de ${money(Math.ceil(left / months))} por mês até o prazo.` });
    } else if (g.deadline) out.push({ icon: 'target', tone: 'warn', text: `O prazo da meta "${g.name}" chegou e faltam ${money(left)}.` });
  });
  const late = occurrences(addDays(t, -1));
  if (late.length) out.unshift({ icon: 'alert', tone: 'bad', text: `Há ${late.length} conta(s) vencida(s), somando ${money(sum(late, o => o.amount))}.` });
  const free = unorganized(ym);
  if (free > 0) out.push({ icon: 'wallet', tone: 'info', text: `Você ainda tem ${money(free)} disponíveis para organizar.` });
  if (canSpend() < 0) out.unshift({ icon: 'alert', tone: 'bad', text: `As contas do mês superam o saldo disponível em ${money(-canSpend())}.` });
  const inc = total('income', ym + '-01', monthEnd(ym)), exp = total('expense', ym + '-01', monthEnd(ym));
  if (inc && exp > inc) out.push({ icon: 'chart', tone: 'warn', text: `Neste mês as despesas estão ${money(exp - inc)} acima das receitas.` });
  return out;
}

/* Persistência */
const native = window.Native;
function validState(d) {
  const safeId = x => x && /^[\w-]+$/.test(x.id);
  const int = Number.isSafeInteger, date = s => /^\d{4}-\d\d-\d\d$/.test(s);
  return !!d && d.v === 1 && d.user && d.settings && d.plans &&
    ['wallets', 'categories', 'txs', 'transfers', 'adjusts', 'goals', 'bills'].every(k => Array.isArray(d[k])) &&
    ['wallets', 'categories', 'txs', 'transfers', 'goals', 'bills'].every(k => d[k].every(safeId)) &&
    d.categories.some(c => c.id === 'outros') && d.categories.every(c => /^#[0-9a-f]{6}$/i.test(c.color) && GROUPS[c.group]) &&
    d.wallets.every(w => int(w.initial) && date(w.created) && WALLET_TYPES[w.type]) &&
    d.txs.every(t => int(t.amount) && date(t.date) && ['income', 'expense'].includes(t.type)) &&
    d.transfers.every(t => int(t.amount) && date(t.date)) &&
    d.adjusts.every(t => int(t.amount) && date(t.date)) &&
    d.bills.every(b => int(b.amount) && date(b.due) && RECUR[b.recur]) &&
    d.txs.every(t => Object.values(t.alloc || {}).every(int)) &&
    d.goals.every(g => int(g.target) && (!g.deadline || date(g.deadline)) && Array.isArray(g.contribs) && g.contribs.every(k => int(k.amount) && date(k.date))) &&
    ['BRL', 'USD', 'EUR', 'GBP'].includes(d.settings.currency) &&
    (!d.user.photo || d.user.photo.startsWith('data:image/'));
}
function load() {
  let raw = '';
  try { raw = native ? native.load() : localStorage.getItem(KEY); } catch (e) { }
  if (!raw) return;
  try {
    const d = JSON.parse(raw);
    if (validState(d)) { S = d; return; }
  } catch (e) { }
  try { localStorage.setItem(KEY + '-corrompido', raw); } catch (e) { }
}
function save() {
  const raw = JSON.stringify(S);
  let ok = true;
  try { if (native) ok = native.save(raw); else localStorage.setItem(KEY, raw); } catch (e) { ok = false; }
  if (!ok) toast('Não foi possível salvar os dados');
  syncReminders();
}
function syncReminders() {
  if (!native) return;
  const list = [];
  if (S.settings.notify) occurrences(addDays(today(), 90)).forEach(o => {
    [...new Set([S.settings.daysBefore, 0])].forEach(n => {
      const at = new Date(addDays(o.due, -n) + 'T09:00:00').getTime();
      if (at > Date.now()) list.push({ at, title: n ? 'Conta próxima do vencimento' : 'Conta vence hoje', text: S.settings.hide || S.settings.pin ? 'Abra o Li Finance para ver os detalhes.' : `${o.bill.name} • ${money(o.amount)} • ${fmtDate(o.due)}` });
    });
  });
  native.reminders(JSON.stringify(list.sort((a, b) => a.at - b.at).slice(0, 60)));
}
