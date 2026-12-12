/* REVOX STUDIOS V62 — additive command deck and resilient navigation polish. */
(function(){
  'use strict';
  if(window.__REVOX_V62_ULTIMATE__)return;
  window.__REVOX_V62_ULTIMATE__=true;
  const $=(s,r=document)=>r.querySelector(s);
  const $$=(s,r=document)=>Array.from(r.querySelectorAll(s));
  function openModule(id){
    const api=window.modules||{};
    if(typeof api[id]==='function'){api[id]();return true;}
    const card=$(`.module[data-module="${CSS.escape(id)}"]`);
    if(card){card.click();return true;}
    return false;
  }
  function openAppearance(){
    const section=$('#auroraStudio');
    if(!section)return false;
    section.scrollIntoView({behavior:matchMedia('(prefers-reduced-motion: reduce)').matches?'auto':'smooth',block:'start'});
    section.classList.add('rx62-active-section');
    return true;
  }
  function addDeck(){
    const hero=$('.hero');if(!hero||$('#rx62Deck'))return;
    const deck=document.createElement('section');deck.id='rx62Deck';deck.className='rx62-deck';deck.setAttribute('aria-label','اختصارات REVOX الرئيسية');
    const cards=[
      ['apk','▦','PROJECT HUB','إدارة المشاريع وقائمة البناء'],
      ['appearance','✧','DESIGN LAB','ألوان ومظهر مساحة العمل'],
      ['glbStudio','◇','3D MODEL STUDIO','عرض ملفات GLB وGLTF'],
      ['diagnostics','⌁','SYSTEM CENTER','فحص التخزين والقدرات']
    ];
    cards.forEach(([id,icon,title,desc])=>{
      const b=document.createElement('button');b.type='button';b.className='rx62-deck-card';b.dataset.action=id;
      b.innerHTML='<span class="rx62-deck-icon" aria-hidden="true">'+icon+'</span><span><b>'+title+'</b><br><small>'+desc+'</small></span>';
      b.addEventListener('click',()=>{const opened=id==='appearance'?openAppearance():openModule(id);if(!opened){b.setAttribute('aria-disabled','true');const status=$('#rx62DeckStatus');if(status)status.textContent='هذه الوحدة غير متاحة في هذه النسخة حالياً.';}});
      deck.appendChild(b);
    });
    const status=document.createElement('p');status.id='rx62DeckStatus';status.className='rx62-deck-status';status.setAttribute('role','status');status.setAttribute('aria-live','polite');deck.appendChild(status);
    hero.insertAdjacentElement('afterend',deck);
  }
  function addModuleFilter(){
    const grid=$('.modules'),panel=$('#modules');if(!grid||!panel||$('#rx62ModuleFilter'))return;
    const wrap=document.createElement('div');wrap.className='rx62-filter';wrap.id='rx62ModuleFilter';
    const input=document.createElement('input');input.type='search';input.id='rx62ModuleQuery';input.placeholder='ابحث عن أداة أو وظيفة داخل REVOX…';input.setAttribute('aria-label','البحث داخل وحدات REVOX');input.autocomplete='off';
    const count=document.createElement('span');count.className='rx62-filter-count';count.id='rx62ModuleCount';count.setAttribute('aria-live','polite');
    const clear=document.createElement('button');clear.type='button';clear.textContent='مسح';clear.setAttribute('aria-label','مسح البحث');
    const update=()=>{const q=input.value.trim().toLocaleLowerCase();let shown=0;$$('.module[data-module]',grid).forEach(card=>{const match=!q||card.textContent.toLocaleLowerCase().includes(q)||String(card.dataset.module||'').toLocaleLowerCase().includes(q);card.hidden=!match;if(match)shown++;});count.textContent=shown+' / '+grid.querySelectorAll('.module[data-module]').length;};
    input.addEventListener('input',update);clear.addEventListener('click',()=>{input.value='';update();input.focus();});
    wrap.append(input,count,clear);grid.parentNode.insertBefore(wrap,grid);update();
  }
  function markActiveSection(){
    const nav=$('.bottomnav');if(!nav||nav.dataset.rx62Bound)return;nav.dataset.rx62Bound='1';
    nav.addEventListener('click',e=>{
      const btn=e.target.closest('[data-nx-nav]');if(!btn)return;
      const id=btn.getAttribute('data-nx-nav');
      $$('.rx62-active-section').forEach(x=>x.classList.remove('rx62-active-section'));
      const section=$('#'+CSS.escape(id));if(section)section.classList.add('rx62-active-section');
    });
    $$('[data-module]').forEach(el=>el.addEventListener('click',()=>{
      const section=$('#modules');if(section){$$('.rx62-active-section').forEach(x=>x.classList.remove('rx62-active-section'));section.classList.add('rx62-active-section');}
    },{passive:true}));
  }
  function updateVersion(){
    const title=$('title');if(title)title.textContent='REVOX STUDIOS V62.1 — HOTFIX';
    const version=$('.hero .version');if(version)version.textContent='الإصدار 62.1';
    const footer=$('footer');if(footer){const spans=$$('span',footer);const last=spans[spans.length-1];if(last&&/^V\d+/i.test(last.textContent.trim()))last.textContent='V62.1';}
    const kicker=$('.v45-kicker');if(kicker)kicker.textContent='REVOX STUDIOS / V62.1 GAMING';
  }
  function init(){addDeck();addModuleFilter();markActiveSection();updateVersion();}
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',init,{once:true});else init();
})();
