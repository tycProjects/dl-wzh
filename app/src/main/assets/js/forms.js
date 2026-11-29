'use strict';
const A = {};
const walletOptions = () => S.wallets.map(w => [w.id, w.name]);
const catOptions = () => S.categories.map(c => [c.id, c.name]);
const commit = msg => { save(); closeSheet(); render(); if (msg) toast(msg); };
const dateField = (value = today(), past = true, label = 'Data') => ({ name: 'date', label, type: 'date', value, req: true, max: past ? today() : '' });
const amountField = (label = 'Valor', value) => ({ name: 'amount', label, type: 'money', value, req: true });
const selectField = (name, label, options, value) => ({ name, label, type: 'select', options, value });
const delBtn = (a, id, label = 'Excluir') => btn(label, a, 'trash', 'danger', id);
const list = obj => Object.entries(obj);
const same = arr => arr.map(x => [x, x]);

A.go = id => { UI.page = id; UI.limit = 30; closeSheet(); render(); };
A.close = () => closeSheet();
A.confirm = () => { const f = onConfirm; closeSheet(); f(); };

A.start = () => form('Vamos começar', [
  { name: 'name', label: 'Seu nome', req: true },
  { name: 'wname', label: 'Nome da primeira carteira', value: 'Carteira', req: true },
  selectField('type', 'Tipo', list(WALLET_TYPES), 'cash'),
  { name: 'initial', label: 'Saldo atual dela (opcional)', type: 'money' }
], d => {
  S.user.name = d.name;
  S.wallets = [{ id: uid(), name: d.wname, type: d.type, initial: d.initial, created: '2000-01-01' }];
  commit('Tudo pronto!');
}, 'Entrar');

/* Receitas */
A.addIncome = () => incomeForm();
function incomeForm(t) {
  form(t ? 'Editar receita' : 'Adicionar salário', [
    amountField('Valor recebido', t?.amount),
    { name: 'name', label: 'Fonte de renda', value: t?.name, req: true, hint: 'Ex.: empresa ou cliente' },
    dateField(t?.date, true, 'Data de recebimento'),
    selectField('kind', 'Tipo de renda', same(INCOME_KINDS), t?.kind),
    selectField('wallet', 'Receber em', walletOptions(), t?.wallet),
    { name: 'note', label: 'Observação (opcional)', type: 'textarea', value: t?.note }
  ], d => {
    if (t) {
      const changed = t.amount !== d.amount;
      Object.assign(t, d);
      if (changed) t.alloc = {};
      commit('Receita atualizada');
      if (changed) organize(t.id);
    } else {
      const n = { id: uid(), type: 'income', alloc: {}, ...d };
      S.txs.push(n); commit('Receita salva'); organize(n.id);
    }
  });
}

