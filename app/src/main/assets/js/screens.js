'use strict';
const UI = { page: 'home', planYm: ymOf(today()), mode: 'month', ref: today(), filter: 'all', limit: 30 };
const TABS = [['home', 'Início', 'home'], ['wallet', 'Carteira', 'wallet'], ['plan', 'Planejamento', 'calendar'], ['reports', 'Relatórios', 'chart'], ['profile', 'Perfil', 'user']];
const PARENT = { goals: 'home', categories: 'profile', tips: 'home', history: 'wallet' };
const PAGES = {};

const head = (title, sub, action = '') => `<header class="top">${PARENT[UI.page] ? iconBtn('back', 'go', PARENT[UI.page], 'Voltar') : ''}<div class="grow"><h1>${title}</h1>${sub ? `<small>${sub}</small>` : ''}</div>${action}</header>`;
const avatar = () => S.user.photo ? `<img class="avatar" src="${esc(S.user.photo)}" alt="Foto">` : `<span class="avatar">${esc((S.user.name[0] || '?').toUpperCase())}</span>`;
const stat = (ic, label, v, cls = '', a = '', id = '') => `<div class="card stat" ${a ? `data-a="${a}" data-id="${id}"` : ''}>${icon(ic, cls)}<small>${label}</small><b class="${v < 0 ? 'neg' : ''}">${val(v)}</b></div>`;

function txRow(t) {
  if (t.from) return row({ ic: 'swap', color: '#8CBBFF', title: 'Transferência', sub: `${wallet(t.from)?.name || '—'} → ${wallet(t.to)?.name || '—'} • ${fmtDate(t.date)}`, right: val(t.amount), a: 'transferInfo', id: t.id });
  const inc = t.type === 'income', c = inc ? null : cat(t.cat);
  return row({ ic: inc ? 'down' : c.icon, color: inc ? '#34D399' : c.color, title: t.name, sub: `${inc ? t.kind : c.name} • ${fmtDate(t.date)}`, right: `<span class="${inc ? 'pos' : ''}">${inc ? '+' : '−'} ${val(t.amount)}</span>`, a: 'txInfo', id: t.id });
}
const history = list => `<div class="card list">${list.map(txRow).join('')}</div>`;
const allMoves = () => [...S.txs, ...S.transfers].reverse().sort((a, b) => b.date.localeCompare(a.date));

function billRow(o) {
  const d = daysBetween(today(), o.due), b = o.bill, soon = d <= S.settings.daysBefore;
  const when = d < 0 ? `Vencida há ${-d} dia(s)` : d === 0 ? 'Vence hoje' : d === 1 ? 'Vence amanhã' : `Vence em ${d} dias`;
  return row({ ic: cat(b.cat).icon, color: cat(b.cat).color, title: b.name, sub: `${fmtDate(o.due)}${b.recur !== 'none' ? ' • ' + RECUR[b.recur] : ''}`, extra: soon ? `<span class="tag ${d <= 0 ? 'bad' : 'warn'}">${when}</span>` : '', right: `${val(o.amount)}${o.next ? `<button class="mini" data-a="pay" data-id="${b.id}">Pagar</button>` : ''}`, a: 'editBill', id: b.id });
}

function budgetList(ym) {
  const spentMap = byCategory(ym + '-01', monthEnd(ym));
  const list = S.categories.map(c => ({ c, b: budget(c.id, ym), s: spentMap[c.id] || 0 })).filter(x => !isSaving(x.c.id) && (x.b || x.s));
  if (!list.length) return empty('grid', 'Organize um salário ou defina limites para acompanhar suas categorias.');
  return `<div class="card list">${list.map(({ c, b, s }) => row({ ic: c.icon, color: c.color, title: c.name, sub: b ? `${S.settings.hide ? '••' : money(s)} de ${S.settings.hide ? '••' : money(b)}` : 'Sem orçamento definido', extra: b ? bar(s, b, c.color) : '', right: b ? `<small>${b - s < 0 ? 'Excedido' : 'Restam'}</small><span class="${b - s < 0 ? 'neg' : ''}">${val(Math.abs(b - s))}</span>` : val(s), a: 'limit', id: c.id + '|' + ym })).join('')}</div>`;
}

