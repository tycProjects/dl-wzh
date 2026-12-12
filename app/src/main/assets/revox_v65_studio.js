/* REVOX STUDIOS V65 — Studio experience, accurate dashboard and video pre-production. */
(function(){
  'use strict';
  if(window.__REVOX_V65__) return;
  window.__REVOX_V65__=true;
  const $=(s,r=document)=>r.querySelector(s);
  const esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const read=(k,f)=>{try{return JSON.parse(localStorage.getItem(k))??f}catch{return f}};
  const write=(k,v)=>{try{localStorage.setItem(k,JSON.stringify(v));return true}catch{return false}};
  const notify=(message)=>{let n=$('#rx65Notice');if(!n){n=document.createElement('div');n.id='rx65Notice';n.className='rx65-notice';n.setAttribute('role','status');n.setAttribute('aria-live','polite');document.body.append(n)}n.textContent=message;n.classList.add('show');clearTimeout(notify.timer);notify.timer=setTimeout(()=>n.classList.remove('show'),2600)};

  function installVideoStudio(){
    if(!window.modules||window.modules.videoStudio)return;
    window.modules.videoStudio=function(){
      const key='nx2_rx65_video_projects';let projects=read(key,[]);let current=[];
      const defaults=[
        {title:'المقدمة',visual:'لقطة افتتاحية تعرّف بالمشكلة أو الفكرة',voice:'ابدأ بجملة قصيرة تشد الانتباه.',prompt:'Cinematic establishing shot, controlled camera movement, polished lighting.'},
        {title:'الشرح',visual:'مشهد بصري يوضح الفكرة الأساسية',voice:'اشرح الفكرة على خطوات واضحة.',prompt:'Clean educational visual, readable composition, clear subject separation.'},
        {title:'مثال عملي',visual:'مثال أو تطبيق واقعي للفكرة',voice:'اعرض مثالاً بسيطاً يثبت الفكرة.',prompt:'Detailed close-up demonstration, smooth camera motion, realistic materials.'},
        {title:'الخاتمة',visual:'ملخص بصري ونداء إلى الخطوة التالية',voice:'لخّص أهم نقطة واختم بدعوة واضحة.',prompt:'Elegant closing shot, subtle motion, cinematic fade out.'}
      ];
      const draw=()=>{
        const host=$('#rx65VideoScenes');if(!host)return;
        host.innerHTML=current.map((s,i)=>`<article class="rx65-scene"><div class="rx65-scene-top"><b>المشهد ${i+1} · ${esc(s.title)}</b><button type="button" data-rx65-remove="${i}" aria-label="حذف المشهد ${i+1}">حذف</button></div><label>الوصف البصري<textarea data-rx65-field="visual" data-rx65-index="${i}">${esc(s.visual)}</textarea></label><label>التعليق الصوتي<textarea data-rx65-field="voice" data-rx65-index="${i}">${esc(s.voice)}</textarea></label><label>وصف التوليد المرئي<textarea data-rx65-field="prompt" data-rx65-index="${i}">${esc(s.prompt)}</textarea></label></article>`).join('')||'<p class="hint">أضف مشهداً للبدء في بناء الفيديو.</p>';
        host.querySelectorAll('[data-rx65-remove]').forEach(b=>b.onclick=()=>{current.splice(+b.dataset.rx65Remove,1);draw()});
        host.querySelectorAll('[data-rx65-field]').forEach(el=>el.oninput=()=>{current[+el.dataset.rx65Index][el.dataset.rx65Field]=el.value});
      };
      const renderSaved=()=>{const host=$('#rx65VideoSaved');if(!host)return;host.innerHTML=projects.length?projects.map((p,i)=>`<div class="rx65-saved"><div><b>${esc(p.name)}</b><small>${p.scenes.length} مشاهد · ${new Date(p.updated).toLocaleDateString()}</small></div><button type="button" data-rx65-load="${i}">فتح</button><button type="button" data-rx65-delete="${i}">حذف</button></div>`).join(''):'<p class="hint">لا توجد خطط فيديو محفوظة بعد.</p>';host.querySelectorAll('[data-rx65-load]').forEach(b=>b.onclick=()=>{const p=projects[+b.dataset.rx65Load];$('#rx65VideoName').value=p.name;$('#rx65VideoTopic').value=p.topic;current=JSON.parse(JSON.stringify(p.scenes));draw();notify('تم فتح مخطط الفيديو')});host.querySelectorAll('[data-rx65-delete]').forEach(b=>b.onclick=()=>{projects.splice(+b.dataset.rx65Delete,1);write(key,projects);renderSaved()})};
      const template=()=>{current=JSON.parse(JSON.stringify(defaults));draw();notify('تم إنشاء مخطط من أربعة مشاهد')};
      const collect=()=>({name:$('#rx65VideoName').value.trim()||'مشروع فيديو جديد',topic:$('#rx65VideoTopic').value.trim(),language:$('#rx65VideoLanguage').value,scenes:current,updated:Date.now()});
      const exportPlan=()=>{const plan=collect();const blob=new Blob([JSON.stringify({app:'REVOX STUDIOS',type:'video-preproduction-plan',...plan},null,2)],{type:'application/json'});const url=URL.createObjectURL(blob);const a=document.createElement('a');a.href=url;a.download=(plan.name.replace(/[^\p{L}\p{N}-]+/gu,'_')||'revox-video-plan')+'.json';a.click();setTimeout(()=>URL.revokeObjectURL(url),1500);notify('تم تصدير مخطط الفيديو')};
      const copyPrompts=async()=>{const p=collect();const text=[`PROJECT: ${p.name}`,`TOPIC: ${p.topic}`,`LANGUAGE: ${p.language}`,...p.scenes.map((s,i)=>`\nSCENE ${i+1}: ${s.title}\nVISUAL: ${s.visual}\nVOICE: ${s.voice}\nGENERATION PROMPT: ${s.prompt}`)].join('\n');try{await navigator.clipboard.writeText(text);notify('تم نسخ وصف المشاهد')}catch{const ta=document.createElement('textarea');ta.value=text;document.body.append(ta);ta.select();try{document.execCommand('copy');notify('تم نسخ وصف المشاهد')}catch{notify('تعذر النسخ؛ استخدم التصدير')}ta.remove()}};
      if(typeof window.modal!=='function')return;
      window.modal('REVOX VIDEO STUDIO',`<div class="rx65-video-intro"><span>PRE-PRODUCTION WORKSPACE</span><h3>حوّل الفكرة إلى خطة تصوير واضحة</h3><p>أنشئ المشاهد، اكتب التعليق الصوتي، وجهّز أوصاف التوليد لتستخدمها في أداة فيديو خارجية. هذه الوحدة تخطط وتصدر؛ لا تدّعي توليد ملف فيديو داخل التطبيق.</p></div><div class="toolbox"><label class="rx65-label">اسم المشروع<input class="field" id="rx65VideoName" maxlength="90" placeholder="مثال: مقدمة REVOX الجديدة"></label><label class="rx65-label">موضوع الفيديو<input class="field" id="rx65VideoTopic" maxlength="220" placeholder="ما الفكرة التي تريد شرحها؟"></label><label class="rx65-label">لغة التعليق<select class="field" id="rx65VideoLanguage"><option>العربية</option><option>English</option><option>Français</option></select></label><div class="rx65-actions"><button class="action" id="rx65VideoTemplate">＋ مخطط جاهز</button><button class="action" id="rx65VideoAdd">＋ مشهد جديد</button></div></div><div class="toolbox"><h3>لوحة المشاهد</h3><div id="rx65VideoScenes"></div><div class="rx65-actions"><button class="action primary" id="rx65VideoSave">حفظ المشروع</button><button class="action" id="rx65VideoExport">تصدير JSON</button><button class="action" id="rx65VideoCopy">نسخ أوصاف المشاهد</button></div><p class="hint">نصيحة: اكتب وصفاً بصرياً محدداً، ثم افصل التعليق الصوتي عن وصف التوليد المرئي.</p></div><div class="toolbox"><h3>مشاريع الفيديو المحفوظة</h3><div id="rx65VideoSaved"></div></div>`,'VIDEO PRODUCTION');
      $('#rx65VideoTemplate').onclick=template;$('#rx65VideoAdd').onclick=()=>{current.push({title:'مشهد جديد',visual:'',voice:'',prompt:''});draw()};$('#rx65VideoSave').onclick=()=>{const p=collect();if(!p.topic){notify('اكتب موضوع الفيديو أولاً');return}projects.unshift(p);projects=projects.slice(0,30);if(write(key,projects)){renderSaved();if(typeof window.log==='function')window.log('Saved video storyboard: '+p.name);notify('تم حفظ مخطط الفيديو محلياً')}else notify('مساحة التخزين غير كافية؛ صدّر نسخة JSON')};$('#rx65VideoExport').onclick=exportPlan;$('#rx65VideoCopy').onclick=copyPrompts;template();renderSaved();
    };
  }

  function installVideoCard(){
    const grid=$('#modules .modules');if(!grid||grid.querySelector('[data-module="videoStudio"]'))return;
    const card=document.createElement('article');card.className='module nx65-video-card';card.dataset.module='videoStudio';card.setAttribute('role','button');card.tabIndex=0;
    card.innerHTML='<div class="module-icon" aria-hidden="true">▶</div><div><h3>REVOX VIDEO STUDIO</h3><p>خطط المشاهد والتعليق الصوتي وجهّز أوصاف توليد الفيديو واحفظ مشاريعك.</p><small>VIDEO PRE-PRODUCTION</small></div><button class="arrow" type="button" aria-label="فتح استوديو الفيديو">↗</button>';
    const open=()=>window.modules.videoStudio();card.addEventListener('click',open);card.addEventListener('keydown',e=>{if(e.target===card&&(e.key==='Enter'||e.key===' ')){e.preventDefault();open()}});grid.append(card);
  }

  function installStudioHub(){
    const overview=$('.nx17-view[data-view="overview"]');if(!overview)return;
    const oldDeck=$('#rx62Deck');if(oldDeck)oldDeck.remove();
    const launch=$('.nx17-launch-grid',overview);if(!launch||$('#rx65StudioHub'))return;
    const hub=document.createElement('section');hub.id='rx65StudioHub';hub.className='rx65-studio-hub';hub.innerHTML=`<div class="rx65-hub-head"><div><small>CREATIVE PIPELINE / V65</small><h2>استوديو الإنتاج المتكامل</h2><p>انتقل من كتابة الكود إلى التصميم والمشاهد ثلاثية الأبعاد وإعداد الفيديو.</p></div><span class="rx65-hub-mark">RX / 65</span></div><div class="rx65-hub-grid"><button type="button" data-rx65-open="codeWorkbench" class="code"><i>⌘</i><b>منصة البرمجة</b><small>HTML · CSS · JS</small></button><button type="button" data-rx65-open="designLab" class="design"><i>✧</i><b>مختبر التصميم</b><small>لوحات الألوان والهوية</small></button><button type="button" data-rx65-open="glbStudio" class="model"><i>◇</i><b>استوديو 3D</b><small>عرض GLB وGLTF</small></button><button type="button" data-rx65-open="videoStudio" class="video"><i>▶</i><b>استوديو الفيديو</b><small>المشاهد والتعليق الصوتي</small></button></div>`;
    launch.insertAdjacentElement('afterend',hub);
    hub.addEventListener('click',e=>{const b=e.target.closest('[data-rx65-open]');if(!b)return;const id=b.dataset.rx65Open;if(window.modules&&typeof window.modules[id]==='function')window.modules[id]();else notify('الأداة غير متاحة في هذه النسخة')});
  }

  function updateVersion(){
    const title=$('title');if(title)title.textContent='REVOX STUDIOS V65.0 — Creative Development OS';
    document.querySelectorAll('.nx17-kicker').forEach(x=>{if(x.textContent.includes('CORE'))x.textContent='REVOX CORE / STUDIO EDITION 65'});
    const footer=$('footer');if(footer){const last=footer.querySelector('span:last-child');if(last)last.textContent='V65.0'}
    const heroVersion=$('.hero .version');if(heroVersion)heroVersion.textContent='الإصدار 65.0';
    const kicker=$('.v45-kicker');if(kicker)kicker.textContent='REVOX STUDIOS / V65.0';
  }

  function updateCounts(){
    const grid=$('#modules .modules');if(!grid)return;
    const count=grid.querySelectorAll('[data-module]').length;
    const metric=$('#nx17ModuleCount');if(metric)metric.textContent=count;
    const chip=$('#modules .chip');if(chip)chip.textContent=count+' وحدة فعلية';
    const filterCount=$('#nx17FilterCount');if(filterCount&&!$('#nx17ModuleFilter')?.value)filterCount.textContent=count+' أداة';
    const oldCount=$('#modules .section-head .chip');if(oldCount)oldCount.textContent=count+' وحدة';
  }

  function renderActivity(){
    const host=$('#nx17ActivityMount');if(!host)return;
    const rows=read('nx2_nx15_usage',[]);
    const metric=$('#nx17ActivityCount');if(metric)metric.textContent=rows.length;
    const safe=(Array.isArray(rows)?rows:[]).slice(0,40).map(row=>({name:row.name||row.type||'إجراء',at:Number(row.at)||0}));
    host.innerHTML=safe.length?`<div class="rx65-activity-list">${safe.map(row=>`<article><i>◷</i><div><b>${esc(row.name)}</b><small>${row.at?new Date(row.at).toLocaleString('ar'):'نشاط محلي مسجل'}</small></div></article>`).join('')}</div>`:'<div class="rx65-empty"><b>لا يوجد نشاط بعد</b><p>عند فتح الأدوات واستخدامها سيظهر سجل نشاطك المحلي هنا.</p></div>';
  }

  function bindSearch(){
    const input=$('#nx17GlobalSearch');if(!input||input.dataset.rx65Bound)return;input.dataset.rx65Bound='1';
    document.addEventListener('keydown',e=>{if((e.ctrlKey||e.metaKey)&&e.key.toLowerCase()==='k'){e.preventDefault();input.focus();input.select()}if(e.key==='Escape'&&document.activeElement===input){input.value='';input.blur();const f=$('#nx17ModuleFilter');if(f){f.value='';f.dispatchEvent(new Event('input'))}}});
    input.addEventListener('input',()=>{if(input.value.trim().length>0){const f=$('#nx17ModuleFilter');if(f){f.value=input.value;f.dispatchEvent(new Event('input'))}}});
  }

  function init(){
    installVideoStudio();installVideoCard();installStudioHub();updateVersion();updateCounts();renderActivity();bindSearch();
    const grid=$('#modules .modules');if(grid&&window.MutationObserver){const observer=new MutationObserver(()=>updateCounts());observer.observe(grid,{childList:true});}
    const filter=$('#nx17ModuleFilter');if(filter){filter.addEventListener('input',updateCounts);}
    const nav=$('[data-page="activity"]');if(nav)nav.addEventListener('click',()=>setTimeout(renderActivity,0));
  }
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',init,{once:true});else init();
})();