/* Organização do salário */
const METHODS = [
  ['503020', '50/30/20', 'Equilíbrio entre necessidades, desejos e futuro.', [[50, 'Necessidades'], [30, 'Desejos'], [20, 'Poupança']]],
  ['702010', '70/20/10', 'Foco nas despesas, com economia e objetivos.', [[70, 'Despesas'], [20, 'Economias'], [10, 'Objetivos']]],
  ['custom', 'Personalizada', 'Você escolhe a porcentagem de cada categoria.', null, 'edit'],
  ['manual', 'Manual', 'Distribua valores livremente entre despesas e reservas.', null, 'coin'],
  ['first', 'Guardar primeiro', 'Separe sua economia antes de dividir o restante.', null, 'piggy']
];
const SHADES = ['#2878F0', '#8CBBFF', '#E5EEFF'];
let org;
function organize(id) {
  const t = S.txs.find(x => x.id === id);
  sheet('Como você deseja organizar seu dinheiro?', `<p class="muted">${esc(t.name)} • ${val(t.amount)}</p>${METHODS.map(([k, name, text, parts, ic]) => `<button class="card method" data-a="method" data-id="${id}|${k}"><div class="between"><b>${name}</b>${icon(ic || 'chart')}</div><small>${text}</small>${parts ? `<div class="stack">${parts.map((p, i) => `<i style="flex:${p[0]};background:${SHADES[i]}"></i>`).join('')}</div><div class="keys">${parts.map((p, i) => `<span><i style="background:${SHADES[i]}"></i>${p[0]}% ${p[1]}</span>`).join('')}</div>` : ''}</button>`).join('')}${btn('Organizar depois', 'close', '', 'ghost wide')}`, true);
}
A.method = id => {
  const [tx, method] = id.split('|'), t = S.txs.find(x => x.id === tx);
  if (method === 'first') return form('Guardar primeiro', [amountField('Quanto deseja economizar?', t.alloc.economias)], d => {
    if (d.amount > t.amount) return 'A economia não pode ser maior que o valor recebido.';
    preview(t, method, distribution(method, t.amount, d.amount));
  }, 'Ver distribuição');
  const current = method === 'manual' || method === 'custom' ? t.alloc : distribution(method, t.amount);
  preview(t, method, current);
};
function preview(t, method, alloc) {
  const percent = method === 'custom';
  org = { t, percent };
  const inputs = S.categories.map(c => {
    const v = alloc[c.id] || 0;
    const input = percent ? `<input class="alloc" data-cat="${c.id}" inputmode="decimal" placeholder="0" value="${v ? +(v / t.amount * 100).toFixed(2) : ''}"><em>%</em>` : moneyInput(c.id, v, `data-cat="${c.id}"`).replace('class="money"', 'class="money alloc"');
    return `<label class="line">${badge(c.icon, c.color)}<span>${esc(c.name)}</span>${input}</label>`;
  }).join('');
  sheet(METHODS.find(m => m[0] === method)[1], `<div id="summary"></div><h3>${percent ? 'Porcentagem' : 'Valor'} por categoria</h3>${inputs}<p class="error" role="alert"></p><div class="sticky">${btn('Voltar', 'organize', '', 'ghost', t.id)}${btn('Confirmar', 'saveAlloc', 'check', 'primary')}</div>`, true);
  updatePreview();
}
function readAlloc() {
  const { t, percent } = org, raw = {};
  document.querySelectorAll('.alloc').forEach(i => {
    const n = percent ? Math.max(0, parseFloat(i.value.replace(',', '.')) || 0) : toCents(i.value);
    if (n) raw[i.dataset.cat] = n;
  });
  if (!percent) return { alloc: raw, over: sum(Object.values(raw)) > t.amount };
  const p = sum(Object.values(raw)), over = p > 100.05;
  const totalCents = Math.min(t.amount, Math.round(t.amount * p / 100));
  return { alloc: split(totalCents, raw), over, p };
}
function updatePreview() {
  const { alloc, over, p } = readAlloc(), t = org.t, used = sum(Object.values(alloc)), free = t.amount - used;
  const items = list(GROUPS).map(([g, label], i) => {
    const value = sum(Object.entries(alloc), ([c, v]) => cat(c).group === g ? v : 0);
    return { label, value, color: ['#2878F0', '#8CBBFF', '#34D399', '#FB923C'][i], pct: Math.round(value / t.amount * 100) };
  });
  if (free > 0) items.push({ label: 'Livre', value: free, color: '#475569', pct: Math.round(free / t.amount * 100) });
  $('#summary').innerHTML = `<div class="card">${donut(items, val(t.amount), over ? 'excedido' : 'recebido')}${legend(items.filter(i => i.value))}${over ? `<p class="error">A distribuição passa de ${p ? '100%' : 'o valor recebido'}.</p>` : ''}</div>`;
}
document.addEventListener('input', e => { if (e.target.classList.contains('alloc')) updatePreview(); });
A.organize = id => organize(id);
A.saveAlloc = () => {
  const { alloc, over } = readAlloc();
  if (over || !Object.keys(alloc).length) return $('#sheet .panel > .error').textContent = over ? 'Reduza os valores para não ultrapassar o recebido.' : 'Distribua pelo menos uma categoria.';
  org.t.alloc = alloc; commit('Dinheiro organizado');
};
A.organizePending = () => {
  const ym = ymOf(today());
  const t = S.txs.filter(x => x.type === 'income' && ymOf(x.date) === ym && sum(Object.values(x.alloc || {})) < x.amount).pop();
  if (t) organize(t.id);
};