function goalCard(g) {
  const s = goalSaved(g), p = Math.min(100, Math.floor(s / g.target * 100));
  return `<div class="card goal"><div class="row" data-a="editGoal" data-id="${g.id}">${badge(g.icon || 'target', '#2878F0')}<div class="grow"><b>${esc(g.name)}</b><small>${g.deadline ? 'Até ' + fmtDate(g.deadline) : 'Sem prazo'}</small></div><strong>${p}%</strong></div>${bar(s, g.target)}<div class="between"><span>${val(s)} <small>de ${val(g.target)}</small></span><span><button class="mini ghost" data-a="goalOut" data-id="${g.id}" ${s ? '' : 'disabled'}>Retirar</button><button class="mini" data-a="goalIn" data-id="${g.id}">Guardar</button></span></div></div>`;
}

const tipCard = t => `<div class="card tip ${t.tone}">${icon(t.icon)}<p>${esc(S.settings.hide ? t.text.replace(/(R\$|US\$|€|£)\s?[\d.,]+/g, '••') : t.text)}</p></div>`;

PAGES.home = () => {
  const t = today(), ym = ymOf(t), h = new Date().getHours();
  const hi = h < 12 ? 'Bom dia' : h < 18 ? 'Boa tarde' : 'Boa noite';
  const bills = occurrences(addDays(t, 7)).slice(0, 4), tips = insights().slice(0, 3), recent = allMoves().slice(0, 4);
  const can = canSpend();
  return `<header class="top"><img class="logo" src="logo.svg" alt="Li Finance"><div class="grow"><small>${hi},</small><h1>${esc(S.user.name.split(' ')[0])}</h1></div><button class="plain" data-a="go" data-id="profile" aria-label="Perfil">${avatar()}</button></header>
  <div class="hero"><div class="between"><small>Saldo disponível</small>${iconBtn('eye', 'hide', '', 'Ocultar valores')}</div><div class="big ${available() < 0 ? 'neg' : ''}">${val(available())}</div>
  <div class="between"><span><small>Saldo total</small>${val(balance())}</span><span class="end"><small>Pode gastar até o fim do mês</small><b class="${can < 0 ? 'neg' : ''}">${val(can)}</b></span></div></div>
  <div class="two">${btn('Adicionar salário', 'addIncome', 'plus', 'primary')}${btn('Adicionar despesa', 'addExpense', 'minus')}</div>
  <div class="grid">${stat('down', 'Receitas do mês', total('income', ym + '-01', monthEnd(ym)), 'pos')}${stat('up', 'Despesas do mês', total('expense', ym + '-01', monthEnd(ym)), 'neg')}${stat('piggy', 'Reservado', reserved(), '', 'go', 'goals')}${stat('coin', 'Ainda pode gastar', can, '', 'canInfo')}</div>
  <div class="shortcuts">${[['target', 'Metas', 'go', 'goals'], ['grid', 'Categorias', 'go', 'categories'], ['spark', 'Dicas', 'go', 'tips'], ['list', 'Histórico', 'go', 'history']].map(([i, l, a, id]) => `<button data-a="${a}" data-id="${id}">${icon(i)}<span>${l}</span></button>`).join('')}</div>
  ${unorganized(ym) > 0 ? `<div class="card callout" data-a="organizePending">${badge('spark')}<div class="grow"><b>Organize seu dinheiro</b><small>${val(unorganized(ym))} sem destino neste mês</small></div>${icon('next')}</div>` : ''}
  ${bills.length ? section('Próximos vencimentos', `<div class="card list">${bills.map(billRow).join('')}</div>`, link('Ver todos', 'go', 'plan')) : ''}
  ${tips.length ? section('Inteligência financeira', tips.map(tipCard).join(''), link('Ver dicas', 'go', 'tips')) : ''}
  ${section('Orçamento do mês', budgetList(ym))}
  ${S.goals.length ? section('Minhas metas', S.goals.slice(0, 2).map(goalCard).join(''), link('Ver todas', 'go', 'goals')) : ''}
  ${section('Últimas movimentações', recent.length ? history(recent) : empty('list', 'Nenhum registro ainda. Comece adicionando seu salário.'), recent.length ? link('Ver tudo', 'go', 'history') : '')}`;
};

