/* REVOX STUDIOS V68 — Native Android Intelligence bridge.
 * Native data is shown only when the Android bridge exists; browser preview is labeled as limited.
 */
(function(){
 'use strict';
 if(window.__REVOX_V68_NATIVE__) return;
 window.__REVOX_V68_NATIVE__=true;
 const esc=s=>String(s==null?'':s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
 const bridge=()=>window.RevoxNativeDevice||null;
 const bytes=n=>{n=Number(n||0);if(!n)return '0 B';const u=['B','KB','MB','GB','TB'];let i=0;while(n>=1024&&i<u.length-1){n/=1024;i++}return n.toFixed(i?1:0)+' '+u[i]};
 const fmt=t=>t?new Date(t).toLocaleString():'لم تُسجّل مهمة خلفية بعد';
 const panel=(title,html)=>{const m=document.querySelector('#modal');if(!m)return;document.querySelector('#modalTitle').textContent=title;document.querySelector('#modalEyebrow').textContent='ANDROID NATIVE INTELLIGENCE · V68';document.querySelector('#modalBody').innerHTML=html;m.classList.add('show')};
 function snapshot(){
   const b=bridge();if(!b)return null;
   try{return JSON.parse(b.getDeviceSnapshot())}catch(e){return {error:'تعذر قراءة معلومات الجهاز'}}
 }
 function rootInfo(){
   const b=bridge();if(!b)return null;
   try{return JSON.parse(b.getRootIndicators())}catch(e){return {error:'تعذر فحص مؤشرات Root'}}
 }
 function render(){
   const d=snapshot(),r=rootInfo(),native=!!bridge();
   const apps=native?JSON.parse(bridge().getLaunchableApps()||'[]'):[];
   const status=native?JSON.parse(bridge().getBackgroundStatus()||'{}'):{};
   const device=d&&!d.error?`
    <div class="dashboard-grid">
     <div class="dashbox"><small>الجهاز</small><b>${esc(d.model)}</b></div>
     <div class="dashbox"><small>Android</small><b>${esc(d.androidVersion)} · API ${esc(d.sdkInt)}</b></div>
     <div class="dashbox"><small>CPU usage</small><b>${d.cpuUsagePercent>=0?Number(d.cpuUsagePercent).toFixed(1)+'%':'غير متاح'}</b></div>
     <div class="dashbox"><small>أنوية CPU</small><b>${esc(d.cpuCores)}</b></div>
     <div class="dashbox"><small>RAM الكلية</small><b>${bytes(d.ramTotalBytes)}</b></div>
     <div class="dashbox"><small>RAM المتاحة</small><b>${bytes(d.ramAvailableBytes)}</b></div>
     <div class="dashbox"><small>التخزين الكلي</small><b>${bytes(d.storageTotalBytes)}</b></div>
     <div class="dashbox"><small>التخزين المتاح</small><b>${bytes(d.storageAvailableBytes)}</b></div>
    </div>`:`<p class="hint">هذه المعاينة ليست داخل تطبيق Android. افتح نسخة APK للحصول على بيانات الجهاز الحقيقية.</p>`;
   const root=r&&!r.error?`<div class="logitem"><span><b>مؤشرات Root</b><br><small>${r.rootLikely?'تم العثور على مؤشرات تستحق المراجعة':'لم يتم العثور على مؤشرات Root المعروفة'}</small></span><b>${r.rootLikely?'مؤشرات موجودة':'غير مكتشف'}</b></div><p class="hint">الفحص استدلالي للقراءة فقط، ولا يثبت غياب Root أو وجوده بصورة قطعية.</p>${(r.existingIndicators||[]).map(x=>`<div class="logitem">${esc(x)}</div>`).join('')}`:'<p class="hint">حالة Root متاحة داخل نسخة Android فقط.</p>';
   const appHtml=native?`<p class="hint">التطبيقات التي يعلن Android عن إمكانية تشغيلها. لا يتم فتحها أو تعديلها تلقائياً.</p><div class="loglist">${apps.slice(0,100).map(a=>`<div class="logitem"><span>${esc(a.name)}</span><small>${esc(a.packageName)}</small></div>`).join('')||'<div class="empty">لم يعرض Android تطبيقات قابلة للتشغيل.</div>'}</div><p class="hint">${apps.length} تطبيق/نشاط قابل للتشغيل ظهر للنظام.</p>`:'<p class="hint">قائمة التطبيقات المثبتة لا تتاح في معاينة المتصفح.</p>';
   const bg=native?`<div class="logitem"><span><b>آخر تشغيل للخلفية</b><br><small>${fmt(status.lastRun)}</small></span><b>${Number(status.runs||0)} مرة</b></div><button class="action" id="rxStartBg">تفعيل الفحص الدوري في الخلفية</button><p class="hint">Android WorkManager يحدد وقت التنفيذ، والحد الأدنى الدوري 15 دقيقة. قد يؤخر النظام التنفيذ لتوفير البطارية.</p>`:'<p class="hint">مهام الخلفية الأصلية تحتاج تطبيق Android مثبتاً.</p>';
   panel('مركز ذكاء Android',`
    <div class="toolbox"><h3>حالة الربط</h3><p class="${native?'good':'hint'}">${native?'متصل بجسر Android الأصلي':'وضع معاينة الويب — لا يوجد جسر Android'}</p>${device}</div>
    <div class="toolbox"><h3>مؤشرات Root</h3>${root}</div>
    <div class="toolbox"><h3>مهام الخلفية</h3>${bg}</div>
    <div class="toolbox"><h3>التطبيقات القابلة للتشغيل (${apps.length})</h3><button class="action" id="rxShowApps">عرض قائمة التطبيقات</button><div id="rxApps" hidden>${appHtml}</div></div>
    <div class="toolbox"><h3>مجلدات المستخدم</h3><p class="hint">اختر مجلداً بنفسك لمنح REVOX إذن قراءة مستمر. لا يتم الوصول إلى المجلدات دون اختيارك.</p><button class="action" id="rxPickFolder">اختيار مجلد</button><div id="rxFolderResult"></div></div>
    <div class="toolbox"><h3>حدود الوصول</h3><p class="hint">لا يقرأ REVOX ملفات التطبيقات الخاصة أو مجلدات النظام المحمية، ولا يتجاوز صلاحيات Android. فحص الملفات هنا يقتصر على المجلد الذي تختاره.</p></div>
   `);
   const bgBtn=document.querySelector('#rxStartBg');
   if(bgBtn)bgBtn.onclick=()=>{try{bridge().scheduleBackgroundCheck();bgBtn.textContent='تم طلب جدولة المهمة الدورية';bgBtn.disabled=true;}catch(e){bgBtn.textContent='تعذر جدولة المهمة';}};
   const appBtn=document.querySelector('#rxShowApps');
   if(appBtn)appBtn.onclick=()=>{const el=document.querySelector('#rxApps');el.hidden=!el.hidden;appBtn.textContent=el.hidden?'عرض قائمة التطبيقات':'إخفاء القائمة'};
   const folderBtn=document.querySelector('#rxPickFolder');
   if(folderBtn)folderBtn.onclick=()=>{try{bridge().openFolderPicker();}catch(e){document.querySelector('#rxFolderResult').textContent='تعذر فتح منتقي المجلدات.'}};
 }
 window.REVOX_NATIVE={
  onFolderSelected(uri){
   const el=document.querySelector('#rxFolderResult');if(!el)return;
   if(!uri){el.textContent='لم يتم اختيار مجلد.';return;}
   try{
    const items=JSON.parse(bridge().listFolderChildren(uri)||'[]');
    el.innerHTML=`<p class="good">تم منح إذن الوصول للمجلد. العناصر المعروضة: ${items.length} (بحد أقصى 250).</p>`+
      items.map(x=>`<div class="logitem"><span>${x.directory?'📁':'📄'} ${esc(x.name)}<br><small>${esc(x.mimeType||'')}</small></span><small>${x.directory?'مجلد':bytes(x.sizeBytes)}</small></div>`).join('');
   }catch(e){el.textContent='تم اختيار المجلد، لكن تعذر قراءة قائمته.'}
  }
 };
 function install(){
  if(!window.modules)return;
  document.title=document.title.replace(/V\\d+(?:\\.\\d+)?/i,'V68.0');
  const version=document.querySelector('.hero .version');if(version)version.textContent='الإصدار 68.0';
  window.modules.nativeCenter=render;
  const grid=document.querySelector('#rx67CreativeDeck .rx67-deck-grid');
  if(grid&&!grid.querySelector('[data-rx67-native]')){
   const b=document.createElement('button');b.type='button';b.className='rx67-tile green';b.dataset.rx67Native='1';
   b.innerHTML='<span class="rx67-tile-icon">⌬</span><span class="rx67-tile-copy"><small>ANDROID NATIVE</small><b>DEVICE INTELLIGENCE</b><em>معلومات الجهاز والروت والخلفية والملفات</em></span><i class="rx67-tile-arrow">↗</i>';
   b.addEventListener('click',render);grid.appendChild(b);
  }
  const modGrid=document.querySelector('#modules .modules');
  if(modGrid&&!modGrid.querySelector('[data-module="nativeCenter"]')){
   const card=document.createElement('article');card.className='module';card.dataset.module='nativeCenter';
   card.innerHTML='<div class="module-art" aria-hidden="true">⌬</div><div><h3>ذكاء Android الأصلي</h3><p>معلومات الجهاز ومؤشرات Root والتطبيقات والمهام الخلفية ومجلدات تختارها.</p><small>تكامل Android</small></div><button class="arrow" type="button" aria-label="Open Android Intelligence">←</button>';
   card.addEventListener('click',render);modGrid.prepend(card);
  }
 }
 if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',()=>setTimeout(install,150),{once:true});else setTimeout(install,150);
 window.addEventListener('load',()=>setTimeout(install,250),{once:true});
})();