/* Despesas */
A.addExpense = () => expenseForm();
function expenseForm(t) {
  form(t ? 'Editar despesa' : 'Adicionar despesa', [
    { name: 'name', label: 'Nome da despesa', value: t?.name, req: true },
    amountField('Valor', t?.amount),
    selectField('cat', 'Categoria', catOptions(), t?.cat),
    dateField(t?.date),
    selectField('wallet', 'Pagar com a carteira', walletOptions(), t?.wallet),
    selectField('method', 'Forma de pagamento', same(PAY_METHODS), t?.method),
    selectField('fixed', 'Tipo', [['0', 'Variável'], ['1', 'Fixa']], t?.fixed ? '1' : '0'),
    ...(t ? [] : [selectField('recur', 'Repetir', list(RECUR), 'none')]),
    { name: 'note', label: 'Observação', type: 'textarea', value: t?.note }
  ], d => {
    const { recur, ...data } = d; data.fixed = d.fixed === '1';
    if (t) Object.assign(t, data);
    else {
      S.txs.push({ id: uid(), type: 'expense', ...data });
      if (recur !== 'none') {
        const b = { id: uid(), name: data.name, amount: data.amount, cat: data.cat, wallet: data.wallet, method: data.method, fixed: data.fixed, note: data.note, recur, day: toDate(data.date).getDate(), due: data.date };
        b.due = nextDue(b.due, b); S.bills.push(b);
      }
    }
    commit('Despesa salva');
  });
}
A.txInfo = id => {
  const t = S.txs.find(x => x.id === id), inc = t.type === 'income';
  const lines = [['Valor', val(t.amount)], ['Data', fmtDate(t.date)], ['Carteira', esc(wallet(t.wallet)?.name || '—')], ...(inc ? [['Tipo', esc(t.kind)], ['Organizado', val(sum(Object.values(t.alloc || {})))]] : [['Categoria', esc(cat(t.cat).name)], ['Pagamento', esc(t.method)], ['Despesa', t.fixed ? 'Fixa' : 'Variável']]), ...(t.note ? [['Observação', esc(t.note)]] : [])];
  sheet(t.name, `<dl>${lines.map(([k, v]) => `<div><dt>${k}</dt><dd>${v}</dd></div>`).join('')}</dl>${inc ? btn('Organizar dinheiro', 'organize', 'spark', 'primary wide', id) : ''}<div class="two">${btn('Editar', 'editTx', 'edit', '', id)}${delBtn('delTx', id)}</div>`);
};
A.editTx = id => { const t = S.txs.find(x => x.id === id); (t.type === 'income' ? incomeForm : expenseForm)(t); };
A.delTx = id => ask('Excluir registro?', 'Saldos, reservas e relatórios serão recalculados.', () => { removeTx(id); commit('Registro excluído'); }, 'Excluir');
A.canInfo = () => {
  const end = monthEnd(ymOf(today()));
  sheet('Ainda pode gastar', `<dl><div><dt>Saldo total</dt><dd>${val(balance())}</dd></div><div><dt>(−) Reservado</dt><dd>${val(reserved())}</dd></div><div><dt>(−) Contas em aberto até ${fmtDate(end)}</dt><dd>${val(pendingUntil(end))}</dd></div><div><dt><b>Resultado</b></dt><dd><b>${val(canSpend())}</b></dd></div></dl>`);
};

