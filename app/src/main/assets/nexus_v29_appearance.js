/* REVOX STUDIOS V29 — Appearance tool + theme engine. */
(()=>{
  'use strict';
  const KEY='nx2_v29_appearance',D=document.documentElement;
  const DEF={theme:'ember',accent:'',cards:'glass',radius:'',size:'md',motion:'full',stars:'on'};
  const THEMES={ember:{n:'ليلي عنبري',a:'#ff9d5c',b:'#ffd479',bg:'#10152a',pal:'aurora'},midnight:{n:'منتصف الليل',a:'#4cc9f0',b:'#7c8cff',bg:'#0e1530',pal:'aurora'},emerald:{n:'زمردي',a:'#34d399',b:'#a7f3d0',bg:'#0b1c17',pal:'emerald'},rose:{n:'وردي',a:'#ff7eb6',b:'#ffc2de',bg:'#1d0f20',pal:'rose'},amoled:{n:'أسود AMOLED',a:'#ff9d5c',b:'#5eead4',bg:'#000',pal:'ember'},light:{n:'نهاري',a:'#e8590c',b:'#f08c00',bg:'#f5f2ec',pal:'ice'}};
  const ACC={'':['افتراضي','linear-gradient(135deg,#9aa3bd,#5b6478)'],amber:['عنبر','linear-gradient(135deg,#ff9d5c,#ffd479)'],cyan:['سماوي','linear-gradient(135deg,#22d3ee,#818cf8)'],emerald:['زمردي','linear-gradient(135deg,#34d399,#a3e635)'],rose:['وردي','linear-gradient(135deg,#ff7eb6,#c084fc)'],violet:['بنفسجي','linear-gradient(135deg,#a78bfa,#60a5fa)'],gold:['ذهبي','linear-gradient(135deg,#fbbf24,#fb923c)']};
  let S=Object.assign({},DEF);
  try{S=Object.assign(S,JSON.parse(localStorage.getItem(KEY)||'{}'))}catch(_){}
  const save=()=>{try{localStorage.setItem(KEY,JSON.stringify(S))}catch(_){}};
  const apply=()=>{
    Object.keys(DEF).forEach(k=>{const v=S[k];if(v===''||v==null||(k==='size'&&v==='md')||(k==='motion'&&v==='full')||(k==='cards'&&v==='glass')||(k==='stars'&&v==='on')||(k==='theme'&&v==='ember'))D.removeAttribute('data-nx-'+k);else D.setAttribute('data-nx-'+k,v)});
    if(document.body)document.body.classList.toggle('light',S.theme==='light');
  };
  apply();
  const $=(s,r=document)=>r.querySelector(s);
  const set=(k,v)=>{S[k]=v;save();apply();if(k==='theme'&&window.NX3D&&NX3D.setPalette)NX3D.setPalette(THEMES[v].pal);render()};
  const seg=(k,opts)=>`<div class="nx29-seg" role="group">${opts.map(([v,l])=>`<button type="button" data-k="${k}" data-v="${v}" aria-pressed="${String(S[k]===v)}">${l}</button>`).join('')}</div>`;
  const html=()=>`<div class="nx29">
    <div class="nx29-prev"><canvas id="nx29Cv" aria-hidden="true"></canvas><div><h3>معاينة مباشرة</h3><p>هكذا تبدو بطاقاتك وأزرارك بالمظهر المختار.</p><button type="button" class="primary" style="padding:9px 16px;border-radius:13px;border:0;font:inherit;font-weight:800">زر رئيسي</button> <span class="chip">وسم</span><div class="bar"><i></i></div></div></div>
    <div class="nx29-sec"><h4>السِّمة</h4><div class="nx29-themes">${Object.entries(THEMES).map(([k,t])=>`<button type="button" class="nx29-theme" data-k="theme" data-v="${k}" aria-pressed="${String(S.theme===k)}"><i style="background:linear-gradient(135deg,${t.bg} 0 45%,${t.a} 45% 72%,${t.b} 72%)"></i><span>${t.n}</span></button>`).join('')}</div></div>
    <div class="nx29-sec"><h4>اللون المميّز</h4><div class="nx29-dots">${Object.entries(ACC).map(([k,a])=>`<button type="button" class="nx29-dot" data-k="accent" data-v="${k}" title="${a[0]}" aria-label="${a[0]}" aria-pressed="${String(S.accent===k)}" style="background:${a[1]}"></button>`).join('')}</div></div>
    <div class="nx29-sec"><h4>نمط البطاقات</h4>${seg('cards',[['glass','زجاجي'],['solid','صلب'],['flat','مسطّح']])}</div>
    <div class="nx29-sec"><h4>الزوايا</h4>${seg('radius',[['sharp','حادة'],['medium','متوسطة'],['','افتراضية'],['round','دائرية']])}</div>
    <div class="nx29-sec"><h4>حجم الواجهة</h4>${seg('size',[['sm','صغير'],['md','عادي'],['lg','كبير'],['xl','أكبر']])}</div>
    <div class="nx29-sec"><h4>الحركة</h4>${seg('motion',[['full','كاملة'],['reduced','مخفّفة'],['off','بدون']])}</div>
    <div class="nx29-row"><span>نقش النجوم في الخلفية</span><button type="button" data-k="stars" data-v="${S.stars==='on'?'off':'on'}" aria-pressed="${String(S.stars==='on')}">${S.stars==='on'?'مفعّل':'متوقف'}</button></div>
    <button type="button" class="nx29-reset" data-reset="1">استعادة المظهر الافتراضي</button></div>`;
  let prev=null;
  function render(){
    const root=$('#nx29Root');if(!root)return;
    if(prev){try{prev.destroy()}catch(_){}prev=null}
    const st=root.scrollTop;root.innerHTML=html();
    const cv=$('#nx29Cv',root);if(cv&&window.NX3D&&NX3D.supported){try{prev=NX3D.create(cv,{mini:true})}catch(_){}}
    root.scrollTop=st;
  }
  document.addEventListener('click',e=>{
    const root=$('#nx29Root');if(!root||!root.contains(e.target))return;
    const b=e.target.closest('[data-k],[data-reset]');if(!b)return;
    if(b.dataset.reset){S=Object.assign({},DEF);save();apply();if(window.NX3D&&NX3D.setPalette)NX3D.setPalette('aurora');render();return}
    set(b.dataset.k,b.dataset.v);
  });
  const open=()=>{modal('المظهر','<div id="nx29Root"></div>','NEXUS APPEARANCE');render()};
  const register=()=>{
    if(typeof modules!=='object'||typeof modal!=='function')return;
    modules.appearance=open;
    const grid=document.querySelector('.modules');
    if(grid&&!grid.querySelector('[data-module="appearance"]')){
      const c=document.createElement('article');c.className='module';c.dataset.module='appearance';
      c.innerHTML='<div class="module-icon violet">🎨</div><div><h3>المظهر</h3><p>غيّر السِّمة والألوان والزوايا وحجم الواجهة والحركة مع معاينة حيّة.</p><small>التخصيص</small></div><button class="arrow" type="button" aria-label="فتح المظهر">↗</button>';
      grid.insertBefore(c,grid.firstChild);
    }
    const qg=document.querySelector('#workspace .quick-grid');
    if(qg&&!qg.querySelector('[data-module="appearance"]')){const q=document.createElement('button');q.type='button';q.className='quick';q.dataset.module='appearance';q.innerHTML='<span>🎨</span><small>المظهر</small>';qg.appendChild(q)}
    // Settings: shortcut card + legacy light/dark + palette swatches now drive the new engine
    if(modules.settings&&!modules.settings.__nx29){
      const orig=modules.settings;
      const w=function(){orig.apply(this,arguments);const body=document.getElementById('modalBody');if(!body)return;
        const card=document.createElement('div');card.className='toolbox';card.innerHTML='<h3>🎨 المظهر</h3><p class="hint">سِمات جاهزة (بما فيها النهاري وAMOLED) وألوان وزوايا وحجم الواجهة والحركة.</p><button type="button" class="action" id="nx29Open">فتح شاشة المظهر ↗</button>';
        body.insertBefore(card,body.firstChild);card.querySelector('#nx29Open').onclick=open;
        // legacy controls (v8) now drive the new engine
        const own=(el,type,fn)=>{if(!el)return;el.addEventListener(type,ev=>{ev.stopImmediatePropagation();fn(ev)},true)};
        const L=body.querySelector('#v8Light');if(L){L.checked=S.theme==='light';own(L,'change',()=>set('theme',L.checked?'light':'ember'))}
        const M=body.querySelector('#v8Motion');if(M){M.checked=S.motion!=='off';own(M,'change',()=>set('motion',M.checked?'full':'off'))}
        const Dn=body.querySelector('#v8Density');if(Dn){Dn.value=S.size==='sm'?'compact':(S.size==='lg'||S.size==='xl')?'large':'normal';own(Dn,'change',()=>set('size',{compact:'sm',large:'lg',normal:'md'}[Dn.value]||'md'))}
        const TH=['ember','midnight','emerald','rose','amoled','light'];
        body.querySelectorAll('.v8-swatch').forEach((sw,i)=>{own(sw,'click',()=>set('theme',TH[i]||'ember'))});
      };
      w.__nx29=true;modules.settings=w;
    }
  };
  register();setTimeout(register,500);setTimeout(register,1800);

  // ---- light theme: legacy tools contain dark hard-coded surfaces; give them light text automatically ----
  const lumOf=(r,g,b)=>{const f=v=>{v/=255;return v<=.03928?v/12.92:Math.pow((v+.055)/1.055,2.4)};return .2126*f(r)+.7152*f(g)+.0722*f(b)};
  const colorsIn=str=>{const out=[];(str.match(/rgba?\([^)]+\)|#[0-9a-fA-F]{3,8}\b/g)||[]).forEach(c=>{let r,g,b,a=1;
    if(c[0]==='#'){let h=c.slice(1);if(h.length===3||h.length===4)h=h.split('').map(x=>x+x).join('');r=parseInt(h.slice(0,2),16);g=parseInt(h.slice(2,4),16);b=parseInt(h.slice(4,6),16);if(h.length===8)a=parseInt(h.slice(6,8),16)/255}
    else{const p=c.replace(/rgba?\(|\)/g,'').split(/[,\s/]+/).filter(Boolean).map(parseFloat);[r,g,b]=p;if(p.length>3)a=p[3]}
    if([r,g,b].every(x=>!isNaN(x))&&a>=.5)out.push(lumOf(r,g,b))});return out};
  const isDark=el=>{const cs=getComputedStyle(el);
    const bc=colorsIn(cs.backgroundColor);if(bc.length&&bc[0]<.2)return true;
    const bi=cs.backgroundImage;if(bi&&bi!=='none'&&/gradient/.test(bi)){const l=colorsIn(bi);if(l.length&&l.reduce((a,b)=>a+b,0)/l.length<.16)return true}
    return false};
  const isLight=el=>{const cs=getComputedStyle(el);const bc=colorsIn(cs.backgroundColor);if(bc.length&&bc[0]>.5)return true;const bi=cs.backgroundImage;if(bi&&bi!=='none'&&/gradient/.test(bi)){const l=colorsIn(bi);if(l.length&&l.reduce((a,b)=>a+b,0)/l.length>.5)return true}return false};
  let scanQ=0;
  const scan=root=>{
    if(D.getAttribute('data-nx-theme')!=='light')return;
    (root||document.body).querySelectorAll('div,section,article,aside,header,li,p,label,button,span').forEach(el=>{
      if(el.closest('canvas'))return;const r=el.getBoundingClientRect();if(r.width<40||r.height<24)return;
      if(isDark(el)){el.setAttribute('data-nx-dark','1');el.removeAttribute('data-nx-light')}
      else{if(el.hasAttribute('data-nx-dark'))el.removeAttribute('data-nx-dark');
        if(el.parentElement&&el.parentElement.closest('[data-nx-dark]')&&isLight(el))el.setAttribute('data-nx-light','1');else if(el.hasAttribute('data-nx-light'))el.removeAttribute('data-nx-light')}
    });
  };
  const queueScan=()=>{if(scanQ)return;scanQ=requestAnimationFrame(()=>{scanQ=0;try{scan(document.getElementById('modalBody')||document.body);if(!document.getElementById('modal').classList.contains('show'))scan(document.body)}catch(_){}})};
  const mb=document.getElementById('modalBody');
  if(mb)new MutationObserver(queueScan).observe(mb,{childList:true,subtree:true});
  new MutationObserver(queueScan).observe(document.documentElement,{attributes:true,attributeFilter:['data-nx-theme']});
  setTimeout(queueScan,800);
  document.addEventListener('DOMContentLoaded',apply);
  window.NEXUS_APPEARANCE={get:()=>Object.assign({},S),set,open,THEMES};
})();
