/* REVOX STUDIOS — onboarding shown AFTER the existing video intro. */
(function(){'use strict';
  const KEY='revox_onboarding_v1';
  const interests=[['ai','AI & الذكاء الاصطناعي','✦'],['design','التصميم والإبداع','◈'],['coding','البرمجة والتطوير','⌘'],['games','الألعاب والتقنية','▣'],['tools','الأدوات الذكية','⚙'],['learning','التعلّم واكتساب المهارات','◎']];
  const goals=[['learn','التعلّم'],['build','إنشاء المشاريع'],['apps','تطوير التطبيقات'],['explore','اكتشاف أدوات جديدة']];
  function show(){
    if(document.querySelector('.rx-onboard')) return;
    let saved={}; try{saved=JSON.parse(localStorage.getItem(KEY)||'{}')}catch(e){}
    if(saved.completed) return;
    const root=document.createElement('section'); root.className='rx-onboard'; root.setAttribute('role','dialog'); root.setAttribute('aria-modal','true'); root.setAttribute('aria-label','إعداد REVOX الأولي');
    root.innerHTML='<div class="rx-ob-glow rx-ob-glow-a"></div><div class="rx-ob-glow rx-ob-glow-b"></div><div class="rx-ob-shell"><div class="rx-ob-progress"><i class="active"></i><i></i><i></i></div><div class="rx-ob-brand"><span class="rx-ob-mark">R<span>X</span></span><span>REVOX <b>STUDIOS</b></span></div><div class="rx-ob-step rx-ob-step-1"><div class="rx-ob-symbol">✧</div><p class="rx-ob-kicker">YOUR CREATIVE SPACE</p><h1>Hello, I am<br><em>REVOX.</em></h1><p class="rx-ob-copy">مساحتك الذكية للإبداع والتعلّم وبناء أفكارك القادمة. لنجهّز تجربتك في خطوات بسيطة.</p><button class="rx-ob-primary" data-next="2">Continue <span>→</span></button><button class="rx-ob-skip" data-finish>تخطي الإعداد</button></div><div class="rx-ob-step rx-ob-step-2" hidden><p class="rx-ob-kicker">LETS GET TO KNOW YOU</p><h1>ما الاسم الذي<br><em>نناديك به؟</em></h1><p class="rx-ob-copy">سنستخدم اسمك لنجعل تجربة REVOX أكثر شخصية.</p><label class="rx-ob-label" for="rxObName">اسمك</label><input id="rxObName" class="rx-ob-input" maxlength="32" autocomplete="given-name" placeholder="اكتب اسمك هنا"><div class="rx-ob-actions"><button class="rx-ob-back" data-back="1">رجوع</button><button class="rx-ob-primary" data-next="3">متابعة <span>→</span></button></div></div><div class="rx-ob-step rx-ob-step-3" hidden><p class="rx-ob-kicker">MAKE IT YOURS</p><h1>ممتاز! ماذا<br><em>تحب أن تفعل؟</em></h1><p class="rx-ob-copy">اختر المجالات التي تهمك، ويمكنك تغييرها لاحقاً.</p><div class="rx-ob-options">'+interests.map(x=>'<button type="button" class="rx-ob-option" data-interest="'+x[0]+'"><span>'+x[2]+'</span>'+x[1]+'</button>').join('')+'</div><p class="rx-ob-label">ما هدفك من REVOX؟</p><div class="rx-ob-goals">'+goals.map(x=>'<button type="button" class="rx-ob-goal" data-goal="'+x[0]+'">'+x[1]+'</button>').join('')+'</div><div class="rx-ob-actions"><button class="rx-ob-back" data-back="2">رجوع</button><button class="rx-ob-primary" data-finish>ابدأ الآن <span>→</span></button></div></div><p class="rx-ob-foot">PRIVATE BY DESIGN · YOUR CHOICES STAY ON THIS DEVICE</p></div>';
    document.body.appendChild(root);
    const steps=[...root.querySelectorAll('.rx-ob-step')], dots=[...root.querySelectorAll('.rx-ob-progress i')]; let step=1; const selected=new Set(saved.interests||[]); let goal=saved.goal||'';
    function render(n){step=n;steps.forEach((s,i)=>s.hidden=i!==n-1);dots.forEach((d,i)=>d.classList.toggle('active',i<n));}
    root.querySelectorAll('[data-next]').forEach(b=>b.addEventListener('click',()=>{if(step===2){const name=root.querySelector('#rxObName').value.trim();if(!name){root.querySelector('#rxObName').focus();root.querySelector('#rxObName').classList.add('invalid');return;} }render(Number(b.dataset.next));}));
    root.querySelectorAll('[data-back]').forEach(b=>b.addEventListener('click',()=>render(Number(b.dataset.back))));
    root.querySelectorAll('[data-interest]').forEach(b=>{if(selected.has(b.dataset.interest))b.classList.add('selected');b.addEventListener('click',()=>{const k=b.dataset.interest;selected.has(k)?selected.delete(k):selected.add(k);b.classList.toggle('selected',selected.has(k));});});
    root.querySelectorAll('[data-goal]').forEach(b=>{if(goal===b.dataset.goal)b.classList.add('selected');b.addEventListener('click',()=>{goal=b.dataset.goal;root.querySelectorAll('[data-goal]').forEach(x=>x.classList.toggle('selected',x===b));});});
    function finish(){const name=(root.querySelector('#rxObName')?.value||saved.name||'').trim();try{localStorage.setItem(KEY,JSON.stringify({completed:true,name,interests:[...selected],goal,completedAt:new Date().toISOString()}));if(name)localStorage.setItem('revox_user_name',name);}catch(e){}document.dispatchEvent(new Event('revox-profile-updated'));root.classList.add('is-closing');setTimeout(()=>root.remove(),350);}
    root.querySelectorAll('[data-finish]').forEach(b=>b.addEventListener('click',finish));
    render(1);
  }
  function boot(){if(document.querySelector('.rx-intro-video')){document.addEventListener('revox-video-intro-finished',show,{once:true});}else{show();}}
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',boot,{once:true});else boot();
  window.REVOX_ONBOARDING={show:show,replay:function(){try{localStorage.removeItem(KEY)}catch(e){}show();}};
})();