/* Contas programadas */
A.addBill = () => billForm();
A.editBill = id => billForm(S.bills.find(b => b.id === id));
function billForm(b) {
  form(b ? 'Editar conta' : 'Programar conta', [
    { name: 'name', label: 'Nome', value: b?.name, req: true, hint: 'Ex.: aluguel, internet, energia' },
    amountField('Valor', b?.amount),
    { ...dateField(b?.due || today(), false, 'Vencimento'), name: 'due' },
    selectField('recur', 'Repetição', list(RECUR), b?.recur || 'monthly'),
    selectField('cat', 'Categoria', catOptions(), b?.cat || 'contas'),
    selectField('wallet', 'Carteira prevista', walletOptions(), b?.wallet),
    selectField('method', 'Forma de pagamento', same(PAY_METHODS), b?.method || 'Boleto'),
    selectField('fixed', 'Tipo', [['1', 'Fixa'], ['0', 'Variável']], b && !b.fixed ? '0' : '1'),
    { name: 'note', label: 'Observação', type: 'textarea', value: b?.note }
  ], d => {
    d.fixed = d.fixed === '1';
    if (!b || b.due !== d.due) d.day = toDate(d.due).getDate();
    if (b) Object.assign(b, d); else S.bills.push({ id: uid(), ...d });
    commit('Conta salva');
  }, 'Salvar', b ? delBtn('delBill', b.id) : '');
}
A.delBill = id => ask('Excluir conta?', 'Os pagamentos já registrados serão mantidos.', () => { S.bills = S.bills.filter(b => b.id !== id); commit('Conta excluída'); }, 'Excluir');
A.pay = id => {
  const b = S.bills.find(x => x.id === id);
  form(`Pagar ${b.name}`, [dateField(today(), true, 'Data do pagamento'), amountField('Valor pago', b.amount), selectField('wallet', 'Pagar com a carteira', walletOptions(), b.wallet)], d => {
    const planned = b.amount;
    b.amount = d.amount; payBill(b, d.wallet, d.date); b.amount = planned;
    commit('Pagamento registrado');
  }, 'Confirmar pagamento');
};

A.planMonth = n => { const next = ymOf(addMonths(UI.planYm + '-01', +n)); if (next >= ymOf(today())) { UI.planYm = next; render(); } };
const plan = ym => S.plans[ym] || (S.plans[ym] = { limit: 0, cats: {} });
A.planLimit = () => form(`Limite de ${monthName(UI.planYm)}`, [{ name: 'amount', label: 'Quanto deseja gastar (0 remove)', type: 'money', value: S.plans[UI.planYm]?.limit }], d => { plan(UI.planYm).limit = d.amount; commit('Planejamento salvo'); });
A.limit = id => {
  const [c, ym] = id.split('|'), manual = S.plans[ym]?.cats?.[c] != null;
  form(cat(c).name, [{ name: 'amount', label: `Orçamento de ${monthName(ym)}`, type: 'money', value: budget(c, ym) }], d => { plan(ym).cats[c] = d.amount; commit('Orçamento salvo'); }, 'Salvar', manual ? btn('Usar valor da organização do salário', 'autoLimit', '', 'ghost', id) : '');
};
A.autoLimit = id => { const [c, ym] = id.split('|'); delete S.plans[ym].cats[c]; commit('Orçamento restaurado'); };
A.pickLimit = ym => form('Limite por categoria', [selectField('cat', 'Categoria', catOptions().filter(([id]) => !isSaving(id))), amountField('Limite')], d => { plan(ym).cats[d.cat] = d.amount; commit('Orçamento salvo'); });

