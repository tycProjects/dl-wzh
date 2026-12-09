/* REVOX STUDIOS V41 — visual system repair, safer diagnostics, and practical local tools. */
(function () {
  'use strict';
  const $ = (s, r = document) => r.querySelector(s);
  const esc = v => String(v == null ? '' : v).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const read = (k, d) => { try { const v = localStorage.getItem('revox_v41_' + k); return v == null ? d : JSON.parse(v); } catch (_) { return d; } };
  const write = (k, v) => { try { localStorage.setItem('revox_v41_' + k, JSON.stringify(v)); return true; } catch (_) { return false; } };
  const notify = msg => { if (typeof window.notify === 'function') window.notify(msg); else { const el = $('#rx41Status'); if (el) el.textContent = msg; } };
  function copyText(value) {
    if (navigator.clipboard && navigator.clipboard.writeText) return navigator.clipboard.writeText(value).then(() => true).catch(() => fallbackCopy(value));
    return Promise.resolve(fallbackCopy(value));
  }
  function fallbackCopy(value) {
    const t = document.createElement('textarea'); t.value = value; t.setAttribute('readonly', ''); t.style.position = 'fixed'; t.style.opacity = '0'; document.body.appendChild(t); t.select();
    let ok = false; try { ok = document.execCommand('copy'); } catch (_) {} t.remove(); return ok;
  }
  function card(id, icon, name, desc, group) {
    const grid = $('.modules'); if (!grid || grid.querySelector('[data-module="' + id + '"]')) return;
    const el = document.createElement('article'); el.className = 'module rx41-module'; el.dataset.module = id;
    el.innerHTML = '<div class="rx41-tool-icon" aria-hidden="true">' + icon + '</div><div><h3>' + name + '</h3><p>' + desc + '</p><small>' + group + '</small></div><button class="arrow" type="button" aria-label="فتح ' + name + '">←</button>';
    el.addEventListener('click', () => { if (window.modules && typeof window.modules[id] === 'function') window.modules[id](); }); grid.appendChild(el);
  }
  function openModal(title, html, key) {
    if (typeof window.modal !== 'function') return;
    window.modal(title, html, 'REVOX STUDIOS · ' + key.toUpperCase());
    const m = $('#modal'); if (m) { m.classList.add('rx41-modal'); m.dataset.rx41Module = key; }
  }

  // Wrap existing module entry points so every module screen receives its own visual identity.
  function skinExistingModules() {
    const registry = window.modules;
    if (!registry || registry.__rx41Wrapped) return;
    Object.keys(registry).forEach(key => {
      if (typeof registry[key] !== 'function' || key.startsWith('__')) return;
      const original = registry[key];
      registry[key] = function (...args) {
        const result = original.apply(this, args);
        const modal = $('#modal'); if (modal && modal.classList.contains('show')) { modal.classList.add('rx41-modal'); modal.dataset.rx41Module = key; }
        return result;
      };
    });
    Object.defineProperty(registry, '__rx41Wrapped', { value: true, configurable: true });
  }

  // JSON Studio: parse, validate, format, minify and copy. All processing stays on-device.
  function jsonStudio() {
    openModal('استوديو JSON', '<section class="rx41-hero"><span>⌘</span><div><b>JSON WORKBENCH</b><small>تنسيق وفحص البيانات محلياً</small></div></section><div class="toolbox rx41-toolbox"><label class="rx41-label" for="rx41Json">محتوى JSON</label><textarea id="rx41Json" class="field rx41-editor" rows="11" spellcheck="false" placeholder="{\n  &quot;name&quot;: &quot;REVOX&quot;\n}"></textarea><div class="rx41-actions"><button class="primary" id="rx41JsonCheck">تحقق</button><button class="action" id="rx41JsonFormat">تنسيق</button><button class="action" id="rx41JsonMinify">ضغط</button><button class="action" id="rx41JsonCopy">نسخ</button><button class="action" id="rx41JsonSample">مثال</button></div><p class="rx41-status" id="rx41JsonStatus" aria-live="polite">أدخل JSON ثم اختر العملية.</p></div><div class="toolbox"><h3>ماذا يفعل؟</h3><p class="hint">يتحقق من البنية ويعرض أخطاء التحليل، أو يعيد تنسيق البيانات. لا يرسل النص إلى أي خادم.</p></div>', 'json');
    const input = $('#rx41Json'), status = $('#rx41JsonStatus'); if (!input) return;
    const parse = () => { try { return { ok: true, value: JSON.parse(input.value) }; } catch (e) { return { ok: false, error: e.message }; } };
    $('#rx41JsonCheck').onclick = () => { const r = parse(); status.textContent = r.ok ? '✓ JSON صحيح ويمكن قراءته.' : '✕ خطأ: ' + r.error; status.dataset.state = r.ok ? 'ok' : 'error'; };
    $('#rx41JsonFormat').onclick = () => { const r = parse(); if (!r.ok) { status.textContent = '✕ ' + r.error; status.dataset.state = 'error'; return; } input.value = JSON.stringify(r.value, null, 2); status.textContent = '✓ تم تنسيق JSON.'; status.dataset.state = 'ok'; };
    $('#rx41JsonMinify').onclick = () => { const r = parse(); if (!r.ok) { status.textContent = '✕ ' + r.error; status.dataset.state = 'error'; return; } input.value = JSON.stringify(r.value); status.textContent = '✓ تم ضغط JSON.'; status.dataset.state = 'ok'; };
    $('#rx41JsonCopy').onclick = () => copyText(input.value).then(ok => { status.textContent = ok ? 'تم نسخ النص.' : 'تعذر النسخ في هذا المتصفح.'; });
    $('#rx41JsonSample').onclick = () => { input.value = JSON.stringify({ app: 'REVOX STUDIOS', version: '41.0', local: true, tools: ['JSON Studio', 'Text Toolkit', 'Color Lab'] }, null, 2); status.textContent = 'تم إدراج مثال قابل للتعديل.'; };
    input.value = read('jsonDraft', ''); input.addEventListener('input', () => write('jsonDraft', input.value));
  }

  // Text Toolkit: counts and common transformations without losing the original until applied.
  function textToolkit() {
    openModal('أدوات النصوص', '<section class="rx41-hero"><span>文</span><div><b>TEXT TOOLKIT</b><small>تحليل النص وتنظيفه بسرعة</small></div></section><div class="toolbox rx41-toolbox"><textarea id="rx41Text" class="field rx41-editor" rows="9" placeholder="اكتب أو الصق النص هنا..."></textarea><div class="rx41-metrics"><div><b id="rx41Chars">0</b><small>حرف</small></div><div><b id="rx41Words">0</b><small>كلمة</small></div><div><b id="rx41Lines">0</b><small>سطر</small></div></div><div class="rx41-actions"><button class="action" data-rx41-text="trim">إزالة المسافات الزائدة</button><button class="action" data-rx41-text="lines">ترتيب الأسطر</button><button class="action" data-rx41-text="upper">أحرف كبيرة</button><button class="action" data-rx41-text="lower">أحرف صغيرة</button><button class="action" data-rx41-text="copy">نسخ</button><button class="action" data-rx41-text="clear">مسح</button></div><p class="rx41-status" id="rx41TextStatus" aria-live="polite">الإحصائيات تتحدث تلقائياً.</p></div>', 'text');
    const t = $('#rx41Text'); if (!t) return; t.value = read('textDraft', '');
    const update = () => { const v = t.value; $('#rx41Chars').textContent = [...v].length; $('#rx41Words').textContent = (v.trim().match(/\S+/g) || []).length; $('#rx41Lines').textContent = v ? v.split(/\r\n|\r|\n/).length : 0; write('textDraft', v); };
    t.addEventListener('input', update); update();
    document.querySelectorAll('[data-rx41-text]').forEach(b => b.onclick = () => { const v = t.value; switch (b.dataset.rx41Text) { case 'trim': t.value = v.split(/\r\n|\r|\n/).map(x => x.trim().replace(/\s+/g, ' ')).filter(Boolean).join('\n'); break; case 'lines': t.value = v.split(/\r\n|\r|\n/).map(x => x.trim()).filter(Boolean).sort((a,b) => a.localeCompare(b)).join('\n'); break; case 'upper': t.value = v.toLocaleUpperCase(); break; case 'lower': t.value = v.toLocaleLowerCase(); break; case 'copy': copyText(v).then(ok => $('#rx41TextStatus').textContent = ok ? 'تم نسخ النص.' : 'تعذر النسخ.'); return; case 'clear': t.value = ''; break; } update(); $('#rx41TextStatus').textContent = 'تم تطبيق العملية.'; });
  }

  // Color Lab: accessible palette preview and a persistent app accent.
  function colorLab() {
    const colors = ['#8B5CF6','#22D3EE','#10B981','#F97316','#EC4899','#3B82F6','#EAB308','#F43F5E'];
    openModal('مختبر الألوان', '<section class="rx41-hero"><span>◉</span><div><b>COLOR LAB</b><small>لوحة ألوان ومعاينة مباشرة</small></div></section><div class="toolbox rx41-toolbox"><div class="rx41-color-preview" id="rx41ColorPreview"><b>REVOX</b><small>معاينة لون الواجهة</small></div><div class="rx41-swatches" id="rx41Swatches">' + colors.map(c => '<button type="button" class="rx41-swatch" data-color="' + c + '" style="--swatch:' + c + '" aria-label="اختيار ' + c + '"></button>').join('') + '</div><label class="rx41-label" for="rx41CustomColor">لون مخصص</label><input type="color" id="rx41CustomColor" class="rx41-color-input"><div class="rx41-actions"><button class="primary" id="rx41ApplyColor">تطبيق لون الواجهة</button><button class="action" id="rx41CopyColor">نسخ HEX</button><button class="action" id="rx41ResetColor">إعادة الضبط</button></div><p class="rx41-status" id="rx41ColorStatus" aria-live="polite"></p></div><div class="toolbox"><h3>ملاحظة التباين</h3><p class="hint">اختر لوناً واضحاً على الخلفية الداكنة. هذه معاينة بصرية وليست شهادة امتثال كاملة لإمكانية الوصول.</p></div>', 'color');
    let selected = read('accent', '#8B5CF6'); const preview = $('#rx41ColorPreview'), custom = $('#rx41CustomColor');
    const choose = c => { selected = c; custom.value = c; preview.style.setProperty('--preview-accent', c); $('#rx41ColorStatus').textContent = 'اللون المحدد: ' + c; };
    $('#rx41Swatches').addEventListener('click', e => { const b = e.target.closest('[data-color]'); if (b) choose(b.dataset.color); });
    custom.addEventListener('input', () => choose(custom.value));
    $('#rx41ApplyColor').onclick = () => { document.documentElement.style.setProperty('--rx41-user-accent', selected); write('accent', selected); $('#rx41ColorStatus').textContent = 'تم حفظ لون الواجهة على هذا الجهاز.'; };
    $('#rx41CopyColor').onclick = () => copyText(selected).then(ok => $('#rx41ColorStatus').textContent = ok ? 'تم نسخ ' + selected : 'تعذر النسخ.');
    $('#rx41ResetColor').onclick = () => { selected = '#8B5CF6'; document.documentElement.style.removeProperty('--rx41-user-accent'); write('accent', selected); choose(selected); $('#rx41ColorStatus').textContent = 'تمت إعادة اللون الافتراضي.'; };
    choose(selected);
  }

  function qualityCenter() {
    const ids = [...document.querySelectorAll('[id]')].map(x => x.id);
    const duplicates = [...new Set(ids.filter((x,i) => ids.indexOf(x) !== i))];
    const scripts = [...document.scripts].filter(s => s.getAttribute('src'));
    const emptyScripts = [...document.scripts].filter(s => s.hasAttribute('src') && !s.getAttribute('src').trim());
    const missingHandlers = [...document.querySelectorAll('.module[data-module]')].filter(x => !window.modules || typeof window.modules[x.dataset.module] !== 'function').map(x => x.dataset.module);
    let storageOK = false; try { const k='__rx41_probe__'; localStorage.setItem(k,'1'); storageOK=localStorage.getItem(k)==='1'; localStorage.removeItem(k); } catch (_) {}
    const images = [...document.images], brokenImages = images.filter(x => x.complete && x.naturalWidth === 0);
    const errors = window.NexusRuntime && typeof window.NexusRuntime.getRecentErrors === 'function' ? window.NexusRuntime.getRecentErrors() : [];
    const checks = [
      ['معرّفات HTML', duplicates.length === 0, duplicates.length ? 'مكررة: ' + duplicates.join('، ') : ids.length + ' معرّف دون تكرار'],
      ['روابط JavaScript', scripts.length > 0 && emptyScripts.length === 0, scripts.length + ' ملفاً مرتبطاً؛ لا يمكن تأكيد تحميل كل ملف من DOM وحده'],
      ['وظائف بطاقات الأدوات', missingHandlers.length === 0, missingHandlers.length ? 'وظائف غير موجودة: ' + missingHandlers.join('، ') : 'كل البطاقات الظاهرة مرتبطة بوظائف'],
      ['التخزين المحلي', storageOK, storageOK ? 'قراءة وكتابة ناجحتان' : 'التخزين غير متاح'],
      ['صور الواجهة', brokenImages.length === 0, brokenImages.length ? brokenImages.length + ' صورة لم تُحمّل' : images.length + ' صورة دون أخطاء تحميل مسجلة'],
      ['أخطاء التشغيل المسجلة', errors.length === 0, errors.length ? errors.length + ' خطأ مسجل في الجلسة الحالية' : 'لا توجد أخطاء مسجلة'],
      ['دعم تقليل الحركة', !!(window.matchMedia && window.matchMedia('(prefers-reduced-motion: reduce)')), 'دعم إعداد النظام لتقليل الحركة'],
      ['تصدير الملفات', !!(window.Blob && window.URL && URL.createObjectURL), 'إمكانية إنشاء ملف تقرير محلي']
    ];
    const passed = checks.filter(x => x[1]).length;
    const html = '<div class="rx41-summary"><div><b>' + passed + '/' + checks.length + '</b><small>فحوص ناجحة</small></div><div><b>' + (checks.length-passed) + '</b><small>تنبيهات</small></div></div><div class="toolbox"><div class="section-head"><h3>فحص الواجهة</h3><button class="textbtn" id="rx41Rescan">إعادة الفحص</button></div><div class="rx41-quality-list">' + checks.map(x => '<div class="rx41-quality-row"><b class="' + (x[1]?'good':'warning') + '">' + (x[1]?'✓':'!') + '</b><span><strong>' + esc(x[0]) + '</strong><small>' + esc(x[2]) + '</small></span></div>').join('') + '</div><p class="hint">الفحص محلي ومحدود؛ لا يثبت سلامة كل وظيفة ولا يقيس سرعة الجهاز أو يبني APK.</p><button class="primary" id="rx41Export">تصدير تقرير JSON</button><p class="rx41-status" id="rx41QualityStatus" aria-live="polite"></p></div>';
    openModal('مركز الجودة والإصلاح', html, 'quality');
    $('#rx41Rescan').onclick = qualityCenter;
    $('#rx41Export').onclick = () => { try { const data = { app:'REVOX STUDIOS', version:'41.0', createdAt:new Date().toISOString(), summary:{passed,total:checks.length}, checks:checks.map(x=>({name:x[0],ok:x[1],detail:x[2]})), runtime:{language:navigator.language,viewport:{width:innerWidth,height:innerHeight}}, recentErrors:errors }; const a=document.createElement('a'), url=URL.createObjectURL(new Blob([JSON.stringify(data,null,2)],{type:'application/json'})); a.href=url; a.download='revox-v41-quality-report.json'; a.click(); setTimeout(()=>URL.revokeObjectURL(url),1500); $('#rx41QualityStatus').textContent='تم تجهيز التقرير محلياً.'; } catch (_) { $('#rx41QualityStatus').textContent='تعذر إنشاء التقرير.'; } };
  }

  function boot() {
    skinExistingModules();
    if (window.modules) {
      window.modules.jsonStudio = jsonStudio;
      window.modules.textToolkit = textToolkit;
      window.modules.colorLab = colorLab;
      window.modules.qualityCenter = qualityCenter;
    }
    card('jsonStudio','{ }','استوديو JSON','تحقق من JSON ونسّقه واضغطه وانسخه.','أدوات المطور');
    card('textToolkit','T','أدوات النصوص','عدّ الكلمات ونظّف النص ورتّب الأسطر.','أدوات الكتابة');
    card('colorLab','◉','مختبر الألوان','أنشئ لوحة ألوان وخصص لون الواجهة.','التصميم');
    card('qualityCenter','✓','مركز الجودة','افحص البطاقات والتخزين والأخطاء المسجلة.','الصيانة');
    const totalCards = document.querySelectorAll('.modules [data-module]').length; const stat = $('.stats div:nth-child(2) b'); if (stat) stat.textContent = totalCards + ' أداة'; const chip = $('#modules .chip'); if (chip) chip.textContent = totalCards + ' أداة';
    const accent = read('accent', null); if (accent && /^#[0-9a-f]{6}$/i.test(accent)) document.documentElement.style.setProperty('--rx41-user-accent', accent);
    const brand = $('.brand sup'); if (brand) brand.textContent = 'V41';
    const footerVersion = document.querySelector('footer > span:last-child'); if (footerVersion) footerVersion.textContent = 'V41';
    const title = $('title'); if (title) title.textContent = 'REVOX STUDIOS V41 — Local Creator Workspace';
    const modal = $('#modal'); if (modal) { const closeBtn = $('#closeModal'); if (closeBtn) closeBtn.addEventListener('click', () => { modal.classList.remove('rx41-modal'); delete modal.dataset.rx41Module; }); }
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', () => setTimeout(boot, 900), { once:true }); else setTimeout(boot, 900);
})();