PAGES.wallet = () => {
  const p = pools(), res = S.categories.filter(c => isSaving(c.id));
  const recent = allMoves().slice(0, 6);
  return `${head('Carteira', 'Suas fontes de dinheiro', iconBtn('plus', 'addWallet', '', 'Nova carteira'))}
  <div class="hero"><small>Patrimônio em carteiras</small><div class="big">${val(balance())}</div><div class="between"><span><small>Disponível</small>${val(available())}</span><span class="end"><small>Reservado</small>${val(reserved())}</span></div></div>
  <div class="two">${btn('Transferir', 'transfer', 'swap', 'primary')}${btn('Nova carteira', 'addWallet', 'plus')}</div>
  ${section('Minhas contas', `<div class="card list">${S.wallets.map(w => row({ ic: { cash: 'coin', bank: 'home', digital: 'phone', savings: 'piggy', other: 'wallet' }[w.type], title: w.name, sub: WALLET_TYPES[w.type], right: `<span class="${balance(w.id) < 0 ? 'neg' : ''}">${val(balance(w.id))}</span>`, a: 'editWallet', id: w.id })).join('')}</div>`)}
  ${section('Reservas', `<div class="card list">${res.map(c => row({ ic: c.icon, color: c.color, title: c.name, sub: 'Toque para guardar ou resgatar', right: val(p[c.id] || 0), a: 'reserve', id: c.id })).join('')}${row({ ic: 'target', title: 'Guardado em metas', sub: `${S.goals.length} meta(s)`, right: val(sum(S.goals, g => goalSaved(g))), a: 'go', id: 'goals' })}</div>`)}
  ${section('Movimentações', recent.length ? history(recent) : empty('list', 'Suas movimentações aparecerão aqui.'), recent.length ? link('Ver tudo', 'go', 'history') : '')}`;
};

PAGES.history = () => {
  const list = allMoves().filter(t => UI.filter === 'all' || (UI.filter === 'transfer' ? t.from : t.type === UI.filter));
  return `${head('Histórico', `${list.length} registro(s)`)}${chips([['all', 'Tudo'], ['income', 'Receitas'], ['expense', 'Despesas'], ['transfer', 'Transferências']], UI.filter, 'filter')}
  ${list.length ? history(list.slice(0, UI.limit)) : empty('list', 'Nenhum registro encontrado.')}${list.length > UI.limit ? btn('Mostrar mais', 'more', '', 'wide') : ''}`;
};