/* Carteiras e transferências */
A.addWallet = () => walletForm();
A.editWallet = id => walletForm(wallet(id));
function walletForm(w) {
  form(w ? 'Editar carteira' : 'Nova carteira', [
    { name: 'name', label: 'Nome', value: w?.name, req: true },
    selectField('type', 'Tipo', list(WALLET_TYPES), w?.type || 'bank'),
    { name: 'initial', label: 'Saldo inicial', type: 'money', value: w?.initial }
  ], d => {
    if (w) Object.assign(w, d); else S.wallets.push({ id: uid(), created: today(), ...d });
    commit('Carteira salva');
  }, 'Salvar', w ? delBtn('delWallet', w.id) : '');
}
A.delWallet = id => {
  if (S.wallets.length === 1) return toast('Mantenha pelo menos uma carteira');
  if (S.txs.some(t => t.wallet === id) || S.transfers.some(t => t.from === id || t.to === id)) return toast('Esta carteira possui movimentações e não pode ser excluída');
  ask('Excluir carteira?', 'O saldo inicial dela deixará de ser contado.', () => {
    S.wallets = S.wallets.filter(w => w.id !== id);
    S.bills.forEach(b => { if (b.wallet === id) b.wallet = S.wallets[0].id; });
    commit('Carteira excluída');
  }, 'Excluir');
};
A.transfer = () => {
  if (S.wallets.length < 2) { toast('Cadastre outra carteira para transferir'); return walletForm(); }
  form('Transferir', [
    selectField('from', 'De', walletOptions(), S.wallets[0].id),
    selectField('to', 'Para', walletOptions(), S.wallets[1].id),
    amountField(), dateField(), { name: 'note', label: 'Observação', type: 'textarea' }
  ], d => {
    if (d.from === d.to) return 'Escolha carteiras diferentes.';
    if (d.amount > balance(d.from)) return `Saldo insuficiente. Disponível: ${money(balance(d.from))}.`;
    S.transfers.push({ id: uid(), ...d }); commit('Transferência concluída');
  }, 'Transferir');
};
A.transferInfo = id => {
  const t = S.transfers.find(x => x.id === id);
  ask('Excluir transferência?', `${wallet(t.from)?.name} → ${wallet(t.to)?.name}: ${money(t.amount)} em ${fmtDate(t.date)}. ${t.note || ''}`, () => { S.transfers = S.transfers.filter(x => x !== t); commit('Transferência excluída'); }, 'Excluir');
};
A.reserve = id => form(cat(id).name, [
  selectField('op', 'Ação', [['1', 'Guardar do saldo disponível'], ['-1', 'Resgatar para o disponível']]), amountField(), dateField()
], d => {
  if (d.op === '1' && d.amount > available()) return `Disponível para guardar: ${money(Math.max(0, available()))}.`;
  if (d.op === '-1' && d.amount > Math.min(pools()[id] || 0, pools(d.date)[id] || 0)) return 'Valor maior que a reserva nessa data.';
  S.adjusts.push({ id: uid(), cat: id, amount: d.amount * +d.op, date: d.date }); commit('Reserva atualizada');
});

/* Metas */
const GOAL_ICONS = ['target', 'phone', 'plane', 'car', 'home', 'piggy', 'book', 'gift', 'game', 'star'];
const iconField = (value, icons) => ({ name: 'icon', label: 'Ícone', type: 'pick', value, options: icons.map(i => [i, icon(i)]) });
A.addGoal = () => goalForm();
A.editGoal = id => goalForm(S.goals.find(g => g.id === id));
function goalForm(g) {
  form(g ? 'Editar meta' : 'Nova meta', [
    { name: 'name', label: 'Nome', value: g?.name, req: true, hint: 'Ex.: comprar um computador' },
    { name: 'target', label: 'Valor desejado', type: 'money', value: g?.target, req: true },
    ...(g ? [] : [{ name: 'initial', label: 'Já guardado (deve estar nas carteiras)', type: 'money' }]),
    { name: 'deadline', label: 'Data desejada', type: 'date', value: g?.deadline },
    iconField(g?.icon || 'target', GOAL_ICONS)
  ], d => {
    const { initial, ...data } = d;
    if (g) Object.assign(g, data);
    else {
      if (initial > Math.max(0, available())) return `O valor guardado supera o disponível (${money(Math.max(0, available()))}). Ajuste o saldo da carteira.`;
      S.goals.push({ id: uid(), ...data, contribs: initial ? [{ date: today(), amount: initial, from: 'free' }] : [] });
    }
    commit('Meta salva');
  }, 'Salvar', g ? delBtn('delGoal', g.id) : '');
}
A.delGoal = id => ask('Excluir meta?', 'O dinheiro guardado nela volta para o saldo disponível. Se você já fez a compra, registre também a despesa.', () => { S.goals = S.goals.filter(g => g.id !== id); commit('Meta excluída'); }, 'Excluir');
A.goalIn = id => {
  const g = S.goals.find(x => x.id === id), p = pools();
  const sources = [['free', `Saldo disponível (${money(Math.max(0, available()))})`], ...Object.entries(p).filter(([, v]) => v > 0).map(([c, v]) => [c, `Reserva ${cat(c).name} (${money(v)})`])];
  form(`Guardar em ${g.name}`, [amountField(), selectField('from', 'Origem', sources), dateField()], d => {
    const max = d.from === 'free' ? Math.max(0, available()) : Math.min(pools()[d.from] || 0, pools(d.date)[d.from] || 0);
    if (d.amount > max) return `Valor disponível nessa origem: ${money(max)}.`;
    g.contribs.push({ date: d.date, amount: d.amount, from: d.from });
    commit(goalSaved(g) >= g.target ? 'Meta concluída! 🎉' : 'Valor guardado');
  });
};
A.goalOut = id => {
  const g = S.goals.find(x => x.id === id);
  form(`Retirar de ${g.name}`, [amountField(), dateField()], d => {
    if (d.amount > Math.min(goalSaved(g), goalSaved(g, d.date))) return 'Valor maior que o guardado nessa data.';
    g.contribs.push({ date: d.date, amount: -d.amount, from: 'free' }); commit('Valor devolvido ao disponível');
  }, 'Retirar');
};

