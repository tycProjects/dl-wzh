/* REVOX STUDIOS V32 — unified dock, relocated panels, Arabic text fixes, tools studio. */
(function(){
'use strict';
const $=(s,r=document)=>r.querySelector(s), $$=(s,r=document)=>Array.from(r.querySelectorAll(s));
const rd=(k,f)=>{try{const v=JSON.parse(localStorage.getItem(k));return v==null?f:v}catch(e){return f}};
const wr=(k,v)=>{try{localStorage.setItem(k,JSON.stringify(v))}catch(e){}};

/* ---------- Arabic text dictionary (exact phrases) ---------- */
const DICT={
'Workspace preferences':'تفضيلات مساحة العمل','Choose how the local workspace looks and behaves.':'اختر شكل مساحة العمل المحلية وسلوكها.',
'Visual intensity':'شدة المؤثرات','Vivid neon':'نيون ساطع','Calm / low motion':'هادئ / حركة أقل','Save preferences':'حفظ التفضيلات',
'Open command palette':'فتح لوحة الأوامر','Preferences stay on this device.':'تبقى التفضيلات على هذا الجهاز.','About this workspace':'عن مساحة العمل',
'No matching commands.':'لا توجد أوامر مطابقة.','Recent local module activity':'آخر نشاط محلي للأدوات','Time unavailable':'الوقت غير متاح',
'Open Code Editor':'فتح محرر الشيفرة','Create / manage project':'إنشاء / إدارة مشروع','Open Terminal X':'فتح المحطة X','Open Cyber Lab':'فتح مختبر الأمن',
'Scan project source':'فحص مصدر المشروع','Release checklist':'قائمة الإصدار','Activity history':'سجل النشاط','Personal settings':'الإعدادات الشخصية',
'Daily surprise':'مفاجأة اليوم','Command palette':'لوحة الأوامر','FEATURE INFORMATION':'معلومات الميزة','PERSONALIZATION':'التخصيص',
'REVOX CORE':'نواة ريفوكس','NEXUS MODULE':'وحدة ريفوكس','Workspace activity':'نشاط مساحة العمل','NEXUS DAILY DROP':'مكافأة ريفوكس اليومية',
'ACHIEVEMENT UNLOCKED':'تم فتح إنجاز','STORAGE FULL':'التخزين ممتلئ','NEXUS REWARDS':'مكافآت ريفوكس',
'Could not save the reward. Free some local storage and try again.':'تعذّر حفظ المكافأة. حرّر مساحة وحاول مجدداً.',
'Your progress stays on this device.':'يبقى تقدّمك على هذا الجهاز.','Runtime Monitor':'مراقب التشغيل','Switch to standard glow':'التحويل إلى التوهج العادي',
'Switch to vivid glow':'التحويل إلى التوهج الساطع','Saved on this device.':'تم الحفظ على هذا الجهاز.','Could not save. Check available device storage.':'تعذّر الحفظ. تحقق من مساحة التخزين.',
'No module activity recorded yet.':'لا يوجد نشاط مسجّل بعد.','No activity recorded yet.':'لا توجد أنشطة مسجّلة بعد.'};
const ATTRS=['placeholder','title','aria-label'];
function trNode(root){
  if(!root)return;
  const w=document.createTreeWalker(root.nodeType===1?root:document.body,NodeFilter.SHOW_TEXT);
  let n;while((n=w.nextNode())){
    const p=n.parentNode;if(!p||/^(SCRIPT|STYLE|TEXTAREA)$/.test(p.nodeName))continue;
    const t=n.nodeValue.trim();if(t&&DICT[t])n.nodeValue=n.nodeValue.replace(t,DICT[t]);
  }
  if(root.nodeType===1)$$('[placeholder],[title],[aria-label]',root).concat([root]).forEach(e=>ATTRS.forEach(a=>{const v=e.getAttribute&&e.getAttribute(a);if(v&&DICT[v.trim()])e.setAttribute(a,DICT[v.trim()])}));
}
let trQ=false;
function scheduleTr(){if(trQ)return;trQ=true;requestAnimationFrame(()=>{trQ=false;trNode($('#nx17Shell'));trNode($('#modal'))})}

/* ---------- launch helper ---------- */
function launch(id){
  try{
    if(typeof modules==='undefined'||typeof modules[id]!=='function')throw new Error('missing');
    modules[id]();
  }catch(e){
    if(typeof modal==='function')modal('تعذّر فتح الأداة','<p class="warning">هذه الأداة غير متاحة الآن. جرّب مرة أخرى.</p>','ريفوكس');
  }
}

/* ---------- tools catalogue ---------- */
const CATS=[['all','الكل'],['fav','المفضلة'],['prod','الإنتاجية'],['dev','التطوير'],['sec','الأمن والنظام'],['files','الملفات'],['play','الألعاب والتعلّم'],['look','المظهر']];
const TOOLS=[
['notes','✎','prod','الملاحظات','دوّن أفكارك وملاحظاتك محلياً على جهازك.','تدوين'],
['tasks','☑','prod','المهام','نظّم مهامك وتابع إنجازك اليومي.','قوائم'],
['habits','✧','prod','مصفوفة العادات','تتبّع عاداتك اليومية وسلاسل الالتزام المحفوظة.','عادات'],
['focus','◷','prod','مفاعل التركيز','مؤقت للدراسة والعمل مع سجل الجلسات.','تركيز'],
['missions','⚑','prod','مركز المهمات','مهمات يومية ونقاط خبرة وتقدّم محفوظ محلياً.','تحفيز'],
['dailypulse','✦','prod','نبض اليوم','أهداف يومية وسلسلة التزام وتقدّم أسبوعي ونسخ احتياطي.','متابعة'],
['stats','▥','prod','إحصائياتك','ملخص نشاطك واستخدامك لأدوات ريفوكس.','تحليلات'],
['codeWorkbench','⌘','dev','منصة المطوّر','محرر متعدد الملفات لـ HTML وCSS وJS مع معاينة وتصدير.','محرر'],
['code','‹/›','dev','مختبر البرمجة','محرر سريع مع معاينة مباشرة وحفظ المقاطع.','برمجة'],
['developerLab','{ }','dev','مختبر المطوّر','JSON Studio ومختبر Regex ومختبر الألوان ومعاينة HTML معزولة.','أدوات'],
['devworkbench','⚙','dev','ورشة المطوّر','سجل المشاريع ومختبر JSON ومراجعة الشيفرة ورموز تصميم CSS.','هندسة'],
['projectManager','▤','dev','مدير المشاريع','أنشئ ملفات المصدر واستوردها وحرّرها وصدّرها محلياً.','مشاريع'],
['projectScanner','◎','dev','فاحص المشاريع','افحص المصدر والإعدادات المنسوخة محلياً بحثاً عن المخاطر.','فحص'],
['autoFixer','✎','dev','مصحّح الشيفرة','فحوص ثابتة للشيفرة وتوصيات إصلاح آمنة.','إصلاح'],
['appBuilder','▣','dev','منشئ تطبيق الويب','ولّد تطبيق HTML أولياً قابلاً للتنزيل.','بناء'],
['releaseCenter','✓','dev','مركز إصدار Google Play','قائمة الجاهزية وتقرير نشر تطبيق أندرويد.','نشر'],
['apk','▦','dev','استوديو APK','فحص أولي لملفات APK وقائمة توافق قبل التثبيت.','أندرويد'],
['terminal','›_','dev','المحطة X','طرفية تعليمية بأوامر آمنة لعرض معلومات محلية.','أوامر'],
['addons','＋','dev','مصنع الإضافات','إدارة الإضافات والاختصارات الشخصية لمساحة العمل.','إضافات'],
['pluginStore','▧','dev','متجر الإضافات','فعّل الإضافات المدمجة ومساعدات المشاريع.','إضافات'],
['cyber','⬡','sec','مختبر الأمن','محاكيات تعليمية لـ XSS وSQL ومراجعة ترويسات HTTPS بموافقة.','دفاعي'],
['shizuku','⌁','sec','جسر Shizuku','تحقق من تثبيت Shizuku وحالة الخدمة وأذونات ريفوكس.','أندرويد'],
['networkGuard','⌁','sec','حارس الشبكة','حالة الشبكة للقراءة فقط وتشخيصات محلية وتقارير قابلة للتصدير.','شبكة'],
['jailbreak','⚿','sec','مختبر Root وJailbreak','معلومات قراءة فقط عن الجهاز ودليل توضيحي وقائمة سلامة.','أمان'],
['privacy','♧','sec','مركز الخصوصية','معلومات عن البيانات المحلية وسياسة الخصوصية.','خصوصية'],
['diagnostics','◍','sec','ماسح النواة','فحص التخزين المحلي وإمكانات المتصفح والنسخ الاحتياطي.','تشخيص'],
['runtime','▤','sec','مراقب التشغيل','افحص إمكانات المتصفح وصدّر تقرير تشخيص محلياً.','تشخيص'],
['deviceToolkit','▭','sec','أدوات الجهاز','تقديرات التخزين وتشخيصات المتصفح وفحص الملفات المحلية.','جهاز'],
['digitalTwin','◈','sec','التوأم الرقمي','نموذج تفاعلي للجهاز بقراءات البطارية والذاكرة والتخزين.','ذكاء الجهاز'],
['nexusWorld','◉','sec','عالم ريفوكس','خريطة تفاعلية للشبكة النشطة والتحقق من الإنترنت وVPN.','ذكاء الشبكة'],
['userIntelligence','◷','sec','ذكاء الاستخدام','رؤى استخدام خاصة على الجهاز وإعدادات التحليلات.','خصوصي'],
['files','▤','files','ذكاء الملفات','مستكشف الملفات والتفاصيل والتصنيف وقائمة التحقق.','ملفات'],
['filesAccess','🗂','files','الملفات والأذونات','اسمح بالوصول لملفاتك واختر مجلد عمل لتصفحه داخل التطبيق.','أذونات'],
['games','◈','play','مركز الألعاب','مكتبة الألعاب وسجل الجلسات والأهداف وملاحظات الأداء.','ألعاب'],
['arcade','▲','play','الألعاب المصغّرة','تحديات خفيفة للذاكرة والسرعة مع نقاط وإنجازات.','تحديات'],
['academy','✦','play','أكاديمية ريفوكس','دروس HTML وCSS وJavaScript والأمن الرقمي مع اختبارات.','تعلّم'],
['vault','✦','play','الخزنة','غرفة الاكتشافات والشارات السرية.','اكتشاف'],
['commandCenter','◉','look','مركز القيادة ثلاثي الأبعاد','مجسم تفاعلي ومؤشرات الجهاز واختصارات مباشرة.','ثلاثي الأبعاد'],
['appearance','🎨','look','المظهر','غيّر السِّمة والألوان والزوايا وحجم الواجهة والحركة.','تخصيص'],
['personalize','◐','look','استوديو التخصيص','لوحات ألوان وتخطيط مدمج وأنماط البطاقات.','تخصيص']
];
const state={cat:'all',q:''};
const favs=()=>rd('nx32_fav',[]), recents=()=>rd('nx32_recent',[]);
const avail=()=>TOOLS.filter(t=>typeof modules!=='undefined'&&typeof modules[t[0]]==='function');
const byId=id=>TOOLS.find(t=>t[0]===id);
const norm=s=>String(s||'').toLowerCase().replace(/[\u064b-\u065f\u0640]/g,'').replace(/[أإآ]/g,'ا').replace(/ى/g,'ي').replace(/ة/g,'ه');

function cardHTML(t,isFav){
  return '<article class="nx32-card" data-id="'+t[0]+'" data-cat="'+t[2]+'" role="button" tabindex="0" aria-label="فتح '+t[3]+'">'+
  '<span class="nx32-ico" aria-hidden="true">'+t[1]+'</span><div class="nx32-body"><h3>'+t[3]+'</h3><p>'+t[4]+'</p><small>'+t[5]+'</small></div>'+
  '<button type="button" class="nx32-fav" data-fav="'+t[0]+'" aria-pressed="'+isFav+'" aria-label="'+(isFav?'إزالة من المفضلة':'إضافة إلى المفضلة')+'">'+(isFav?'★':'☆')+'</button></article>';
}
function miniHTML(t){return '<button type="button" class="nx32-mini" data-id="'+t[0]+'" data-cat="'+t[2]+'"><i aria-hidden="true">'+t[1]+'</i>'+t[3]+'</button>'}

function render(){
  const hub=$('#nx32Hub');if(!hub)return;
  const all=avail(), fv=favs(), q=norm(state.q);
  let list=all.filter(t=>state.cat==='all'||(state.cat==='fav'?fv.includes(t[0]):t[2]===state.cat));
  if(q)list=list.filter(t=>norm(t[3]+' '+t[4]+' '+t[5]).includes(q));
  $('#nx32Count').innerHTML='<b>'+list.length+'</b> من '+all.length+' أداة';
  $('#nx32Chips').innerHTML=CATS.map(c=>{const n=c[0]==='all'?all.length:c[0]==='fav'?all.filter(t=>fv.includes(t[0])).length:all.filter(t=>t[2]===c[0]).length;
    return '<button type="button" class="nx32-chip" data-cat="'+c[0]+'" aria-pressed="'+(state.cat===c[0])+'">'+c[1]+'<em>'+n+'</em></button>'}).join('');
  const rc=recents().map(byId).filter(t=>t&&all.includes(t));
  const rs=$('#nx32RecentBox');rs.hidden=!rc.length||!!q||state.cat!=='all';
  $('#nx32Rail').innerHTML=rc.map(miniHTML).join('');
  $('#nx32Grid').innerHTML=list.length?list.map(t=>cardHTML(t,fv.includes(t[0]))).join(''):
    '<div class="nx32-empty"><b>'+(state.cat==='fav'&&!q?'لا توجد أدوات مفضلة بعد':'لا توجد نتائج مطابقة')+'</b>'+(state.cat==='fav'&&!q?'اضغط على النجمة ☆ في أي أداة لتظهر هنا.':'جرّب كلمة أخرى أو اختر تصنيفاً مختلفاً.')+'</div>';
  const pct=all.length?Math.round(100*(new Set(rd('nx32_opened',[]))).size/all.length):0;
  $('#nx32Ring').style.setProperty('--p',pct);$('#nx32RingTxt').textContent=pct+'%';
  $('#nx32Total').textContent=all.length+' أداة جاهزة';
  const mc=$('#nx17ModuleCount');if(mc)mc.textContent=all.length;
}
function openTool(id){
  const r=[id].concat(recents().filter(x=>x!==id)).slice(0,6);wr('nx32_recent',r);
  const o=rd('nx32_opened',[]);if(!o.includes(id)){o.push(id);wr('nx32_opened',o)}
  launch(id);setTimeout(render,50);
}
function buildHub(){
  const mount=$('#nx17ModulesMount');if(!mount||$('#nx32Hub'))return;
  const hub=document.createElement('div');hub.id='nx32Hub';hub.className='nx32-hub';
  hub.innerHTML='<div class="nx32-hero"><div><small>مكتبة ريفوكس</small><b id="nx32Total">—</b><span>تعمل كلها محلياً دون إنترنت. المؤشر يوضّح نسبة ما جرّبته منها.</span></div><div class="nx32-ring" id="nx32Ring" role="img" aria-label="نسبة الأدوات التي جرّبتها"><i id="nx32RingTxt">0%</i></div></div>'+
   '<label class="nx32-search"><span aria-hidden="true">🔍</span><input id="nx32Q" type="search" placeholder="ابحث عن أداة…" autocomplete="off" enterkeyhint="search"><button type="button" id="nx32Clear" hidden aria-label="مسح البحث">✕</button></label>'+
   '<div class="nx32-chips" id="nx32Chips" role="group" aria-label="تصنيفات الأدوات"></div>'+
   '<div id="nx32RecentBox"><div class="nx32-sec-title"><b>استُخدمت مؤخراً</b></div><div class="nx32-rail" id="nx32Rail"></div></div>'+
   '<div class="nx32-sec-title"><span id="nx32Count"></span></div><div class="nx32-grid" id="nx32Grid"></div>';
  mount.prepend(hub);
  const old=$('#modules');if(old)old.classList.add('nx32-hide');
  const q=$('#nx32Q'),cl=$('#nx32Clear');
  q.addEventListener('input',()=>{state.q=q.value;cl.hidden=!q.value;render()});
  cl.addEventListener('click',()=>{q.value='';state.q='';cl.hidden=true;render();q.focus()});
  hub.addEventListener('click',e=>{
    const f=e.target.closest('[data-fav]');
    if(f){e.stopPropagation();const id=f.dataset.fav,a=favs(),i=a.indexOf(id);i<0?a.push(id):a.splice(i,1);wr('nx32_fav',a);render();return}
    const c=e.target.closest('.nx32-chip');if(c){state.cat=c.dataset.cat;render();return}
    const m=e.target.closest('[data-id]');if(m)openTool(m.dataset.id);
  });
  hub.addEventListener('keydown',e=>{if((e.key==='Enter'||e.key===' ')&&e.target.classList.contains('nx32-card')){e.preventDefault();openTool(e.target.dataset.id)}});
  render();
}

/* ---------- unified dock ---------- */
const DOCK=[['overview','⌂','الرئيسية'],['modules','▦','الأدوات'],['workspace','◈','مساحة العمل'],['activity','◷','النشاط'],['settings','⚙','الإعدادات']];
const PAGE_TO_DOCK={overview:'overview',modules:'modules',build:'modules',workspace:'workspace',projects:'workspace',activity:'activity'};
function goPage(p){
  const b=$('.nx17-mobile-nav [data-page="'+p+'"]')||$('#nx17Shell [data-page="'+p+'"]');
  if(b)b.click();
  window.scrollTo({top:0,behavior:'auto'});
}
function buildDock(){
  const old=$('.bottomnav.nx31-nav');if(!old)return;
  const nav=old.cloneNode(false);nav.classList.remove('nx17-retired');nav.removeAttribute('data-nx31-ready');
  nav.innerHTML=DOCK.map(d=>'<button type="button" data-nx32-page="'+d[0]+'" aria-label="'+d[2]+'"><span class="nx31-nav-icon" aria-hidden="true">'+d[1]+'</span><small>'+d[2]+'</small></button>').join('');
  old.replaceWith(nav);
  nav.addEventListener('click',e=>{
    const b=e.target.closest('button[data-nx32-page]');if(!b)return;
    const p=b.dataset.nx32Page;
    if(p==='settings'){const s=$('#nx17Settings');if(s)s.click();else launch('settings');return}
    goPage(p);
  });
  const sync=()=>{
    const v=$('.nx17-view.active'),cur=v?PAGE_TO_DOCK[v.dataset.view]:null;
    $$('button[data-nx32-page]',nav).forEach(b=>{const on=b.dataset.nx32Page===cur;b.classList.toggle('active',on);on?b.setAttribute('aria-current','page'):b.removeAttribute('aria-current')});
  };
  $$('.nx17-view').forEach(v=>new MutationObserver(sync).observe(v,{attributes:true,attributeFilter:['class']}));
  sync();
}

/* ---------- relocate panels that were left below every page ---------- */
function relocate(){
  const main=$('main#top'),ov=$('.nx17-view[data-view="overview"]');if(!main||!ov)return;
  ['nxLocalCore','nxDailyPulseHome'].forEach(id=>{const e=document.getElementById(id);if(e&&!e.closest('.nx17-view'))ov.appendChild(e)});
  const ext=$('#nx17ExtensionsMount');
  $$(':scope > section.panel',main).forEach(s=>{if(!s.closest('.nx17-view')&&s.querySelector('#taskCount')&&ext)ext.appendChild(s)});
}

/* ---------- search icon in top bar -> tools studio ---------- */
function wireTopSearch(){
  const l=$('.nx17-search');if(!l)return;
  l.addEventListener('click',e=>{
    if(window.innerWidth>640)return;
    e.preventDefault();e.stopPropagation();goPage('modules');
    setTimeout(()=>{const q=$('#nx32Q');if(q)q.focus()},120);
  },true);
}

function boot(){
  if(!$('#nx17Shell'))return;
  relocate();buildHub();buildDock();wireTopSearch();
  const ts=$('.nx17-search span');if(ts)ts.textContent='🔍';
  const ph=$('.nx17-view[data-view="modules"] .nx17-page-head');
  if(ph){const h=$('h1',ph),sm=$('small',ph),p=$('p',ph),m=$('.nx17-page-mark',ph);if(h)h.textContent='استوديو الأدوات';if(sm)sm.textContent='كل ما تحتاجه في مكان واحد';if(p)p.textContent='ابحث، صنّف، وثبّت أدواتك المفضلة.';if(m)m.remove()}
  new MutationObserver(scheduleTr).observe(document.body,{childList:true,subtree:true,characterData:true});
  scheduleTr();
  setTimeout(()=>{relocate();render();scheduleTr()},1500);
}
if(document.readyState==='complete')setTimeout(boot,200);else window.addEventListener('load',()=>setTimeout(boot,200));
window.NEXUS_V32={version:'32.0',tools:TOOLS,cats:CATS,render:render,dict:DICT};
})();
