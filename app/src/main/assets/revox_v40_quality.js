/* REVOX STUDIOS V40 — local quality center and runtime self-checks. */
(function () {
  'use strict';
  const esc = value => String(value == null ? '' : value).replace(/[&<>"']/g, ch => ({ '&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;' }[ch]));
  const $ = (selector, root) => (root || document).querySelector(selector);
  const count = selector => document.querySelectorAll(selector).length;

  function collect() {
    const checks = [];
    const add = (name, ok, detail, level) => checks.push({ name, ok: !!ok, detail: String(detail || ''), level: level || (ok ? 'ok' : 'warn') });
    const ids = Array.from(document.querySelectorAll('[id]')).map(el => el.id).filter(Boolean);
    const duplicates = ids.filter((id, index) => ids.indexOf(id) !== index);
    add('معرّفات الواجهة', duplicates.length === 0, duplicates.length ? 'مكررة: ' + Array.from(new Set(duplicates)).join('، ') : ids.length + ' معرّف دون تكرار');

    const scripts = Array.from(document.scripts).filter(s => s.src);
    const missingScripts = scripts.filter(s => !s.src || !s.getAttribute('src'));
    add('ملفات JavaScript', missingScripts.length === 0 && scripts.length > 0, scripts.length + ' ملفاً مرتبطاً بالصفحة');

    let storageOK = false;
    try {
      const key = '__revox_v40_probe__';
      localStorage.setItem(key, 'ok');
      storageOK = localStorage.getItem(key) === 'ok';
      localStorage.removeItem(key);
    } catch (_) { storageOK = false; }
    add('التخزين المحلي', storageOK, storageOK ? localStorage.length + ' عنصراً محفوظاً' : 'تعذّرت الكتابة أو القراءة من التخزين');

    const registry = window.NEXUS_V32 && Array.isArray(window.NEXUS_V32.tools) ? window.NEXUS_V32.tools : [];
    const missingHandlers = registry.filter(item => !Array.isArray(item) || !window.__revoxModuleExists || !window.__revoxModuleExists(item[0]));
    add('سجل الأدوات', registry.length > 0 && missingHandlers.length === 0, registry.length + ' أداة في الفهرس' + (missingHandlers.length ? ' · تحقق من ' + missingHandlers.length + ' مدخل' : ' · جميع المداخل مرتبطة بوظائف'));

    const images = Array.from(document.images);
    const brokenImages = images.filter(img => img.complete && img.naturalWidth === 0);
    add('صور الواجهة', brokenImages.length === 0, images.length + ' صورة ظاهرة/مضمّنة' + (brokenImages.length ? ' · صور لم تُحمّل: ' + brokenImages.length : ''));

    const runtimeErrors = window.NexusRuntime && typeof window.NexusRuntime.getRecentErrors === 'function' ? window.NexusRuntime.getRecentErrors() : [];
    add('أخطاء JavaScript المسجلة', runtimeErrors.length === 0, runtimeErrors.length ? runtimeErrors.length + ' خطأ في جلسة التشغيل الحالية' : 'لا توجد أخطاء مسجلة في هذه الجلسة', runtimeErrors.length ? 'warn' : 'ok');

    const reduced = !!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)').matches);
    add('إعدادات الحركة', true, reduced ? 'النظام يفضّل تقليل الحركة' : 'يمكن استخدام إعدادات الحركة داخل التطبيق');
    add('وضع الأداء الخفيف', !!(window.RX_PERF && window.RX_PERF.lite && window.RX_PERF.lite()), window.RX_PERF && window.RX_PERF.lite && window.RX_PERF.lite() ? 'مفعّل' : 'غير مفعّل');

    return {
      app: 'REVOX STUDIOS', version: '40.0', generatedAt: new Date().toISOString(),
      summary: { total: checks.length, passed: checks.filter(x => x.ok).length, warnings: checks.filter(x => !x.ok).length },
      checks,
      runtime: { online: !!navigator.onLine, visibility: document.visibilityState, language: navigator.language || 'unknown', platform: navigator.platform || 'unknown', viewport: { width: innerWidth, height: innerHeight } },
      assets: { scripts: scripts.length, stylesheets: count('link[rel="stylesheet"]'), images: images.length },
      recentErrors: runtimeErrors
    };
  }

  function open() {
    const report = collect();
    const rows = report.checks.map(item => '<div class="rv40-check"><span class="rv40-state ' + (item.ok ? 'ok' : 'warn') + '">' + (item.ok ? '✓' : '!') + '</span><div><b>' + esc(item.name) + '</b><small>' + esc(item.detail) + '</small></div></div>').join('');
    modal('مركز جودة REVOX 40.0',
      '<div class="rv40-summary"><div><b>' + report.summary.passed + '/' + report.summary.total + '</b><small>فحوص ناجحة</small></div><div><b>' + report.summary.warnings + '</b><small>تنبيهات تحتاج مراجعة</small></div></div>' +
      '<div class="toolbox"><div class="section-head"><h3>فحص التطبيق المحلي</h3><button type="button" class="textbtn" id="rv40Refresh">إعادة الفحص</button></div><div class="rv40-list">' + rows + '</div><p class="hint">هذه اختبارات تشخيصية داخل التطبيق وليست اختباراً كاملاً لكل تفاعل أو قياساً لأداء الجهاز.</p></div>' +
      '<div class="toolbox"><h3>تقرير الجودة</h3><p class="hint">يحتوي التقرير على نتائج الفحص ومعلومات عامة عن بيئة التشغيل، ولا يتضمن محتوى ملاحظاتك أو ملفاتك.</p><button type="button" class="action" id="rv40Export">تصدير تقرير JSON</button><p class="hint" id="rv40Msg" aria-live="polite"></p></div>', 'تشخيص محلي');
    const refresh = $('#rv40Refresh');
    if (refresh) refresh.onclick = open;
    const exportButton = $('#rv40Export');
    if (exportButton) exportButton.onclick = () => {
      try {
        const blob = new Blob([JSON.stringify(collect(), null, 2)], { type: 'application/json' });
        const url = URL.createObjectURL(blob);
        const link = document.createElement('a');
        link.href = url; link.download = 'revox-studios-v40-quality-report.json';
        document.body.appendChild(link); link.click(); link.remove();
        setTimeout(() => URL.revokeObjectURL(url), 2000);
        $('#rv40Msg').textContent = 'تم تجهيز التقرير محلياً.';
      } catch (_) { $('#rv40Msg').textContent = 'تعذّر إنشاء التقرير في بيئة التشغيل الحالية.'; }
    };
  }

  function boot() {
    if (typeof modules !== 'undefined') {
      modules.qualityCenter = open;
      window.__revoxModuleExists = id => typeof modules[id] === 'function';
    }
    const api = window.NEXUS_V32;
    if (api && Array.isArray(api.tools)) {
      const item = ['qualityCenter', '◈', 'sec', 'مركز جودة REVOX', 'فحص الواجهة والتخزين وسجل الأخطاء وتصدير تقرير تشخيص محلي.', 'الجودة'];
      const index = api.tools.findIndex(row => row && row[0] === 'qualityCenter');
      if (index >= 0) api.tools[index] = item; else api.tools.push(item);
      if (typeof api.render === 'function') api.render();
    }
  }
  if (document.readyState === 'complete') setTimeout(boot, 700);
  else window.addEventListener('load', () => setTimeout(boot, 700), { once: true });
})();