/* Categorias */
const CAT_ICONS = ['home', 'food', 'car', 'bulb', 'game', 'bag', 'phone', 'health', 'book', 'piggy', 'target', 'gift', 'plane', 'paw', 'star', 'dots'];
const COLORS = ['#2878F0', '#8CBBFF', '#38BDF8', '#2DD4BF', '#34D399', '#FBBF24', '#FB923C', '#F472B6', '#A78BFA', '#94A3B8'];
A.addCat = () => catForm();
A.editCat = id => catForm(cat(id));
function catForm(c) {
  form(c ? 'Editar categoria' : 'Nova categoria', [
    { name: 'name', label: 'Nome', value: c?.name, req: true },
    ...(c && !c.custom ? [] : [selectField('group', 'Grupo', list(GROUPS), c?.group || 'want')]),
    iconField(c?.icon || 'star', CAT_ICONS),
    { name: 'color', label: 'Cor', type: 'pick', color: true, value: c?.color || COLORS[0], options: COLORS.map(x => [x, '']) }
  ], d => {
    if (S.categories.some(x => x !== c && x.name.toLowerCase() === d.name.toLowerCase())) return 'Já existe uma categoria com esse nome.';
    if (c) Object.assign(c, d); else S.categories.push({ id: uid(), custom: true, weight: 10, ...d });
    commit('Categoria salva');
  }, 'Salvar', c?.custom ? delBtn('delCat', c.id) : '');
}
A.delCat = id => ask('Excluir categoria?', 'Os registros e valores dela passarão para "Outros".', () => {
  [...S.txs, ...S.bills, ...S.adjusts].forEach(x => { if (x.cat === id) x.cat = 'outros'; });
  const move = o => { if (o && o[id] != null) { o.outros = (o.outros || 0) + o[id]; delete o[id]; } };
  S.txs.forEach(t => move(t.alloc)); Object.values(S.plans).forEach(p => move(p.cats));
  if (isSaving(id)) S.adjusts = S.adjusts.filter(a => a.cat !== 'outros');
  S.goals.forEach(g => g.contribs.forEach(k => { if (k.from === id) k.from = 'free'; }));
  S.categories = S.categories.filter(c => c.id !== id); commit('Categoria excluída');
}, 'Excluir');

