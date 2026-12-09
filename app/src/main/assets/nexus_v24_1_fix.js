/* REVOX STUDIOS V24.1 — robust button wiring, Arabic shell labels, bidi + layout fixes. */
(()=>{
  'use strict';
  const $=(s,r=document)=>r.querySelector(s),$$=(s,r=document)=>[...r.querySelectorAll(s)];
  const notes={
    dev:'وضع التطوير مفعّل: اختصارات المشاريع ومختبر البرمجة جاهزان.',
    game:'وضع الألعاب مفعّل: مركز الألعاب وسجل الجلسات جاهزان.',
    files:'وضع الملفات مفعّل: ذكاء الملفات جاهز للاستخدام.',
    creative:'وضع الإبداع مفعّل: الملاحظات والمهام والخزنة جاهزة.'
  };
  const highlight={dev:['notes','tasks'],game:['stats'],files:['vault'],creative:['notes','tasks','vault']};
  const safeLog=m=>{try{if(typeof log==='function')log(m)}catch(_){}};
  const openModule=id=>{
    try{
      if(typeof modules==='object'&&typeof modules[id]==='function'){modules[id]();return true}
      if(typeof modal==='function')modal('الوحدة غير متاحة','<p class="hint">هذه الوحدة غير متوفرة في هذا الإصدار.</p>','ريفوكس');
    }catch(e){
      console.error('NEXUS module error',id,e);
      if(typeof modal==='function')modal('تعذّر فتح الوحدة','<p class="warning">حدث خطأ أثناء فتح الوحدة. جرّب مرة أخرى.</p>','ريفوكس');
    }
    return false;
  };
  const setMode=mode=>{
    if(!notes[mode])return;
    $$('.worktile').forEach(t=>{const on=t.dataset.mode===mode;t.classList.toggle('selected',on);t.setAttribute('aria-pressed',String(on))});
    const n=$('#modeNote');if(n)n.textContent=notes[mode];
    $$('.quick').forEach(q=>q.classList.toggle('nx241-hint',(highlight[mode]||[]).includes(q.dataset.module)));
    try{localStorage.setItem('nx2_v241_mode',mode)}catch(_){}
    safeLog('تغيير وضع العمل: '+mode);
  };
  // One delegated, capture-phase handler: works even if per-element bindings were lost or the DOM was moved.
  document.addEventListener('click',e=>{
    const t=e.target&&e.target.closest?e.target.closest('.worktile,.quick[data-module],.module[data-module],.arrow'):null;
    if(!t)return;
    if(t.classList.contains('worktile')){e.preventDefault();e.stopImmediatePropagation();setMode(t.dataset.mode);return}
    if(t.classList.contains('arrow')){const card=t.closest('[data-module]');if(card){e.preventDefault();e.stopImmediatePropagation();openModule(card.dataset.module)}return}
    e.preventDefault();e.stopImmediatePropagation();openModule(t.dataset.module);
  },true);
  // Ensure every launch tile is a real button for touch/keyboard.
  $$('.worktile,.quick').forEach(b=>{if(!b.getAttribute('type'))b.setAttribute('type','button')});
  // Restore last chosen mode.
  let saved=null;try{saved=localStorage.getItem('nx2_v241_mode')}catch(_){}
  setMode(notes[saved]?saved:'dev');

  // Arabic labels for the V17 shell (mobile nav, sidebar, headings).
  const map={
    'Home':'الرئيسية','Work':'العمل','Projects':'المشاريع','Tools':'الأدوات','Activity':'النشاط',
    'Overview':'نظرة عامة','Workspace':'مساحة العمل','Code Editor':'محرر الشيفرة','Terminal':'الطرفية','Security Lab':'مختبر الأمن',
    'Project Scanner':'فاحص المشاريع','Build & Publish':'البناء والنشر','All Modules':'كل الوحدات','Extensions & Data':'الإضافات والبيانات',
    'DEVELOPMENT':'التطوير','ENGINEERING':'الهندسة','LOCAL CORE ONLINE':'النواة المحلية متصلة','Device workspace active':'مساحة عمل الجهاز نشطة',
    'WORKSPACE':'مساحة العمل','OVERVIEW':'نظرة عامة','PROJECT CENTER':'مركز المشاريع','BUILD & PUBLISH':'البناء والنشر','MODULE LIBRARY':'مكتبة الوحدات','ACTIVITY LOG':'سجل النشاط','EXTENSIONS & DATA':'الإضافات والبيانات',
    'FUTURISTIC DEV OS':'نظام التطوير المستقبلي',
    'Build something':'ابنِ شيئاً','extraordinary.':'استثنائياً.',
    'Your development command environment. Projects, code, diagnostics and release tools in one workspace.':'بيئة قيادة التطوير الخاصة بك: المشاريع والشيفرة والتشخيص وأدوات الإصدار في مكان واحد.',
    '＋ New Project':'＋ مشروع جديد','Open Code Editor ↗':'فتح محرر الشيفرة ↗',
    'LOCAL PROJECTS':'المشاريع المحلية','Saved on this device':'محفوظة على هذا الجهاز','MODULES':'الوحدات','Available tools':'الأدوات المتاحة','RECENT ACTIVITY':'النشاط الأخير','Recorded actions':'إجراءات مسجّلة','CORE STATUS':'حالة النواة','Local-first mode':'وضع محلي أولاً','● ONLINE':'● يعمل',
    'QUICK ACCESS':'وصول سريع','Launch workspace':'تشغيل مساحة العمل','CORE MODULES':'الوحدات الأساسية',
    'Code Editor':'محرر الشيفرة','Project Center':'مركز المشاريع','Release Center':'مركز الإصدار','Files & source projects':'الملفات ومشاريع المصدر','Local source inspection':'فحص المصدر محلياً','Google Play preparation':'التحضير لـ Google Play',
    'RECENT FILES':'الملفات الأخيرة','Project activity':'نشاط المشاريع','Open project center →':'فتح مركز المشاريع ←',
    'No local projects yet. Create your first project to get started.':'لا توجد مشاريع محلية بعد. أنشئ مشروعك الأول للبدء.',
    'Your project workspace is empty. Use New Project to add source files.':'مساحة مشاريعك فارغة. استخدم «مشروع جديد» لإضافة ملفات.',
    'PERSONAL DEVELOPMENT SPACE':'مساحة التطوير الشخصية','Choose a work mode and launch your existing tools.':'اختر وضع العمل وشغّل أدواتك.',
    'Open Developer Workbench ↗':'فتح منصة المطوّر ↗','Manage Project Files ↗':'إدارة ملفات المشروع ↗',
    'PROJECT FILE SYSTEM':'نظام ملفات المشاريع','Create, import, edit and export your source files locally.':'أنشئ ملفات المصدر واستوردها وحرّرها وصدّرها محلياً.',
    'LOCAL STORAGE':'التخزين المحلي','Ready':'جاهز','＋ Create project':'＋ إنشاء مشروع','⇧ Import / manage files':'⇧ استيراد / إدارة الملفات','⌘ Open editor':'⌘ فتح المحرر',
    "Project files are stored locally in this app's web storage. Export important work as a backup.":'تُحفظ ملفات المشاريع محلياً داخل التطبيق. صدّر أعمالك المهمة كنسخة احتياطية.',
    'ANDROID RELEASE PIPELINE':'مسار إصدار أندرويد','Prepare your Android project for a real build and Google Play review.':'جهّز مشروع أندرويد لبناء فعلي ولمراجعة Google Play.',
    'RELEASE':'الإصدار','Readiness checklist · Signing · Privacy · Store listing':'قائمة الجاهزية · التوقيع · الخصوصية · صفحة المتجر','Open checklist ↗':'فتح القائمة ↗',
    '01 / Validate':'١ / التحقق','02 / Prepare':'٢ / التحضير','03 / Build':'٣ / البناء',
    'Inspect source, permissions and configuration.':'افحص المصدر والأذونات والإعدادات.','Open Project Scanner':'فتح فاحص المشاريع',
    'Review package identity, privacy and declarations.':'راجع هوية الحزمة والخصوصية والإقرارات.','Release checklist':'قائمة الإصدار',
    'Use Android Studio and Gradle to produce a signed AAB.':'استخدم Android Studio وGradle لإنتاج AAB موقّع.','Build is not performed inside this WebView.':'لا يتم البناء داخل هذه الواجهة.',
    'FULL TOOL LIBRARY':'مكتبة الأدوات الكاملة','All original REVOX STUDIOS modules remain available here.':'جميع وحدات REVOX STUDIOS الأصلية متاحة هنا.','LIBRARY':'المكتبة',
    'LOCAL EVENT HISTORY':'سجل الأحداث المحلي','Review the activity already recorded by REVOX STUDIOS.':'راجع النشاط المسجّل في REVOX STUDIOS.',
    'PERSONALIZATION & STORAGE':'التخصيص والتخزين','Manage local shortcuts, personal metrics and privacy information.':'أدِر الاختصارات المحلية والمقاييس الشخصية والخصوصية.',
    'Search tools and actions':'ابحث في الأدوات والإجراءات','Filter modules...':'تصفية الوحدات...'
  };
  const skip=n=>!!(n&&n.closest&&n.closest('.nx-dlg-host,input,textarea,select,code,pre,.terminal,.codearea,iframe,script,style'));
  const tr=v=>map[v]||null;
  const run=root=>{
    const w=document.createTreeWalker(root,NodeFilter.SHOW_TEXT);let n;const todo=[];
    while((n=w.nextNode()))todo.push(n);
    todo.forEach(n=>{if(skip(n.parentElement))return;const raw=n.nodeValue,t=raw.trim();if(!t)return;const a=tr(t);if(a)n.nodeValue=raw.replace(t,a)});
    $$('[placeholder],[aria-label],[title]',root.nodeType===1?root:document).forEach(el=>{for(const k of ['placeholder','aria-label','title']){const v=el.getAttribute(k),a=v&&tr(v);if(a)el.setAttribute(k,a)}});
  };
  const shell=$('#nx17Shell')||document.body;
  const wb=$$('.nx17-workbench-shortcuts button');if(wb[0])wb[0].textContent='فتح منصة المطوّر ↗';if(wb[1])wb[1].textContent='إدارة ملفات المشروع ↗';
  run(shell);
  let busy=false;
  new MutationObserver(()=>{if(busy)return;busy=true;requestAnimationFrame(()=>{try{run(shell)}finally{busy=false}})}).observe(shell,{subtree:true,childList:true,characterData:true});
  // Arabic activity timestamps.
  try{if(typeof renderLogs==='function')renderLogs()}catch(_){}
  document.documentElement.dataset.nexusFix='24.1';
})();