PAGES.plan = () => {
  const ym = UI.planYm, nowYm = ymOf(today()), end = monthEnd(ym);
  const all = occurrences(end), list = all.filter(o => ym === nowYm || ymOf(o.due) === ym);
  const monthPending = sum(list, o => o.amount), after = available() - sum(all, o => o.amount);
  const paid = total('expense', ym + '-01', end), limit = S.plans[ym]?.limit || 0, expected = paid + monthPending;
  return `${head('Planejamento', 'Contas e próximos meses')}
  <div class="switch">${iconBtn('back', 'planMonth', '-1', 'Mês anterior')}<b>${monthName(ym)}</b>${iconBtn('next', 'planMonth', '1', 'Próximo mês')}</div>
  <div class="hero"><small>Disponível depois dos pagamentos</small><div class="big ${after < 0 ? 'neg' : ''}">${val(after)}</div><small>Saldo disponível hoje menos as contas em aberto até ${fmtDate(end)}. Receitas futuras não são presumidas.</small></div>
  <div class="grid">${stat('calendar', 'A pagar', monthPending)}${stat('check', 'Já gasto no mês', paid)}</div>
  <div class="card" data-a="planLimit"><div class="between"><b>Quanto planejo gastar</b>${icon('edit')}</div>${limit ? `${bar(expected, limit)}<div class="between"><small>Gasto + previsto: ${val(expected)}</small><small>Limite: ${val(limit)}</small></div><small class="${limit - expected < 0 ? 'neg' : 'pos'}">${limit - expected < 0 ? 'Acima do limite em ' : 'Margem de '}${val(Math.abs(limit - expected))}</small>` : '<small>Toque para definir um limite para este mês.</small>'}</div>
  ${btn('Programar conta ou despesa', 'addBill', 'plus', 'primary wide')}
  ${section(ym === nowYm ? 'Em aberto até o fim do mês' : 'Vencimentos do mês', list.length ? `<div class="card list">${list.map(billRow).join('')}</div>` : empty('calendar', 'Nenhuma conta em aberto neste período.'))}
  ${section('Limites por categoria', budgetList(ym), link('Definir limite', 'pickLimit', ym))}`;
};

function range(mode, ref) {
  if (mode === 'week') { const a = addDays(ref, -((toDate(ref).getDay() + 6) % 7)); return [a, addDays(a, 6)]; }
  if (mode === 'year') { const y = ref.slice(0, 4); return [y + '-01-01', y + '-12-31']; }
  return [ymOf(ref) + '-01', monthEnd(ymOf(ref))];
}
const shiftRef = (mode, ref, n) => mode === 'week' ? addDays(ref, 7 * n) : addMonths(ymOf(ref) + '-01', mode === 'year' ? 12 * n : n);
function periodData() {
  const m = UI.mode, [a, b] = range(m, UI.ref);
  let buckets;
  if (m === 'week') buckets = [...Array(7)].map((_, i) => { const d = addDays(a, i); return [['Seg', 'Ter', 'Qua', 'Qui', 'Sex', 'Sáb', 'Dom'][i], d, d]; });
  else if (m === 'year') buckets = [...Array(12)].map((_, i) => { const ym = a.slice(0, 5) + pad(i + 1); return ['JFMAMJJASOND'[i], ym + '-01', monthEnd(ym)]; });
  else buckets = [...Array(+b.slice(8))].map((_, i) => { const d = addDays(a, i); return [String(i + 1), d, d]; });
  const [pa, pb] = range(m, shiftRef(m, UI.ref, -1));
  return { a, b, pa, pb, buckets };
}