/* Perfil e configurações */
let picking = false;
A.editProfile = () => {
  form('Meu perfil', [{ name: 'name', label: 'Nome', value: S.user.name, req: true }], d => { S.user.name = d.name; commit('Perfil salvo'); }, 'Salvar',
    `${btn(S.user.photo ? 'Trocar foto' : 'Escolher foto', 'photo', 'user')}${S.user.photo ? delBtn('delPhoto', '', 'Remover foto') : ''}`);
};
A.photo = () => { picking = true; closeSheet(); $('#photoFile').click(); };
A.delPhoto = () => { S.user.photo = ''; commit('Foto removida'); };
A.restore = () => { picking = true; $('#restoreFile').click(); };
document.addEventListener('change', e => {
  const file = e.target.files?.[0];
  if (e.target.id === 'photoFile' && file) {
    const img = new Image(), url = URL.createObjectURL(file), done = () => URL.revokeObjectURL(url);
    img.onload = () => {
      const c = document.createElement('canvas'), side = Math.min(img.width, img.height);
      c.width = c.height = 256;
      c.getContext('2d').drawImage(img, (img.width - side) / 2, (img.height - side) / 2, side, side, 0, 0, 256, 256);
      S.user.photo = c.toDataURL('image/jpeg', .85); done(); commit('Foto atualizada');
    };
    img.onerror = () => { done(); toast('Imagem inválida'); };
    const r = new FileReader(); r.onload = () => img.src = r.result; r.readAsDataURL(file); e.target.value = '';
  }
  if (e.target.id === 'restoreFile' && file) {
    const r = new FileReader();
    r.onload = () => {
      let d; try { d = JSON.parse(r.result); } catch (x) { }
      let ok = false; try { ok = validState(d); } catch (x) { }
      if (!ok) return toast('Arquivo de backup inválido');
      ask('Restaurar backup?', 'Os dados atuais serão substituídos.', () => { S = d; applySettings(); commit('Backup restaurado'); }, 'Restaurar');
    };
    r.readAsText(file); e.target.value = '';
  }
});

function download(name, mime, content) {
  if (native) { picking = true; return native.export(name, mime, content); }
  const a = document.createElement('a');
  a.href = URL.createObjectURL(new Blob([content], { type: mime })); a.download = name; a.click();
}
A.backup = () => download(`lifinance-backup-${today()}.json`, 'application/json', JSON.stringify(S));
A.export = () => sheet('Exportar relatório', `<p class="muted">Escolha o formato. O PIN não protege arquivos exportados.</p>${btn('Planilha CSV (todas as movimentações)', 'csv', 'grid', 'primary wide')}${btn('Resumo do período em texto', 'txt', 'file', 'wide')}`);
A.csv = () => {
  const q = v => { let s = String(v ?? ''); if (/^[=+\-@\t\r]/.test(s)) s = "'" + s; return `"${s.replace(/"/g, '""')}"`; };
  const num = c => (c / 100).toFixed(2).replace('.', ',');
  const lines = [['Data', 'Tipo', 'Nome', 'Categoria', 'Carteira', 'Valor', 'Observação'], ...allMoves().map(t => t.from ? [t.date, 'Transferência', `${wallet(t.from)?.name} → ${wallet(t.to)?.name}`, '', '', num(t.amount), t.note] : [t.date, t.type === 'income' ? 'Receita' : 'Despesa', t.name, t.type === 'income' ? t.kind : cat(t.cat).name, wallet(t.wallet)?.name, num(t.amount), t.note])];
  closeSheet(); download(`lifinance-${today()}.csv`, 'text/csv', '﻿' + lines.map(l => l.map(q).join(';')).join('\r\n'));
};
A.txt = () => {
  const { a, b } = periodData(), inc = total('income', a, b), exp = total('expense', a, b);
  const lines = ['LI FINANCE - RELATÓRIO', `Período: ${fmtDate(a)} a ${fmtDate(b)}`, '', `Receitas: ${money(inc)}`, `Despesas: ${money(exp)}`, `Resultado: ${money(inc - exp)}`, `Saldo atual: ${money(balance())}`, `Reservado: ${money(reserved())}`, '', 'GASTOS POR CATEGORIA', ...Object.entries(byCategory(a, b)).map(([id, v]) => `${cat(id).name}: ${money(v)}`), '', 'METAS', ...S.goals.map(g => `${g.name}: ${money(goalSaved(g))} de ${money(g.target)}`)];
  closeSheet(); download(`lifinance-relatorio-${today()}.txt`, 'text/plain', lines.join('\n'));
};

