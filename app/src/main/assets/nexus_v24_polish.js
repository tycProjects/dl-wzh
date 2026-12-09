/* REVOX STUDIOS V24.0 — Arabic UX polish, keyboard navigation, and resilient interactions. */
(()=>{
  'use strict';
  const $=(s,r=document)=>r.querySelector(s), $$=(s,r=document)=>[...r.querySelectorAll(s)];
  const phrases={
    'Quick Search':'البحث السريع','Search for a tool or feature...':'ابحث عن أداة أو ميزة...','Search for a tool...':'ابحث عن أداة...','No results found.':'لم يتم العثور على نتائج.','No results found':'لم يتم العثور على نتائج',
    'Start Challenge':'ابدأ التحدي','Press Start to watch the sequence.':'اضغط على ابدأ لمشاهدة التسلسل.','Your Achievements':'إنجازاتك','Your Projects':'مشاريعك','Build Checklist':'قائمة التحقق للبناء',
    'In development':'قيد التطوير','Ready for testing':'جاهز للاختبار','On hold':'مؤجل','Add Project':'إضافة مشروع','Delete Completed':'حذف المكتمل','All':'الكل','Open':'مفتوحة','Completed':'مكتملة','Overdue':'متأخرة',
    'What do you need to do?':'ما الذي تريد إنجازه؟','Due date':'تاريخ الاستحقاق','Priority':'الأولوية','Normal':'عادية','High':'مرتفعة','Low':'منخفضة',
    'Write your note...':'اكتب ملاحظتك...','Note title':'عنوان الملاحظة','Save Note':'حفظ الملاحظة','Save Changes':'حفظ التغييرات','Search your notes...':'ابحث في ملاحظاتك...','No matching notes.':'لا توجد ملاحظات مطابقة.','Delete this note?':'هل تريد حذف هذه الملاحظة؟',
    'Focus Time':'وقت التركيز','Ready to start a new session':'جاهز لبدء جلسة جديدة','Focus Statistics':'إحصائيات التركيز','Total Minutes':'إجمالي الدقائق','Completed Sessions':'الجلسات المكتملة',
    'Run Scan Again':'إعادة الفحص','Local Scan Results':'نتائج الفحص المحلي','Local Storage':'التخزين المحلي','Read/write successful':'القراءة والكتابة تعملان بنجاح','Storage unavailable':'التخزين غير متاح','File API':'واجهة الملفات','SHA-256 hashing':'بصمة SHA-256','Service Worker':'عامل الخدمة',
    'Privacy Center':'مركز الخصوصية','Open Data Settings':'فتح إعدادات البيانات','Export JSON report':'تصدير تقرير JSON','Clear local events':'مسح الأحداث المحلية','Refresh status':'تحديث الحالة',
    'Delete':'حذف','Edit':'تعديل','Save':'حفظ','Cancel':'إلغاء','Add':'إضافة','Start':'ابدأ','Stop':'إيقاف','Reset':'إعادة ضبط','Export':'تصدير','Import':'استيراد','Settings':'الإعدادات','Statistics':'الإحصائيات','Projects':'المشاريع','Tasks':'المهام','Notes':'الملاحظات'
  };
  const words={'Ready':'جاهز','Limited':'محدود','Pending':'قيد الانتظار','Loading':'جارٍ التحميل','Error':'خطأ','Success':'نجاح','Warning':'تحذير','Information':'معلومات','Online':'متصل','Offline':'غير متصل','Active':'نشط','Inactive':'غير نشط','Enabled':'مفعّل','Disabled':'معطّل','Available':'متاح','Unavailable':'غير متاح','Unknown':'غير معروف','Today':'اليوم','Yesterday':'أمس','Project':'مشروع','Task':'مهمة','Note':'ملاحظة','Name':'الاسم','Title':'العنوان','Description':'الوصف','Date':'التاريخ','Time':'الوقت','Type':'النوع','Size':'الحجم','History':'السجل','Progress':'التقدم','Backup':'نسخة احتياطية','Restore':'استعادة','Clear':'مسح','Refresh':'تحديث','Pause':'إيقاف مؤقت','Resume':'استئناف','Run':'تشغيل','Scan':'فحص','Close':'إغلاق','Back':'رجوع','Next':'التالي','Done':'تم','minutes':'دقائق','minute':'دقيقة','hours':'ساعات','hour':'ساعة','days':'أيام','day':'يوم'};
  const skip=n=>!!(n&&n.closest('.nx-dlg-host,input,textarea,select,option,code,pre,.terminal,.terminal-input,.codearea,.preview,iframe,[contenteditable="true"],script,style'));
  function translate(value){
    if(phrases[value])return phrases[value];
    let out=value;
    const wc=value.trim().split(/\s+/).length;
    for(const [en,ar] of Object.entries(phrases).sort((a,b)=>b[0].length-a[0].length)) if(en.length>3&&out.includes(en))out=out.split(en).join(ar);
    if(wc>1)return out;
    for(const [en,ar] of Object.entries(words).sort((a,b)=>b[0].length-a[0].length))out=out.replace(new RegExp('(^|[^A-Za-z])'+en.replace(/[.*+?^${}()|[\]\\]/g,'\\$&')+'(?=$|[^A-Za-z])','g'),(_,p)=>p+ar);
    return out;
  }
  function translateNode(node){
    if(!node)return;
    if(node.nodeType===Node.TEXT_NODE){if(skip(node.parentElement))return;const raw=node.nodeValue||'',trim=raw.trim();if(!trim||!/[A-Za-z]{2}/.test(trim))return;const next=translate(trim);if(next!==trim)node.nodeValue=raw.replace(trim,next);return;}
    if(node.nodeType!==Node.ELEMENT_NODE||skip(node))return;
    for(const a of ['placeholder','title','aria-label']){const v=node.getAttribute(a);if(v){const n=translate(v);if(n!==v)node.setAttribute(a,n);}}
    [...node.childNodes].forEach(translateNode);
  }
  const runTranslation=()=>translateNode(document.body);
  runTranslation();
  const observer=new MutationObserver(records=>records.forEach(r=>{if(r.type==='childList')r.addedNodes.forEach(translateNode);else if(r.type==='characterData')translateNode(r.target);}));
  observer.observe(document.body,{subtree:true,childList:true,characterData:true});

  // Make module cards usable with a keyboard and improve labels for icon-only arrows.
  const enhanceCards=()=>$$('.module[data-module]').forEach(card=>{
    if(!card.hasAttribute('tabindex'))card.tabIndex=0;
    card.setAttribute('role','button');
    const title=$('h3',card)?.textContent?.trim()||'فتح الوحدة';
    card.setAttribute('aria-label',title);
    const arrow=$('.arrow',card);if(arrow&&!arrow.hasAttribute('aria-label'))arrow.setAttribute('aria-label','فتح '+title);
    if(card.dataset.nx24Keyboard!=='1'){
      card.dataset.nx24Keyboard='1';
      card.addEventListener('keydown',e=>{if(e.target!==card)return;if(e.key==='Enter'||e.key===' '){e.preventDefault();card.click();}});
    }
  });
  enhanceCards();
  const cardObserver=new MutationObserver(enhanceCards);cardObserver.observe(document.querySelector('.modules')||document.body,{childList:true,subtree:true});

  // Keep bottom navigation state in sync with both taps and the visible section.
  const navButtons=$$('.bottomnav [data-jump]');
  const setActive=id=>navButtons.forEach(b=>{const active=b.dataset.jump===id;b.classList.toggle('active',active);if(active)b.setAttribute('aria-current','page');else b.removeAttribute('aria-current');});
  navButtons.forEach(b=>b.addEventListener('click',()=>setActive(b.dataset.jump)));
  if('IntersectionObserver'in window){
    const sections=['top','modules','workspace','activity'].map(id=>$('#'+id)).filter(Boolean);
    const io=new IntersectionObserver(entries=>{const visible=entries.filter(x=>x.isIntersecting).sort((a,b)=>b.intersectionRatio-a.intersectionRatio)[0];if(visible)setActive(visible.target.id);},{rootMargin:'-20% 0px -60% 0px',threshold:[0,.15,.35,.6]});
    sections.forEach(s=>io.observe(s));
  }
  // Prevent accidental form submission by buttons that are not submit controls.
  $$('button:not([type])').forEach(b=>{if(!b.closest('form'))b.type='button';});
  document.documentElement.dataset.nexusUx='24';
  window.NEXUS_V24={version:'24.0',language:'ar',direction:'rtl',translate:runTranslation};
})();