PAGES.reports = () => {
  const { a, b, pa, pb, buckets } = periodData(), m = UI.mode, t = today();
  const inc = total('income', a, b), exp = total('expense', a, b), cats = byCategory(a, b), prevCats = byCategory(pa, pb);
  const items = Object.entries(cats).sort((x, y) => y[1] - x[1]).map(([id, v]) => ({ label: cat(id).name, color: cat(id).color, value: v, pct: Math.round(v / exp * 100) }));
  const label = m === 'week' ? `${fmtDate(a).slice(0, 5)} a ${fmtDate(b).slice(0, 5)}` : m === 'year' ? a.slice(0, 4) : monthName(ymOf(a));
  const months = m === 'year' ? buckets : [...Array(6)].map((_, i) => { const ym = ymOf(addMonths(ymOf(UI.ref) + '-01', i - 5)); return [monthName(ym, { month: 'short' }).replace('.', ''), ym + '-01', monthEnd(ym)]; });
  const past = buckets.filter(k => k[1] <= t);
  const saved = reserved(b) - reserved(addDays(a, -1));
  const cmp = (name, now, before, goodUp) => { const d = now - before, p = before ? Math.round(d / before * 100) : null; return `<div class="row"><div class="grow"><b>${esc(name)}</b><small>Anterior: ${val(before)}</small></div><div class="right">${val(now)}<small class="${!d ? '' : (d > 0) === goodUp ? 'pos' : 'neg'}">${!d ? 'Sem mudança' : (d > 0 ? '▲ ' : '▼ ') + (p === null ? 'novo' : Math.abs(p) + '%')}</small></div></div>`; };
  const catKeys = [...new Set([...Object.keys(cats), ...Object.keys(prevCats)])];
  return `${head('Relatórios', 'Sua evolução financeira', iconBtn('file', 'export', '', 'Exportar'))}
  ${chips([['week', 'Semana'], ['month', 'Mês'], ['year', 'Ano']], m, 'mode')}
  <div class="switch">${iconBtn('back', 'period', '-1', 'Período anterior')}<b>${label}</b>${iconBtn('next', 'period', '1', 'Próximo período')}</div>
  <div class="grid">${stat('down', 'Receitas', inc, 'pos')}${stat('up', 'Despesas', exp, 'neg')}${stat('chart', 'Resultado', inc - exp)}${stat('piggy', 'Variação das reservas', saved)}</div>
  ${section('Gastos por categoria', items.length ? `<div class="card">${donut(items, val(exp), 'gastos')}${legend(items)}</div>` : empty('chart', 'Sem despesas neste período.'))}
  ${section(m === 'year' ? 'Receitas e despesas por mês' : 'Últimos 6 meses', `<div class="card">${barChart(months.map(k => k[0]), [{ name: 'Receitas', color: '#8CBBFF', values: months.map(k => total('income', k[1], k[2])) }, { name: 'Despesas', color: '#2878F0', values: months.map(k => total('expense', k[1], k[2])) }])}</div>`)}
  ${m !== 'year' ? section(m === 'week' ? 'Movimento por dia' : 'Despesas diárias', `<div class="card">${barChart(buckets.map(k => k[0]), m === 'week' ? [{ name: 'Receitas', color: '#8CBBFF', values: buckets.map(k => total('income', k[1], k[2])) }, { name: 'Despesas', color: '#2878F0', values: buckets.map(k => total('expense', k[1], k[2])) }] : [{ name: 'Despesas', color: '#2878F0', values: buckets.map(k => total('expense', k[1], k[2])) }])}</div>`) : ''}
  ${past.length ? section('Evolução do saldo', `<div class="card">${lineChart(past.map(k => k[0]), past.map(k => balance(null, k[2] > t ? t : k[2])))}</div>`) : ''}
  ${past.length ? section('Dinheiro economizado', `<div class="card">${lineChart(past.map(k => k[0]), past.map(k => reserved(k[2] > t ? t : k[2])))}<small>Total em reservas e metas ao longo do período.</small></div>`) : ''}
  ${section('Comparação com o período anterior', `<div class="card list">${cmp('Receitas', inc, total('income', pa, pb), true)}${cmp('Despesas', exp, total('expense', pa, pb), false)}${catKeys.map(id => cmp(cat(id).name, cats[id] || 0, prevCats[id] || 0, false)).join('')}</div>`)}`;
};

PAGES.goals = () => `${head('Minhas metas', `${val(sum(S.goals, g => goalSaved(g)))} guardados`)}${btn('Nova meta', 'addGoal', 'plus', 'primary wide')}
  ${S.goals.length ? S.goals.map(goalCard).join('') : empty('target', 'Crie um objetivo, como uma viagem ou uma reserva de emergência, e acompanhe o progresso.')}`;