function applySettings() {
  const light = S.settings.theme === 'light';
  document.documentElement.dataset.theme = S.settings.theme;
  native?.bars(light ? '#F4F7FC' : '#080B10', light);
  native?.secure(!!S.settings.secure);
}
const flip = key => { S.settings[key] = !S.settings[key]; save(); applySettings(); render(); };
A.hide = () => flip('hide');
A.secure = () => flip('secure');
A.notify = () => { if (!S.settings.notify) native?.askNotifications(); flip('notify'); };
A.theme = () => { S.settings.theme = S.settings.theme === 'dark' ? 'light' : 'dark'; save(); applySettings(); render(); };
A.currency = () => form('Moeda', [selectField('currency', 'Moeda (apenas o símbolo muda, sem conversão)', [['BRL', 'Real (BRL)'], ['USD', 'Dólar (USD)'], ['EUR', 'Euro (EUR)'], ['GBP', 'Libra (GBP)']], S.settings.currency)], d => { S.settings.currency = d.currency; commit('Moeda atualizada'); });
A.daysBefore = () => form('Avisar com antecedência', [selectField('days', 'Dias antes do vencimento', [1, 2, 3, 5, 7].map(n => [String(n), n + ' dia(s)']), String(S.settings.daysBefore))], d => { S.settings.daysBefore = +d.days; commit('Salvo'); });
A.wipe = () => ask('Apagar todos os dados?', 'Não é possível desfazer. Faça um backup antes.', () => { S = blank(); UI.page = 'home'; applySettings(); commit('Dados apagados'); }, 'Apagar');

/* PIN */
const hash = s => { let h = 2166136261; for (const c of 'li:' + s) h = Math.imul(h ^ c.charCodeAt(0), 16777619); return (h >>> 0).toString(36); };
const pinField = (name, label) => ({ name, label, type: 'password', mode: 'numeric', req: true, hint: '4 a 8 dígitos' });
A.pin = () => {
  if (S.settings.pin) return form('Desativar PIN', [pinField('pin', 'PIN atual')], d => { if (hash(d.pin) !== S.settings.pin) return 'PIN incorreto.'; S.settings.pin = ''; commit('PIN desativado'); }, 'Desativar');
  form('Criar PIN', [pinField('pin', 'Novo PIN'), pinField('again', 'Repita o PIN')], d => {
    if (!/^\d{4,8}$/.test(d.pin)) return 'Use de 4 a 8 números.';
    if (d.pin !== d.again) return 'Os PINs não são iguais.';
    S.settings.pin = hash(d.pin); commit('PIN ativado. Guarde-o: não há recuperação.');
  });
};
function lock() {
  if (!S.settings.pin) return;
  $('#lock').innerHTML = `<img src="logo.svg" alt=""><h2>Digite seu PIN</h2><input id="pinInput" type="password" inputmode="numeric" maxlength="8" autocomplete="off">${btn('Desbloquear', 'unlock', 'lock', 'primary')}`;
  $('#lock').className = 'on';
}
A.unlock = () => {
  if (hash($('#pinInput').value) !== S.settings.pin) return toast('PIN incorreto');
  $('#lock').className = ''; $('#lock').innerHTML = '';
};

A.mode = m => { UI.mode = m; UI.ref = today(); render(); };
A.period = n => { UI.ref = shiftRef(UI.mode, UI.ref, +n); render(); };
A.filter = f => { UI.filter = f; UI.limit = 30; render(); };
A.more = () => { UI.limit += 30; render(); };

document.addEventListener('click', e => {
  const el = e.target.closest('[data-a]');
  if (el && !el.disabled) A[el.dataset.a]?.(el.dataset.id);
});
document.addEventListener('keydown', e => {
  if (e.key !== 'Enter') return;
  if (e.target.id === 'pinInput') A.unlock();
  else if (e.target.matches('[role=button]')) e.target.click();
});
document.addEventListener('visibilitychange', () => {
  if (document.hidden) { if (!picking) lock(); }
  else { picking = false; if (!$('#sheet').className) render(); }
});
window.appBack = () => {
  if ($('#lock').className) return false;
  if ($('#sheet').className) { closeSheet(); return true; }
  if (UI.page !== 'home' && S.user.name) { A.go(PARENT[UI.page] || 'home'); return true; }
  return false;
};

load(); applySettings(); render(); lock(); syncReminders();
