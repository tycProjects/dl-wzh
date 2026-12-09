/* REVOX STUDIOS V17.0 — FUTURISTIC DEV OS shell. Preserves V1–V16 modules and local data. */
(() => {
  'use strict';
  const $ = (selector, root=document) => root.querySelector(selector);
  const esc = value => String(value ?? '').replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const read = (key, fallback) => { try { return JSON.parse(localStorage.getItem(key)) ?? fallback; } catch { return fallback; } };
  const launch = id => {
    if (typeof modules === 'undefined' || typeof modules[id] !== 'function') {
      if (typeof modal === 'function') modal('الأداة غير متاحة', `<p class="hint">الأداة ${esc(id)} غير متوفرة في هذا الإصدار.</p>`, 'ريفوكس');
      return;
    }
    try { modules[id](); }
    catch (error) { console.error('NEXUS module error:', id, error); if (typeof modal === 'function') modal('تعذّر فتح الأداة', `<p class="warning">تعذّر فتح ${esc(id)}. راجع سجل النشاط وحاول مجدداً.</p>`, 'ريفوكس'); }
  };

  const addToolCard = (id,title,description,symbol,color,category) => {
    const grid=$('#modules .modules');
    if(!grid || grid.querySelector(`[data-module="${id}"]`)) return;
    const card=document.createElement('article');
    card.className='module nx17-tool-card'; card.dataset.module=id;
    card.innerHTML=`<div class="module-icon ${color}">${symbol}</div><div><h3>${esc(title)}</h3><p>${esc(description)}</p><small>${esc(category)}</small></div><button class="arrow" type="button" aria-label="Open ${esc(title)}">↗</button>`;
    card.addEventListener('click',()=>launch(id));
    grid.append(card);
  };

  const main = $('#top');
  if (!main || $('#nx17Shell')) return;
  const workspace = $('#workspace');
  const tools = $('#modules');
  const activity = $('#activity');
  const addons = $('#addonsPanel');
  const dashboard = [...main.querySelectorAll('section.panel')].find(section => section.querySelector('#taskCount'));
  if (!workspace || !tools || !activity) return;

  const oldHeader = $('body > .topbar');
  const oldHero = $('.hero', main);
  const oldAurora = $('#auroraStudio');
  const oldStats = $('.stats', main);
  const oldFooter = $('footer', main);
  const oldBottom = $('.bottomnav:not(.nx31-nav)');
  [oldHeader, oldHero, oldAurora, oldStats, oldFooter, oldBottom].forEach(node => { if (node) node.classList.add('nx17-retired'); });

  const shell = document.createElement('div');
  shell.id = 'nx17Shell';
  shell.innerHTML = `
    <header class="nx17-topbar">
      <button class="nx17-brand" type="button" data-page="overview" aria-label="الصفحة الرئيسية"><span class="nx17-logo">R<span>X</span></span><span><b>REVOX STUDIOS</b><small>FUTURISTIC DEV OS <i class="nx17-live"></i></small></span></button>
      <div class="nx17-breadcrumb"><span>مساحة العمل</span><b id="nx17PageTitle">نظرة عامة</b></div>
      <div class="nx17-top-actions"><label class="nx17-search"><span>⌕</span><input id="nx17GlobalSearch" type="search" placeholder="ابحث في الأدوات والإجراءات" autocomplete="off"></label><button class="nx17-icon-btn" id="nx17Theme" type="button" aria-label="تبديل المظهر">◐</button><button class="nx17-avatar" id="nx17Settings" type="button" aria-label="الإعدادات">RX</button></div>
    </header>
    <div class="nx17-frame">
      <aside class="nx17-sidebar" aria-label="التنقل الجانبي">
        <div class="nx17-side-caption">التطوير</div>
        <button class="nx17-nav active" data-page="overview"><span>◈</span>نظرة عامة</button>
        <button class="nx17-nav" data-page="workspace"><span>▣</span>مساحة العمل</button>
        <button class="nx17-nav" data-page="projects"><span>▤</span>المشاريع</button>
        <button class="nx17-nav" data-action="editor"><span>⌘</span>محرر الشيفرة <small>V16</small></button>
        <button class="nx17-nav" data-action="terminal"><span>›_</span>الطرفية</button>
        <div class="nx17-side-caption">الهندسة</div>
        <button class="nx17-nav" data-action="cyber"><span>⬡</span>مختبر الأمن</button>
        <button class="nx17-nav" data-action="scanner"><span>⌕</span>فاحص المشاريع</button>
        <button class="nx17-nav" data-page="build"><span>⇧</span>البناء والنشر</button>
        <button class="nx17-nav" data-page="modules"><span>▦</span>كل الوحدات</button>
        <div class="nx17-side-spacer"></div>
        <button class="nx17-nav" data-page="activity"><span>◷</span>النشاط</button>
        <button class="nx17-nav" data-page="extensions"><span>⚙</span>الإضافات والبيانات</button>
        <div class="nx17-side-status"><i></i><span><b>النواة المحلية متصلة</b><small>مساحة عمل الجهاز نشطة</small></span></div>
      </aside>
      <main class="nx17-content" id="nx17Content">
        <section class="nx17-view active" data-view="overview">
          <div class="nx17-welcome"><div><div class="nx17-kicker"><i></i> REVOX CORE / SYSTEM READY</div><h1>ابنِ شيئاً<br><em>استثنائياً.</em></h1><p>بيئة قيادة التطوير الخاصة بك: المشاريع والشيفرة والتشخيص وأدوات الإصدار في مكان واحد.</p><div class="nx17-welcome-actions"><button class="nx17-primary" data-action="new-project">＋ مشروع جديد</button><button class="nx17-secondary" data-action="editor">فتح محرر الشيفرة ↗</button></div></div><div class="nx17-reactor" aria-hidden="true"><div class="nx17-reactor-ring ring-a"></div><div class="nx17-reactor-ring ring-b"></div><div class="nx17-reactor-core">RX<small>CORE 17</small></div><span class="nx17-reactor-dot dot-a"></span><span class="nx17-reactor-dot dot-b"></span></div></div>
          <div class="nx17-metric-grid"><article class="nx17-metric"><small>المشاريع المحلية</small><b id="nx17ProjectCount">0</b><span>محفوظة على هذا الجهاز</span></article><article class="nx17-metric"><small>الوحدات</small><b id="nx17ModuleCount">0</b><span>الأدوات المتاحة</span></article><article class="nx17-metric"><small>النشاط الأخير</small><b id="nx17ActivityCount">0</b><span>إجراءات مسجّلة</span></article><article class="nx17-metric"><small>حالة النواة</small><b class="nx17-status-good">● يعمل</b><span>وضع محلي أولاً</span></article></div>
          <div class="nx17-section-heading"><div><small>وصول سريع</small><h2>تشغيل مساحة العمل</h2></div><span>الوحدات الأساسية</span></div>
          <div class="nx17-launch-grid">
            <button data-action="editor"><span class="nx17-launch-icon cyan">⌘</span><b>محرر الشيفرة</b><small>HTML · CSS · JS</small><i>↗</i></button>
            <button data-action="new-project"><span class="nx17-launch-icon violet">▤</span><b>مركز المشاريع</b><small>الملفات ومشاريع المصدر</small><i>↗</i></button>
            <button data-action="scanner"><span class="nx17-launch-icon green">⌕</span><b>فاحص المشاريع</b><small>فحص المصدر محلياً</small><i>↗</i></button>
            <button data-action="build"><span class="nx17-launch-icon amber">⇧</span><b>مركز الإصدار</b><small>التحضير لـ Google Play</small><i>↗</i></button>
          </div>
          <div class="nx17-section-heading"><div><small>الملفات الأخيرة</small><h2>نشاط المشاريع</h2></div><button class="nx17-link" data-page="projects">فتح مركز المشاريع ←</button></div>
          <div class="nx17-recent" id="nx17RecentProjects"><p class="nx17-empty">لا توجد مشاريع محلية بعد. أنشئ مشروعك الأول للبدء.</p></div>
        </section>
        <section class="nx17-view" data-view="workspace"><div class="nx17-page-head"><div><small>مساحة التطوير الشخصية</small><h1>مساحة العمل</h1><p>اختر وضع العمل وشغّل أدواتك.</p></div><span class="nx17-page-mark">01 / 08</span></div><div id="nx17WorkspaceMount"></div><div class="nx17-workbench-shortcuts"><button data-action="editor">فتح منصة المطوّر ↗</button><button data-action="new-project">إدارة ملفات المشروع ↗</button></div></section>
        <section class="nx17-view" data-view="projects"><div class="nx17-page-head"><div><small>نظام ملفات المشاريع</small><h1>المشاريع</h1><p>أنشئ ملفات المصدر واستوردها وحرّرها وصدّرها محلياً.</p></div><button class="nx17-primary" data-action="new-project">＋ مشروع جديد</button></div><div class="nx17-project-summary"><span>التخزين المحلي</span><b id="nx17ProjectStorage">جاهز</b></div><div class="nx17-project-tools"><button data-action="new-project">＋ إنشاء مشروع</button><button data-action="new-project">⇧ استيراد / إدارة الملفات</button><button data-action="editor">⌘ فتح المحرر</button></div><div id="nx17ProjectPreview" class="nx17-project-list"></div><p class="nx17-note">تُحفظ ملفات المشاريع محلياً داخل التطبيق. صدّر أعمالك المهمة كنسخة احتياطية.</p></section>
        <section class="nx17-view" data-view="build"><div class="nx17-page-head"><div><small>مسار إصدار أندرويد</small><h1>البناء والنشر</h1><p>جهّز مشروع أندرويد لبناء فعلي ولمراجعة Google Play.</p></div><span class="nx17-page-mark">الإصدار</span></div><div class="nx17-build-banner"><span>⇧</span><div><b>مركز الإصدار</b><small>قائمة الجاهزية · التوقيع · الخصوصية · صفحة المتجر</small></div><button class="nx17-primary" data-action="build">فتح القائمة ↗</button></div><div class="nx17-build-grid"><article><b>١ / التحقق</b><p>افحص المصدر والأذونات والإعدادات.</p><button data-action="scanner">فتح فاحص المشاريع</button></article><article><b>٢ / التحضير</b><p>راجع هوية الحزمة والخصوصية والإقرارات.</p><button data-action="build">قائمة الإصدار</button></article><article><b>٣ / البناء</b><p>استخدم Android Studio وGradle لإنتاج AAB موقّع.</p><small>لا يتم البناء داخل هذه الواجهة.</small></article></div></section>
        <section class="nx17-view" data-view="modules"><div class="nx17-page-head"><div><small>مكتبة الأدوات الكاملة</small><h1>كل الوحدات</h1><p>جميع وحدات REVOX STUDIOS الأصلية متاحة هنا.</p></div><span class="nx17-page-mark">المكتبة</span></div><div class="nx17-filter-row"><input id="nx17ModuleFilter" type="search" placeholder="تصفية الوحدات..."><span id="nx17FilterCount"></span></div><div id="nx17ModulesMount"></div></section>
        <section class="nx17-view" data-view="activity"><div class="nx17-page-head"><div><small>سجل الأحداث المحلي</small><h1>النشاط</h1><p>راجع النشاط المسجّل في REVOX STUDIOS.</p></div></div><div id="nx17ActivityMount"></div></section>
        <section class="nx17-view" data-view="extensions"><div class="nx17-page-head"><div><small>التخصيص والتخزين</small><h1>الإضافات والبيانات</h1><p>أدِر الاختصارات المحلية والمقاييس الشخصية والخصوصية.</p></div></div><div id="nx17ExtensionsMount"></div></section>
      </main>
    </div>
    <nav class="nx17-mobile-nav" aria-label="التنقل للجوال"><button class="active" data-page="overview"><span>◈</span><small>الرئيسية</small></button><button data-page="workspace"><span>▣</span><small>العمل</small></button><button data-page="projects"><span>▤</span><small>المشاريع</small></button><button data-page="modules"><span>▦</span><small>الأدوات</small></button><button data-page="activity"><span>◷</span><small>النشاط</small></button></nav>
  `;
  main.prepend(shell);
  addToolCard('projectScanner','PROJECT SCANNER','Inspect selected source files locally for common configuration and code-risk patterns.','⌕','green','LOCAL SOURCE ANALYSIS');
  addToolCard('autoFixer','AUTO CODE FIXER','Review common code warnings and preview limited safe cleanup.','✧','violet','DEVELOPER ASSIST');
  addToolCard('pluginStore','NEXUS EXTENSION CENTER','Open built-in tools and workspace shortcuts. No silent plugin downloads.','▧','cyan','BUILT-IN EXTENSIONS');

  // Reuse the actual V16 sections and their existing handlers rather than cloning or replacing them.
  $('#nx17WorkspaceMount').append(workspace);
  $('#nx17ModulesMount').append(tools);
  $('#nx17ActivityMount').append(activity);
  if (addons) $('#nx17ExtensionsMount').append(addons);
  if (dashboard) $('#nx17ExtensionsMount').append(dashboard);

  const viewNames = {overview:'نظرة عامة',workspace:'مساحة العمل',projects:'مركز المشاريع',build:'البناء والنشر',modules:'استوديو الأدوات',activity:'سجل النشاط',extensions:'الإضافات والبيانات'};
  const showPage = page => {
    if (!viewNames[page]) page='overview';
    document.querySelectorAll('.nx17-view').forEach(view => view.classList.toggle('active', view.dataset.view===page));
    document.querySelectorAll('[data-page]').forEach(button => button.classList.toggle('active', button.dataset.page===page));
    $('#nx17PageTitle').textContent=viewNames[page];
    $('#nx17Content').scrollTop=0;
    if (page==='overview'||page==='projects') refreshProjects();
    if (page==='modules') refreshModuleCount();
    if (page==='activity') refreshActivity();
    if (location.hash !== '#'+page) location.hash=page;
  };
  const actionMap = {
    editor:()=>launch('codeWorkbench'), 'new-project':()=>launch('projectManager'), terminal:()=>launch('terminal'),
    cyber:()=>launch('cyber'), scanner:()=>launch('projectScanner'), build:()=>launch('releaseCenter')
  };
  document.addEventListener('click', event => {
    const pageButton=event.target.closest('[data-page]');
    if (pageButton && shell.contains(pageButton)) { showPage(pageButton.dataset.page); return; }
    const actionButton=event.target.closest('[data-action]');
    if (actionButton && shell.contains(actionButton)) {
      const action=actionButton.dataset.action;
      if (action==='build') { showPage('build'); launch('releaseCenter'); }
      else if (actionMap[action]) actionMap[action]();
    }
  });

  function refreshProjects(){
    const projects=read('nx2_nx16_projects',[]);
    const recent=$('#nx17RecentProjects'), list=$('#nx17ProjectPreview');
    $('#nx17ProjectCount').textContent=projects.length;
    $('#nx17ProjectStorage').textContent=projects.length+' ملفات محفوظة';
    const markup=projects.slice(0,5).map(project=>`<div class="nx17-project-row"><span>▤</span><div><b>${esc(project.name)}</b><small>${esc(project.kind)} · ${new Date(project.updated||Date.now()).toLocaleDateString()}</small></div><strong>${(project.content||'').length.toLocaleString()} حرف</strong></div>`).join('');
    if(recent) recent.innerHTML=markup||'<p class="nx17-empty">لا توجد مشاريع محلية بعد. أنشئ مشروعك الأول للبدء.</p>';
    if(list) list.innerHTML=markup||'<p class="nx17-empty">مساحة مشاريعك فارغة. استخدم «مشروع جديد» لإضافة ملفات.</p>';
  }
  function refreshModuleCount(){
    const count=$('#modules .modules')?.querySelectorAll('[data-module]').length||0;
    $('#nx17ModuleCount').textContent=count;
    $('#nx17FilterCount').textContent=count+' أداة';
  }
  function refreshActivity(){
    const rows=read('nx15_usage',[]);
    $('#nx17ActivityCount').textContent=rows.length;
    const host=$('#nx17ActivityMount');
    if(!host)return;
  }
  refreshProjects(); refreshModuleCount(); refreshActivity();
  const filter=$('#nx17ModuleFilter');
  if(filter) filter.addEventListener('input',()=>{
    const query=filter.value.trim().toLowerCase();
    const cards=[...$('#modules .modules').querySelectorAll('[data-module]')];
    cards.forEach(card=>card.hidden=!!query&&!card.textContent.toLowerCase().includes(query));
    $('#nx17FilterCount').textContent=cards.filter(card=>!card.hidden).length+' معروضة';
  });
  const search=$('#nx17GlobalSearch');
  if(search) search.addEventListener('keydown',event=>{
    if(event.key==='Enter'){showPage('modules');filter.value=search.value;filter.dispatchEvent(new Event('input'));filter.focus();}
  });
  // Theme control is bound by the V17.1 interaction patch to avoid duplicate toggles.
  document.querySelectorAll('.nx17-nav[data-action]').forEach(button=>button.addEventListener('click',()=>{
    document.querySelectorAll('.nx17-nav').forEach(item=>item.classList.remove('active'));button.classList.add('active');
  }));
  showPage(location.hash.slice(1)||'overview');
})();
