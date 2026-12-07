/* REVOX STUDIOS V28.0 — local command center with accessible CSS-3D model and read-only diagnostics. */
(()=>{
  'use strict';
  if(typeof modules!=='object'||typeof modal!=='function')return;
  const safe=(fn,fallback=null)=>{try{return fn()}catch(_){return fallback}};
  const bytes=n=>{if(!Number.isFinite(Number(n))||Number(n)<0)return 'غير متاح';let v=Number(n),u=['B','KB','MB','GB','TB'],i=0;while(v>=1024&&i<u.length-1){v/=1024;i++}return `${v.toFixed(i>=3?2:1)} ${u[i]}`};
  const getDevice=()=>safe(()=>{const raw=window.NexusDevice?.getSnapshot?.();return raw?JSON.parse(raw):null},null);
  const getNetwork=()=>safe(()=>{const raw=window.NexusNetwork?.getStatus?.();return raw?JSON.parse(raw):{online:navigator.onLine,native:false}}, {online:navigator.onLine,native:false});
  const check=(name,ok,detail)=>({name,ok:!!ok,detail});
  const runChecks=()=>{
    let storage=false;try{const k='nx2_v23_probe';localStorage.setItem(k,'ready');storage=localStorage.getItem(k)==='ready';localStorage.removeItem(k)}catch{}
    return [
      check('التخزين المحلي',storage,storage?'قراءة وكتابة ناجحتان':'التخزين غير متاح'),
      check('محرك JavaScript',typeof Promise==='function'&&typeof JSON==='object','بيئة JavaScript الأساسية'),
      check('واجهة الملفات',!!window.File&&!!window.Blob,'اختيار الملفات وإنشاء النسخ'),
      check('جسر Android',!!window.NexusDevice&&typeof window.NexusDevice.getSnapshot==='function','بيانات الجهاز للقراءة فقط'),
      check('حالة الشبكة',!!window.NexusNetwork&&typeof window.NexusNetwork.getStatus==='function','حالة الاتصال دون فحص الأجهزة'),
      check('الخدمة دون اتصال','serviceWorker'in navigator&&location.protocol!=='file:','يعتمد التفعيل على بيئة الاستضافة')
    ];
  };
  modules.commandCenter=()=>{
    const d=getDevice(),n=getNetwork();
    const tasks=safe(()=>db.get('tasks',[]),[]),projects=safe(()=>db.get('projects',[]),[]),notes=safe(()=>db.get('notes',[]),[]);
    const battery=d?.batteryPercent==null?'—':`${d.batteryPercent}%`;
    const ram=d?.totalRam?bytes(d.totalRam):'—';
    const storage=d?.availableStorage?bytes(d.availableStorage):'—';
    modal('مركز قيادة REVOX STUDIOS · V28.0',`
      <div class="v23-shell" id="v23CommandRoot">
        <section class="v23-shell-hero">
          <div><span class="v23-kicker">REVOX CORE / INTERACTIVE 3D</span><h3>نواة القيادة</h3><p>مجسم ثلاثي الأبعاد قابل للدوران، مع لوحة حالة محلية واختبارات قراءة فقط. اسحب المجسم أو استخدم أزرار الدوران.</p></div>
          <div class="v23-model-stage" id="v23ModelStage" tabindex="0" role="img" aria-label="مجسم ثلاثي الأبعاد؛ اسحب لتدويره أو استخدم مفاتيح الأسهم"><div class="v23-model" id="v23Model"><span class="v23-model-face f1"></span><span class="v23-model-face f2"></span><span class="v23-model-face f3"></span><span class="v23-model-face f4"></span><span class="v23-model-face f5"></span><span class="v23-model-face f6"></span><b class="v23-model-core">RX</b><i class="v23-model-orbit"></i><i class="v23-model-orbit o2"></i></div></div>
        </section>
        <div class="v23-control-row"><button type="button" id="v23RotateLeft">↶ تدوير</button><button type="button" id="v23RotateRight">تدوير ↷</button><button type="button" id="v23AutoRotate">تشغيل الحركة</button><button type="button" id="v23ResetModel">إعادة ضبط المجسم</button></div>
        <div class="v23-section-label">مؤشرات الجهاز / عند توفر جسر Android</div>
        <div class="v23-metrics" id="v23Metrics"><div class="v23-metric"><small>البطارية</small><b>${battery}</b><em>${d?.charging===true?'قيد الشحن':d?.charging===false?'غير موصول':'غير متاح'}</em></div><div class="v23-metric"><small>الذاكرة RAM</small><b>${ram}</b><em>${d?.availableRam?bytes(d.availableRam)+' متاحة':'قراءة محدودة'}</em></div><div class="v23-metric"><small>التخزين المتاح</small><b>${storage}</b><em>مساحة الجهاز</em></div><div class="v23-metric"><small>الاتصال</small><b>${n?.online?'متصل':'غير متصل'}</b><em>${n?.native?'قراءة Android':'حالة المتصفح'}</em></div></div>
        <div class="v23-section-label">مساحة العمل المحلية</div>
        <div class="v23-metrics"><div class="v23-metric"><small>المهام المكتملة</small><b>${tasks.filter(x=>x.done).length} / ${tasks.length}</b><em>قائمة المهام</em></div><div class="v23-metric"><small>المشاريع</small><b>${projects.length}</b><em>محفوظة محلياً</em></div><div class="v23-metric"><small>الملاحظات</small><b>${notes.length}</b><em>على هذا الجهاز</em></div><div class="v23-metric"><small>مصدر البيانات</small><b>${d?.native?'Android':'Browser'}</b><em>لا توجد مزامنة سحابية</em></div></div>
        <div class="v23-section-label">اختبار الجاهزية المحلي</div><div class="v23-check-list" id="v23Checks"></div>
        <div class="v23-control-row"><button class="primary-v23" type="button" id="v23RunChecks">إعادة الاختبار</button><button type="button" id="v23OpenTwin">تفاصيل الجهاز</button><button type="button" id="v23OpenNetwork">حارس الشبكة</button><button type="button" id="v23OpenDiagnostics">ماسح النواة</button></div>
        <p class="v23-footnote">هذه اختبارات توافق محلية وليست فحصاً أمنياً أو مضاد فيروسات. لا يجري التطبيق مسحاً للشبكة ولا يغيّر إعدادات الجهاز. قد لا تتوفر بعض قراءات العتاد في وضع المتصفح.</p>
      </div>`,'مركز القيادة · تجربة تفاعلية');
    const root=document.getElementById('v23CommandRoot');if(!root)return;
    const model=root.querySelector('#v23Model'),stage=root.querySelector('#v23ModelStage');let rx=-22,ry=32,drag=false,lastX=0,lastY=0,auto=false,timer=null;
    const draw=()=>{model.style.transform=`rotateX(${rx}deg) rotateY(${ry}deg)`};
    const stop=()=>{if(timer)clearInterval(timer);timer=null;auto=false;const b=root.querySelector('#v23AutoRotate');if(b)b.textContent='تشغيل الحركة'};
    const rotate=(dx,dy)=>{rx=Math.max(-75,Math.min(75,rx+dy));ry+=dx;draw()};
    root.querySelector('#v23RotateLeft').onclick=()=>rotate(-18,0);
    root.querySelector('#v23RotateRight').onclick=()=>rotate(18,0);
    root.querySelector('#v23ResetModel').onclick=()=>{stop();rx=-22;ry=32;draw()};
    root.querySelector('#v23AutoRotate').onclick=()=>{if(auto){stop();return}auto=true;root.querySelector('#v23AutoRotate').textContent='إيقاف الحركة';timer=setInterval(()=>{ry+=1.1;draw()},40)};
    stage.addEventListener('pointerdown',e=>{drag=true;lastX=e.clientX;lastY=e.clientY;stage.setPointerCapture?.(e.pointerId)});
    stage.addEventListener('pointermove',e=>{if(!drag)return;const dx=e.clientX-lastX,dy=e.clientY-lastY;lastX=e.clientX;lastY=e.clientY;rotate(dx*.8,dy*.65)});
    const end=()=>{drag=false};stage.addEventListener('pointerup',end);stage.addEventListener('pointercancel',end);stage.addEventListener('keydown',e=>{if(e.key==='ArrowLeft'){e.preventDefault();rotate(-12,0)}else if(e.key==='ArrowRight'){e.preventDefault();rotate(12,0)}else if(e.key==='ArrowUp'){e.preventDefault();rotate(0,-10)}else if(e.key==='ArrowDown'){e.preventDefault();rotate(0,10)}});
    const renderChecks=()=>{const rows=runChecks();root.querySelector('#v23Checks').innerHTML=rows.map(x=>`<div class="v23-check-row ${x.ok?'':'warn'}"><span class="v23-check-mark">${x.ok?'✓':'!'}</span><div><b>${x.name}</b><small>${x.detail}</small></div><strong>${x.ok?'جاهز':'محدود'}</strong></div>`).join('')};
    root.querySelector('#v23RunChecks').onclick=renderChecks;
    root.querySelector('#v23OpenTwin').onclick=()=>typeof modules.digitalTwin==='function'?modules.digitalTwin():modules.diagnostics?.();
    root.querySelector('#v23OpenNetwork').onclick=()=>typeof modules.networkGuard==='function'?modules.networkGuard():modules.nexusWorld?.();
    root.querySelector('#v23OpenDiagnostics').onclick=()=>modules.diagnostics?.();
    root.querySelectorAll('button').forEach(b=>{if(b.id!=='v23AutoRotate')b.addEventListener('click',()=>{if(typeof log==='function')log('V23 Command Center: '+b.textContent.trim())},{once:true})});
    renderChecks();window.addEventListener('nx-modal-close',stop,{once:true});
  };
  const grid=document.querySelector('#modules .modules');
  if(grid&&!grid.querySelector('[data-module="commandCenter"]')){
    const card=document.createElement('article');card.className='module v23-command-card';card.dataset.module='commandCenter';
    card.innerHTML='<div class="v23-card-reactor" aria-hidden="true"><i class="v23-card-reactor-ring"></i><i class="v23-card-reactor-ring r2"></i><b class="v23-card-reactor-core">RX</b></div><div class="v23-command-copy"><h3>مركز القيادة ثلاثي الأبعاد</h3><p>مجسم تفاعلي، مؤشرات الجهاز، اختبارات محلية، واختصارات مباشرة.</p><small>V28.0 · INTERACTIVE CORE</small></div>';
    card.addEventListener('click',()=>modules.commandCenter());grid.prepend(card);
  }
  const count=grid?grid.querySelectorAll('[data-module]').length:0;
  const stat=document.querySelector('.stats div:nth-child(2) b');if(stat)stat.textContent=count+' وحدة';
  const moduleChip=document.querySelector('#modules .chip');if(moduleChip)moduleChip.textContent=count+' وحدة';
  const brand=document.querySelector('.brand sup');if(brand)brand.textContent='V28.0';
  const version=document.querySelector('.version');if(version)version.textContent='إصدار البناء 25.0';
  const footer=document.querySelector('footer span:last-child');if(footer)footer.textContent='V28.0';
  const title=document.querySelector('title');if(title)title.textContent='REVOX STUDIOS';
})();