PAGES.categories = () => `${head('Categorias', 'Organize do seu jeito')}${btn('Nova categoria', 'addCat', 'plus', 'primary wide')}
  <div class="card list">${S.categories.map(c => row({ ic: c.icon, color: c.color, title: c.name, sub: GROUPS[c.group] + (c.custom ? ' • Personalizada' : ''), right: icon('edit'), a: 'editCat', id: c.id })).join('')}</div>`;

PAGES.tips = () => { const t = insights(); return `${head('Dicas', 'Baseadas apenas nos seus registros')}${t.length ? t.map(tipCard).join('') : empty('spark', 'Registre receitas, despesas e metas para receber análises.')}`; };

PAGES.profile = () => {
  const s = S.settings;
  const item = (ic, title, sub, a, id = '', right = icon('next')) => row({ ic, title, sub, a, id, right });
  const toggle = on => `<span class="toggle ${on ? 'on' : ''}"><i></i></span>`;
  return `${head('Perfil', 'Conta e configurações')}
  <div class="card me" data-a="editProfile">${avatar()}<div class="grow"><b>${esc(S.user.name)}</b><small>Editar nome e foto</small></div>${icon('edit')}</div>
  ${section('Organização', `<div class="card list">${item('grid', 'Categorias', 'Criar, editar e excluir', 'go', 'categories')}${item('target', 'Minhas metas', 'Acompanhar objetivos', 'go', 'goals')}${item('spark', 'Dicas', 'Análises dos seus dados', 'go', 'tips')}</div>`)}
  ${section('Preferências', `<div class="card list">${item('coin', 'Moeda', s.currency, 'currency')}${item('moon', 'Tema escuro', s.theme === 'dark' ? 'Ativado' : 'Tema claro', 'theme', '', toggle(s.theme === 'dark'))}${item('bell', 'Notificações', 'Lembretes de contas a vencer', 'notify', '', toggle(s.notify))}${item('calendar', 'Antecedência dos avisos', `${s.daysBefore} dia(s) antes`, 'daysBefore')}</div>`)}
  ${section('Privacidade', `<div class="card list">${item('eye', 'Ocultar valores', 'Esconde quantias na tela', 'hide', '', toggle(s.hide))}${item('lock', 'Bloqueio por PIN', s.pin ? 'Ativado' : 'Desativado', 'pin', '', toggle(!!s.pin))}${item('phone', 'Bloquear capturas de tela', 'Também oculta o app nos recentes', 'secure', '', toggle(s.secure))}<p class="muted">Seus dados ficam somente neste aparelho.</p></div>`)}
  ${section('Dados', `<div class="card list">${item('file', 'Exportar relatório', 'Planilha CSV ou resumo em texto', 'export')}${item('cloud', 'Fazer backup', 'Salvar uma cópia dos dados', 'backup')}${item('upload', 'Restaurar backup', 'Importar arquivo salvo', 'restore')}${item('trash', 'Apagar todos os dados', 'Ação permanente', 'wipe')}</div>`)}
  <p class="muted center">Li Finance 1.0</p>`;
};

let lastPage;
function render() {
  const view = $('#view');
  if (!S.user.name) { $('#nav').innerHTML = ''; view.innerHTML = onboarding(); return; }
  const changed = lastPage !== UI.page; lastPage = UI.page;
  view.innerHTML = `<div class="page ${changed ? 'enter' : ''}">${PAGES[UI.page]()}</div>`;
  if (changed) scrollTo(0, 0);
  const active = PARENT[UI.page] || UI.page;
  $('#nav').innerHTML = TABS.map(([id, label, ic]) => `<button class="${id === active ? 'on' : ''}" data-a="go" data-id="${id}">${icon(ic)}<span>${label}</span></button>`).join('');
}
const onboarding = () => `<div class="page enter welcome"><img src="logo.svg" alt="Li Finance"><h1>Li Finance</h1><p class="muted">Receba, organize e acompanhe seu dinheiro.</p>${btn('Começar', 'start', 'next', 'primary wide')}${btn('Restaurar backup', 'restore', 'upload', 'wide')}</div>`;
