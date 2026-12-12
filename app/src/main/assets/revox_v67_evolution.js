/* REVOX STUDIOS V67 — Creative Command Deck & live module identity.
   Additive integration: uses the existing V17 page router and existing module handlers.
   No storage keys, legacy IDs, module engines or user records are replaced.
*/
(function(){
  'use strict';
  if(window.__REVOX_V67__) return;
  window.__REVOX_V67__=true;
  const $=(s,r=document)=>r.querySelector(s);
  const reduced=()=>window.matchMedia&&matchMedia('(prefers-reduced-motion: reduce)').matches;
  const launch=(id)=>{
    const api=window.modules||{};
    if(typeof api[id]==='function'){api[id]();return true;}
    const card=$('.module[data-module="'+CSS.escape(id)+'"]');
    if(card){card.click();return true;}
    return false;
  };
  const tools=[
    {id:'projectHub',icon:'▤',name:'PROJECT HUB',desc:'المشاريع والملفات والحفظ المحلي',tag:'WORKFLOW',tone:'violet'},
    {id:'designLab',icon:'✧',name:'DESIGN LAB',desc:'لوحات الألوان والهوية البصرية',tag:'CREATIVE',tone:'pink'},
    {id:'glbStudio',icon:'◇',name:'3D SCENE STUDIO',desc:'معاينة ملفات GLB وGLTF',tag:'SPATIAL',tone:'amber'},
    {id:'videoStudio',icon:'▶',name:'VIDEO STUDIO',desc:'المشاهد والسيناريو والتعليق الصوتي',tag:'MOTION',tone:'purple'},
    {id:'codeWorkbench',icon:'⌘',name:'CODE WORKBENCH',desc:'محرر الشيفرة ومعاينة المشاريع',tag:'DEVELOPMENT',tone:'cyan'},
    {id:'performanceCenter',icon:'⌬',name:'SYSTEM CENTER',desc:'تشخيص المتصفح والتخزين',tag:'DEVICE',tone:'green'}
  ];
  function addDeck(){
    const overview=$('.nx17-view[data-view="overview"]');
    if(!overview||$('#rx67CreativeDeck')) return;
    const metrics=$('.nx17-metric-grid',overview);
    if(!metrics) return;
    const deck=document.createElement('section');
    deck.id='rx67CreativeDeck';deck.className='rx67-deck';
    deck.innerHTML='<div class="rx67-deck-head"><div><small>REVOX / CREATIVE PIPELINE · V67</small><h2>استوديوهاتك، في مركز واحد</h2><p>انتقل مباشرة إلى أدوات REVOX الموجودة بالفعل، مع هوية بصرية مستقلة لكل مجال.</p></div><span class="rx67-deck-mark">RX <b>67</b></span></div><div class="rx67-deck-grid">'+tools.map(t=>'<button type="button" class="rx67-tile '+t.tone+'" data-rx67-open="'+t.id+'"><span class="rx67-tile-icon">'+t.icon+'</span><span class="rx67-tile-copy"><small>'+t.tag+'</small><b>'+t.name+'</b><em>'+t.desc+'</em></span><i class="rx67-tile-arrow">↗</i></button>').join('')+'</div><div class="rx67-deck-foot"><span><i></i> LOCAL-FIRST WORKSPACE</span><span>MODULES OPEN THROUGH THE ORIGINAL ENGINE</span></div>';
    metrics.insertAdjacentElement('afterend',deck);
    deck.addEventListener('click',e=>{
      const b=e.target.closest('[data-rx67-open]');if(!b)return;
      const id=b.dataset.rx67Open;
      if(!launch(id)){
        b.classList.add('unavailable');
        const msg=document.createElement('span');msg.className='rx67-inline-note';msg.textContent='الوحدة غير متاحة في هذه النسخة.';
        const old=b.querySelector('.rx67-inline-note');if(old)old.remove();b.append(msg);
      }
    });
  }
  const accent={
    projectHub:'#a99aff',projectManager:'#a99aff',projectScanner:'#77dfbd',autoFixer:'#bd9aff',
    appFactory:'#59d9ed',codeWorkbench:'#59d9ed',code:'#59d9ed',developerLab:'#59d9ed',
    designLab:'#ff8fc7',appearance:'#ff8fc7',sceneLab:'#ffc477',glbStudio:'#ffc477',digitalTwin:'#ffc477',
    videoStudio:'#bd9aff',games:'#ff9b77',arcade:'#ff9b77',cyber:'#6fe0b7',diagnostics:'#6fe0b7',
    performanceCenter:'#6fe0b7',releaseCenter:'#7f9bff',apk:'#7f9bff',files:'#66d9df',terminal:'#9daeff'
  };
  function decorateModules(){
    document.querySelectorAll('#modules .modules [data-module]').forEach(card=>{
      const id=card.dataset.module;const color=accent[id];
      if(color)card.style.setProperty('--rx67-accent',color);
      card.classList.add('rx67-enhanced-module');
      if(!card.hasAttribute('data-rx67-ready'))card.setAttribute('data-rx67-ready','1');
    });
  }
  function version(){
    document.title=document.title.replace(/V\d+(?:\.\d+)?/i,'V67.0');
    const v=$('.hero .version');if(v)v.textContent='الإصدار 67.0';
    const mark=$('.nx17-reactor-core small');if(mark)mark.textContent='CORE 67';
    const kicker=$('.nx17-welcome .nx17-kicker');if(kicker)kicker.innerHTML='<i></i> REVOX CORE / V67 SYSTEM READY';
    const meta=$('meta[name="theme-color"]');if(meta)meta.content='#080b18';
  }
  function boot(){
    version();addDeck();decorateModules();
    const mount=$('#nx17ModulesMount');
    if(mount&&window.MutationObserver){new MutationObserver(()=>decorateModules()).observe(mount,{childList:true,subtree:true});}
    const shell=$('#nx17Shell');
    if(shell&&window.MutationObserver){new MutationObserver(()=>{addDeck();decorateModules()}).observe(shell,{childList:true,subtree:true});}
  }
  if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',()=>setTimeout(boot,0),{once:true});else setTimeout(boot,0);
  window.addEventListener('load',()=>setTimeout(boot,80),{once:true});
})();
