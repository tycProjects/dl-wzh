/* REVOX STUDIOS — Local AI Assistant (no API key)
   Tries WebLLM (on-device) when WebGPU is available.
   Falls back to enhanced rule-based Arabic assistant otherwise.
   First model download needs internet; afterwards works offline from cache.
*/
(function () {
  'use strict';

  const $ = (s, r = document) => r.querySelector(s);
  const esc = s => String(s == null ? '' : s).replace(/[&<>"']/g, c =>
    ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

  const STATE = {
    status: 'idle',
    onlineStatus: 'not-configured',          // idle | checking | loading | ready | error | unsupported
    engine: null,
    progress: 0,
    lastError: null,
    modelId: 'Phi-3-mini-4k-instruct-q4f16_1-MLC',
    onlineEndpoint: '' // HTTPS proxy only; provider secret stays on the server
  };

  // ---------- Fallback local intelligence (always available) ----------
  const KB = [
    { k: ['مرحبا', 'السلام', 'هلا', 'اهلا', 'مرحباً'], a: 'مرحباً بك في REVOX STUDIOS. أنا المساعد المحلي. كيف أقدر أساعدك اليوم؟' },
    { k: ['مهام', 'مهمة', 'task', 'todo'], a: 'يمكنك فتح أداة المهام من قسم الأدوات أو اكتب «افتح المهام». سجّل مهامك وتابع إنجازك محلياً.' },
    { k: ['ملاحظات', 'ملاحظة', 'notes'], a: 'أداة الملاحظات تحفظ كل شيء على جهازك فقط. افتحها من الأدوات أو اكتب «افتح الملاحظات».' },
    { k: ['عادات', 'عادة', 'habits'], a: 'مصفوفة العادات تساعدك على تتبع السلاسل اليومية. كل البيانات تبقى محلية.' },
    { k: ['تركيز', 'بومودورو', 'focus', 'مؤقت'], a: 'مفاعل التركيز يوفر مؤقت عمل/استراحة مع سجل الجلسات. مثالي للدراسة والعمل العميق.' },
    { k: ['كود', 'برمجة', 'code', 'محرر'], a: 'يوجد محرر كود ومعاينة مباشرة داخل التطبيق. افتح «مختبر البرمجة» أو «منصة المطوّر» من الأدوات.' },
    { k: ['apk', 'أندرويد', 'بناء'], a: 'استوديو APK هنا للمتابعة والقوائم فقط، ولا يبني حزم APK تلقائياً. استخدم Android Studio للبناء الفعلي.' },
    { k: ['نسخ', 'احتياطي', 'backup', 'تصدير'], a: 'من الإعدادات يمكنك تصدير نسخة JSON كاملة من بياناتك المحلية، أو استعادتها لاحقاً.' },
    { k: ['خصوصية', 'بيانات', 'امن'], a: 'كل بياناتك تُحفظ محلياً على الجهاز. لا يتم إرسال ملاحظاتك أو مهامك إلى أي خادم.' },
    { k: ['مساعدة', 'help', 'اساعد', 'ماذا تستطيع'], a: 'أستطيع فتح الأدوات، شرح الميزات، تلخيص وضعك الحالي، واقتراح تنظيم يومك. جرب: «افتح المهام»، «ملخص اليوم»، «نصيحة».' },
    { k: ['ملخص', 'اليوم', 'وضع'], a: null }, // dynamic
    { k: ['نصيحة', 'اقتراح', 'نصيحه'], a: 'نصيحة سريعة: ابدأ بمهمة واحدة صغيرة، شغّل مؤقت التركيز 25 دقيقة، ثم سجّل العادة. التقدم الصغير اليومي يصنع الفرق.' },
    { k: ['شكرا', 'شكراً', 'مشكور'], a: 'العفو! موجود دائماً داخل REVOX STUDIOS.' },
    { k: ['من انت', 'من أنت', 'تعريف'], a: 'أنا المساعد المحلي لـ REVOX STUDIOS. أعمل على جهازك قدر الإمكان بدون الحاجة لمفاتيح خارجية.' }
  ];

  function localReply(text) {
    const t = (text || '').toLowerCase().replace(/[أإآ]/g, 'ا').replace(/ى/g, 'ي').replace(/ة/g, 'ه');
    for (const row of KB) {
      if (row.k.some(k => t.includes(k))) {
        if (row.a === null && row.k[0] === 'ملخص') return buildDailySummary();
        return row.a;
      }
    }
    // simple intent open
    if (/افتح|شغل|فتح/.test(t)) {
      if (/مهام/.test(t)) return 'جاري توجيهك إلى المهام… (استخدم قائمة الأدوات إن لم يفتح تلقائياً)';
      if (/ملاحظات/.test(t)) return 'جاري توجيهك إلى الملاحظات…';
      if (/تركيز|مؤقت/.test(t)) return 'جاري توجيهك إلى مفاعل التركيز…';
      if (/إعدادات/.test(t)) return 'افتح الإعدادات من الشريط السفلي أو زر الترس.';
    }
    return 'فهمت سؤالك. حالياً أعمل بالوضع المحلي السريع. يمكنك سؤالي عن: المهام، الملاحظات، العادات، التركيز، البرمجة، النسخ الاحتياطي، أو اكتب «مساعدة».';
  }

  function buildDailySummary() {
    try {
      const tasks = JSON.parse(localStorage.getItem('nx2_tasks') || '[]');
      const notes = JSON.parse(localStorage.getItem('nx2_notes') || '[]');
      const done = tasks.filter(x => x.done).length;
      return `ملخص سريع: لديك ${tasks.length} مهمة (${done} منجزة) و ${notes.length} ملاحظة محفوظة محلياً. استمر!`;
    } catch {
      return 'ملخص سريع: بياناتك محفوظة محلياً. افتح لوحة الإحصائيات لرؤية التفاصيل.';
    }
  }

  // ---------- WebLLM loader (optional, progressive) ----------
  async function tryInitWebLLM(onProgress) {
    if (!navigator.gpu) {
      STATE.status = 'unsupported';
      STATE.lastError = 'WebGPU غير متوفر على هذا الجهاز';
      return false;
    }
    STATE.status = 'loading';
    try {
      // Dynamic import of WebLLM from CDN (needs internet first time)
      const webllm = await import('https://esm.run/@mlc-ai/web-llm');
      const engine = new webllm.MLCEngine();
      engine.setInitProgressCallback(p => {
        STATE.progress = Math.round((p.progress || 0) * 100);
        if (typeof onProgress === 'function') onProgress(STATE.progress, p.text || '');
      });
      await engine.reload(STATE.modelId);
      STATE.engine = engine;
      STATE.status = 'ready';
      STATE.progress = 100;
      return true;
    } catch (err) {
      STATE.status = 'error';
      STATE.lastError = String(err && err.message ? err.message : err);
      STATE.engine = null;
      console.warn('[REVOX AI] WebLLM failed, using local fallback:', err);
      return false;
    }
  }

  function readOnlineEndpoint() {
    try { return String(localStorage.getItem('revox_ai_proxy_url') || '').trim(); } catch (_) { return ''; }
  }
  function validProxyUrl(value) {
    try { const u = new URL(value); return u.protocol === 'https:' && !u.username && !u.password; } catch (_) { return false; }
  }
  async function onlineReply(prompt) {
    const endpoint = readOnlineEndpoint();
    if (!endpoint || !validProxyUrl(endpoint)) { STATE.onlineStatus = 'not-configured'; return null; }
    STATE.onlineStatus = 'connecting';
    const controller = typeof AbortController !== 'undefined' ? new AbortController() : null;
    const timer = controller ? setTimeout(() => controller.abort(), 25000) : null;
    try {
      const response = await fetch(endpoint, {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ messages: [
          { role: 'system', content: 'أنت مساعد REVOX STUDIOS. أجب بوضوح وباختصار باللغة التي يستخدمها المستخدم.' },
          { role: 'user', content: prompt }
        ], max_tokens: 500 }),
        signal: controller ? controller.signal : undefined
      });
      if (!response.ok) throw new Error('HTTP ' + response.status);
      const data = await response.json();
      const content = data?.choices?.[0]?.message?.content || data?.output_text || data?.reply;
      if (typeof content !== 'string' || !content.trim()) throw new Error('Empty AI response');
      STATE.onlineStatus = 'ready';
      return content.trim();
    } catch (err) {
      STATE.onlineStatus = 'error';
      STATE.lastError = String(err && err.message ? err.message : err);
      console.warn('[REVOX AI] Online proxy unavailable; continuing locally.', err);
      return null;
    } finally { if (timer) clearTimeout(timer); }
  }

  async function chat(userText, onProgress) {
    const prompt = String(userText || '').trim();
    if (!prompt) return 'اكتب سؤالك أو أمرك.';

    // Prefer on-device model if ready
    if (STATE.status === 'ready' && STATE.engine) {
      try {
        const messages = [
          { role: 'system', content: 'أنت مساعد عربي مفيد داخل تطبيق REVOX STUDIOS. أجب باختصار ووضوح. التطبيق يعمل محلياً ويحتوي أدوات للمهام والملاحظات والعادات والتركيز والبرمجة.' },
          { role: 'user', content: prompt }
        ];
        const reply = await STATE.engine.chat.completions.create({
          messages,
          temperature: 0.7,
          max_tokens: 256
        });
        const content = reply?.choices?.[0]?.message?.content;
        if (content) return content.trim();
      } catch (e) {
        console.warn('[REVOX AI] generation failed', e);
      }
    }

    // Online provider proxy is optional. No provider API key is stored in the app.
    const remote = await onlineReply(prompt);
    if (remote) return remote;

    // Always-available local fallback
    return localReply(prompt);
  }

  // ---------- UI helper ----------
  function openAIPanel() {
    const body = `
      <div class="toolbox">
        <h3>المساعد المحلي</h3>
        <p class="hint">نظام هجين: نموذج محلي عند دعم WebGPU، أو خادم HTTPS اختياري، ثم مساعد محلي احتياطي. مفتاح مزود الذكاء الاصطناعي لا يوضع داخل التطبيق.</p>
        <div id="rxAiStatus" class="hint">الحالة: ${esc(statusLabel())}</div>
        <div class="toolbox" style="margin-top:10px"><b>الوضع الهجين عبر الإنترنت</b><p class="hint">أدخل رابط خادم وسيط HTTPS متوافقاً مع OpenAI. لا تضع مفتاح API هنا؛ يجب حفظه في الخادم فقط.</p><input class="field" id="rxAiEndpoint" type="url" inputmode="url" placeholder="https://your-secure-server.example/v1/chat/completions" style="width:100%"><button class="action" id="rxAiSaveEndpoint" type="button">حفظ رابط الخادم</button><small class="hint" id="rxAiOnlineStatus">الحالة: غير مهيأ</small></div>
        <div id="rxAiProgress" class="hint" style="display:none"></div>
        <textarea class="field" id="rxAiInput" rows="3" placeholder="اسألني أي شيء عن التطبيق أو اطلب مساعدة..." style="width:100%;margin-top:10px"></textarea>
        <div style="display:flex;gap:8px;margin-top:10px;flex-wrap:wrap">
          <button class="primary" id="rxAiSend">إرسال</button>
          <button class="action" id="rxAiLoad">تحميل النموذج المحلي</button>
        </div>
        <div id="rxAiChat" style="margin-top:14px;max-height:240px;overflow:auto;font-size:14px;line-height:1.6"></div>
      </div>`;
    if (typeof modal === 'function') {
      modal('المساعد الذكي المحلي', body, 'REVOX AI');
    } else {
      alert('واجهة المودال غير متاحة');
      return;
    }

    const statusEl = $('#rxAiStatus');
    const progEl = $('#rxAiProgress');
    const chatEl = $('#rxAiChat');
    const input = $('#rxAiInput');
    const endpointInput = $('#rxAiEndpoint');
    if (endpointInput) endpointInput.value = readOnlineEndpoint();
    const onlineLabel = $('#rxAiOnlineStatus');
    if (onlineLabel) onlineLabel.textContent = 'الحالة: ' + (STATE.onlineStatus === 'ready' ? 'متصل' : 'غير مهيأ');
    $('#rxAiSaveEndpoint').onclick = () => { const value = endpointInput.value.trim(); if (value && !validProxyUrl(value)) { if (onlineLabel) onlineLabel.textContent = 'يجب استخدام رابط HTTPS صالح دون بيانات دخول.'; return; } try { if (value) localStorage.setItem('revox_ai_proxy_url', value); else localStorage.removeItem('revox_ai_proxy_url'); STATE.onlineEndpoint = value; if (onlineLabel) onlineLabel.textContent = value ? 'تم حفظ الرابط؛ سيُختبر عند إرسال رسالة.' : 'تم تعطيل الاتصال عبر الإنترنت.'; } catch (_) { if (onlineLabel) onlineLabel.textContent = 'تعذر حفظ الإعداد على هذا الجهاز.'; } }; 

    function addBubble(who, text) {
      const div = document.createElement('div');
      div.style.margin = '8px 0';
      div.innerHTML = `<b style="color:${who === 'أنت' ? '#59e6ed' : '#9d7cff'}">${esc(who)}:</b> ${esc(text)}`;
      chatEl.appendChild(div);
      chatEl.scrollTop = chatEl.scrollHeight;
    }

    $('#rxAiSend').onclick = async () => {
      const q = input.value.trim();
      if (!q) return;
      input.value = '';
      addBubble('أنت', q);
      addBubble('المساعد', '...');
      const reply = await chat(q);
      chatEl.lastChild.innerHTML = `<b style="color:#9d7cff">المساعد:</b> ${esc(reply)}`;
    };

    $('#rxAiLoad').onclick = async () => {
      progEl.style.display = 'block';
      progEl.textContent = 'جاري التحضير...';
      statusEl.textContent = 'الحالة: جاري التحميل';
      const ok = await tryInitWebLLM((p, text) => {
        progEl.textContent = `التقدم: ${p}% ${text || ''}`;
      });
      statusEl.textContent = 'الحالة: ' + statusLabel();
      if (ok) {
        progEl.textContent = 'النموذج جاهز ويعمل محلياً';
        if (typeof notify === 'function') notify('النموذج المحلي جاهز', 'success');
      } else {
        progEl.textContent = 'تعذر تحميل النموذج. سيتم استخدام المساعد السريع المحلي. ' + (STATE.lastError || '');
        if (typeof notify === 'function') notify('المساعد السريع مفعّل', 'error');
      }
    };

    input.onkeydown = e => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); $('#rxAiSend').click(); } };
  }

  function statusLabel() {
    const m = {
      idle: 'جاهز (الوضع السريع)',
      checking: 'جاري الفحص...',
      loading: 'جاري تحميل النموذج...',
      ready: 'النموذج المحلي جاهز',
      error: 'خطأ — الوضع السريع مفعّل',
      unsupported: 'الجهاز لا يدعم WebGPU — الوضع السريع'
    };
    return m[STATE.status] || STATE.status;
  }

  // Public API
  window.REVOX_AI = {
    chat,
    configureOnline: value => { if (value && !validProxyUrl(value)) throw new Error('HTTPS endpoint required'); if (value) localStorage.setItem('revox_ai_proxy_url', value); else localStorage.removeItem('revox_ai_proxy_url'); },
    open: openAIPanel,
    tryLoad: tryInitWebLLM,
    getStatus: () => ({ ...STATE, statusLabel: statusLabel() })
  };

  // Register into modules if possible
  function registerModule() {
    if (typeof modules === 'object' && modules) {
      modules.localAI = openAIPanel;
      modules.ai = openAIPanel;
    }
  }
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', registerModule);
  } else {
    registerModule();
  }

  // Soft auto-check (does not download yet)
  setTimeout(() => {
    if (!navigator.gpu) STATE.status = 'unsupported';
  }, 800);
})();
