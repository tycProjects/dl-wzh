/* REVOX STUDIOS V33 — tool skins, tool banners, Secret Room 2.0, home hub. */
(function(){
'use strict';
const $=(s,r=document)=>r.querySelector(s), $$=(s,r=document)=>Array.from(r.querySelectorAll(s));
const rd=(k,f)=>{try{const v=JSON.parse(localStorage.getItem(k));return v==null?f:v}catch(e){return f}};
const wr=(k,v)=>{try{localStorage.setItem(k,JSON.stringify(v))}catch(e){}};
const buzz=n=>{try{navigator.vibrate&&navigator.vibrate(n)}catch(e){}};

/* ---- every tool gets its own button skin ---- */
const SKIN={
 terminal:'terminal',cyber:'shield',networkGuard:'shield',jailbreak:'shield',shizuku:'shield',privacy:'shield',
 code:'neon',codeWorkbench:'neon',developerLab:'neon',devworkbench:'neon',addons:'neon',pluginStore:'neon',
 games:'arcade',arcade:'arcade',missions:'arcade',
 notes:'soft',tasks:'soft',stats:'soft',
 focus:'round',habits:'round',dailypulse:'round',
 diagnostics:'scan',runtime:'scan',deviceToolkit:'scan',projectScanner:'scan',autoFixer:'scan',
 files:'file',filesAccess:'file',projectManager:'file',apk:'file',appBuilder:'file',releaseCenter:'file',
 digitalTwin:'orb',nexusWorld:'orb',commandCenter:'orb',userIntelligence:'orb',
 vault:'vault',appearance:'palette',personalize:'palette',academy:'learn',settings:'soft'};
const tools=()=>(window.NEXUS_V32&&window.NEXUS_V32.tools)||[];
const info=id=>tools().find(t=>t[0]===id);

function ensureBanner(){
  const m=$('#modal'),b=$('#modalBody');if(!m||!b||!m.dataset.tool||m.dataset.tool==='vault')return;
  if(b.firstElementChild&&b.firstElementChild.classList.contains('nx33-banner'))return;
  const t=info(m.dataset.tool);if(!t)return;
  const d=document.createElement('div');d.className='nx33-banner';
  d.innerHTML='<span class="nx33-b-ico" aria-hidden="true">'+t[1]+'</span><div><b>'+t[3]+'</b><small>'+t[4]+'</small></div><em>'+t[5]+'</em>';
  b.prepend(d);
}
function wrapModules(){
  if(typeof modules==='undefined')return;
  Object.keys(modules).forEach(id=>{
    const f=modules[id];if(typeof f!=='function'||f.__nx33)return;
    const w=function(){
      const m=$('#modal');if(m){m.dataset.tool=id;m.dataset.skin=SKIN[id]||'soft'}
      if(id!=='settings'){const o=rd('nx32_opened',[]);if(!o.includes(id)){o.push(id);wr('nx32_opened',o)}}
      const r=f.apply(this,arguments);ensureBanner();return r;
    };
    w.__nx33=true;modules[id]=w;
  });
}

/* ---- Secret Room 2.0 ---- */
const SECRETS=[
 {code:'NX-ORIGIN-02',name:'مستكشف النواة',icon:'◈',clue:'هوية ريفوكس الأولى: NX ثم ORIGIN ثم رقمان.',hint:'الرقم هو 02.'},
 {code:'NX-ARCHIVE-07',name:'حارس الأرشيف',icon:'▤',clue:'مساحة العمل الجيدة تحتفظ بسجل. فكّر في مكان تُخزَّن فيه الملفات القديمة.',hint:'الكلمة الوسطى هي ARCHIVE والرقم 07.'},
 {code:'NX-PULSE-11',name:'صائد النبض',icon:'✦',clue:'ابحث عن نبض الواجهة الحي: نبض النظام.',hint:'الكلمة الوسطى هي PULSE والرقم 11.'},
 {code:'NX-REVOX-30',name:'ابن الاستوديو',icon:'◉',clue:'اسم الاستوديو الذي يظهر أسفل المقدمة، مع رقم إصدار ظهور مقدمته.',hint:'REVOX ثم 30.'},
 {code:'NX-DOCK-31',name:'ملّاح الشريط',icon:'▦',clue:'الشريط العائم في الأسفل يحمل خمس وجهات. اسمه بالإنجليزية ورقم إصداره هما المفتاح.',hint:'DOCK ثم 31.'},
 {code:'NX-LOGO-05',name:'الشعار الحي',icon:'⬡',clue:'المس شعار NX في أعلى الشاشة خمس مرات متتالية بسرعة، وسيكشف لك شيئاً.',hint:'خمس لمسات خلال ثلاث ثوانٍ تقريباً.'}
];
const RANKS=['زائر','مستكشف','باحث','حارس الأسرار','خبير النواة','أسطورة','سيّد ريفوكس'];
const found=()=>{const v=rd('nx2_secrets',[]);return Array.isArray(v)?v:[]};
const saveFound=a=>wr('nx2_secrets',Array.from(new Set(a)));
function applyMaster(){document.documentElement.classList.toggle('nx33-master',found().length>=SECRETS.length)}
function vaultOpen(){
  const f=found(),n=f.filter(c=>SECRETS.some(s=>s.code===c)).length;
  const html='<div class="nx33-vault"><div class="nx33-v-hero"><div class="nx33-emblem" id="nx33Emb">✦</div><div><small>رتبتك الحالية</small><b id="nx33Rank">'+RANKS[n]+'</b><span id="nx33Cnt">'+n+' / '+SECRETS.length+' اكتشاف</span></div></div>'+
  '<div class="nx33-bar"><i id="nx33Bar" style="width:'+Math.round(100*n/SECRETS.length)+'%"></i></div>'+
  '<div class="nx33-key"><input id="nx33Code" class="field" maxlength="24" autocomplete="off" autocapitalize="characters" placeholder="NX-XXXXX-00" aria-label="رمز الاكتشاف"><button type="button" id="nx33Unlock" class="action"><span>فكّ القفل</span></button></div>'+
  '<p class="hint" id="nx33Fb" aria-live="polite">الرمز لا يحتاج إلى تمييز بين الحروف الكبيرة والصغيرة، والمسافات تُتجاهل.</p>'+
  '<div class="nx33-list" id="nx33List"></div>'+
  '<p class="hint">هذه إنجازات داخل التطبيق وليست حماية بكلمة مرور. تُحفظ على هذا الجهاز فقط.</p></div>';
  modal('الغرفة السرية ✦',html,'نظام الاكتشاف');
  const m=$('#modal');m.dataset.tool='vault';m.dataset.skin='vault';ensureBanner();
  drawVault();
  const go=()=>{
    const v=$('#nx33Code').value.toUpperCase().replace(/\s+/g,''),fb=$('#nx33Fb'),hit=SECRETS.find(s=>s.code===v);
    if(!hit){fb.textContent='الرمز غير معروف. اقرأ التلميحات وحاول مجدداً.';fb.className='hint warning';buzz(60);shake();return}
    const a=found();
    if(a.includes(hit.code)){fb.textContent='مفتوح مسبقاً: '+hit.name+'.';fb.className='hint good';return}
    a.push(hit.code);saveFound(a);applyMaster();buzz([40,60,90]);
    fb.textContent='تم فتح «'+hit.name+'» وأُضيفت الشارة إلى مجموعتك!';fb.className='hint good';
    $('#nx33Code').value='';drawVault(hit.code);
    if(typeof log==='function')log('اكتشاف سري: '+hit.name);
    if(found().length>=SECRETS.length){fb.textContent='🏆 أكملت كل الأسرار! حصلت على لقب «سيّد ريفوكس».'}
  };
  $('#nx33Unlock').onclick=go;
  $('#nx33Code').addEventListener('keydown',e=>{if(e.key==='Enter')go()});
}
function shake(){const k=$('.nx33-key');if(!k)return;k.classList.remove('shake');void k.offsetWidth;k.classList.add('shake')}
function drawVault(fresh){
  const f=found(),n=SECRETS.filter(s=>f.includes(s.code)).length,L=$('#nx33List');if(!L)return;
  $('#nx33Rank').textContent=RANKS[n];$('#nx33Cnt').textContent=n+' / '+SECRETS.length+' اكتشاف';$('#nx33Bar').style.width=Math.round(100*n/SECRETS.length)+'%';
  L.innerHTML=SECRETS.map((s,i)=>{const u=f.includes(s.code);
    return '<div class="nx33-sec'+(u?' open':'')+(s.code===fresh?' fresh':'')+'"><span class="nx33-lock" aria-hidden="true">'+(u?s.icon:'🔒')+'</span><div><b>'+(u?s.name:'سر رقم '+(i+1))+'</b><small>'+(u?s.code:s.clue)+'</small>'+
    (u?'':'<button type="button" class="small nx33-hint" data-h="'+i+'">💡 تلميح إضافي</button>')+'</div><strong>'+(u?'مفتوح':'مقفل')+'</strong></div>'}).join('');
  $$('.nx33-hint',L).forEach(b=>b.onclick=()=>{const s=SECRETS[+b.dataset.h];b.outerHTML='<p class="nx33-hint-txt">💡 '+s.hint+'</p>'});
}
let taps=[];
function logoEgg(){
  const b=$('.nx17-brand');if(!b)return;
  b.addEventListener('click',()=>{
    const t=Date.now();taps=taps.filter(x=>t-x<3000);taps.push(t);
    if(taps.length>=5){taps=[];buzz([30,40,30]);toast('✦ وجدت رمزاً مخفياً: NX-LOGO-05')}
  });
}
function toast(msg){
  const e=document.createElement('div');e.className='nx33-toast';e.textContent=msg;document.body.appendChild(e);
  setTimeout(()=>e.classList.add('out'),2600);setTimeout(()=>e.remove(),3200);
}

/* ---- home: quick tools + secret teaser ---- */
function homeHub(){
  const ov=$('.nx17-view[data-view="overview"]'),anchor=ov&&$('.nx17-metric-grid',ov);if(!anchor||$('#nx33Home'))return;
  const box=document.createElement('section');box.id='nx33Home';box.className='nx33-home';
  anchor.after(box);
  box.addEventListener('click',e=>{
    const o=e.target.closest('[data-open]');if(!o)return;
    const id=o.dataset.open;if(id==='__tools'){const b=$('[data-nx32-page="modules"]');b&&b.click();return}
    try{modules[id]()}catch(err){}
  });
  drawHome();
}
function drawHome(){
  const box=$('#nx33Home');if(!box||typeof modules==='undefined')return;
  const ids=Array.from(new Set(rd('nx32_fav',[]).concat(rd('nx32_recent',[])))).filter(id=>info(id)&&typeof modules[id]==='function').slice(0,8);
  const n=SECRETS.filter(s=>found().includes(s.code)).length;
  box.innerHTML='<div class="nx33-secret-card" data-open="vault" role="button" tabindex="0"><span class="nx33-emblem sm">✦</span><div><small>الغرفة السرية</small><b>'+RANKS[n]+' · '+n+'/'+SECRETS.length+'</b><div class="nx33-bar thin"><i style="width:'+Math.round(100*n/SECRETS.length)+'%"></i></div></div><button type="button" class="nx33-enter" tabindex="-1">ادخل ←</button></div>'+
  '<div class="nx33-sec-head"><b>أدواتك السريعة</b><button type="button" data-open="__tools">كل الأدوات ←</button></div>'+
  (ids.length?'<div class="nx32-rail">'+ids.map(id=>{const t=info(id);return '<button type="button" class="nx32-mini" data-cat="'+t[2]+'" data-open="'+id+'"><i aria-hidden="true">'+t[1]+'</i>'+t[3]+'</button>'}).join('')+'</div>':
  '<p class="nx33-empty">افتح أي أداة أو ضع عليها نجمة لتظهر هنا للوصول السريع.</p>');
}


const MORE={'My Library':'مكتبتي','Game name':'اسم اللعبة','Genre or note':'النوع أو ملاحظة','Add game':'إضافة لعبة','The library is empty.':'المكتبة فارغة.','Game':'اللعبة','General session':'جلسة عامة','Duration in minutes':'المدة بالدقائق','Your Notes':'ملاحظاتك','Save Session':'حفظ الجلسة','Type help…':'اكتب help…','Data':'البيانات','Your Projects':'مشاريعك','Project name':'اسم المشروع','Select files':'اختيار الملفات','No files selected.':'لم يتم اختيار ملفات.','Local only':'محلي فقط','Preview / Hash':'معاينة / بصمة','Workspace Statistics':'إحصائيات مساحة العمل','Projects':'المشاريع','Notes':'الملاحظات','Tasks':'المهام','Sessions':'الجلسات','Appearance & Colors':'المظهر والألوان','Toggle Light / Dark Mode':'تبديل الوضع الفاتح / الداكن','REVOX STUDIOS Settings':'إعدادات REVOX STUDIOS'};
function applyDict(){const d=window.NEXUS_V32&&window.NEXUS_V32.dict;if(d)Object.assign(d,MORE)}

function boot(){
  if(typeof modules==='undefined')return;
  applyDict();
  modules.vault=vaultOpen;
  wrapModules();
  new MutationObserver(ensureBanner).observe($('#modalBody'),{childList:true});
  window.addEventListener('nx-modal-close',()=>{const m=$('#modal');if(m){delete m.dataset.tool;delete m.dataset.skin}drawHome()});
  document.addEventListener('click',wrapModules,true);
  setTimeout(wrapModules,2500);
  applyMaster();logoEgg();homeHub();
  // V39 performance: home cards are refreshed on real interactions/close events, not by a permanent 4-second timer.
  // This avoids repeated innerHTML replacement, layout work and MutationObserver cascades on mobile.
}
if(document.readyState==='complete')setTimeout(boot,900);else window.addEventListener('load',()=>setTimeout(boot,900));
window.NEXUS_V33={version:'33.0'};
})();
