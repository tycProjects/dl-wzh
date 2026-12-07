/* REVOX STUDIOS V30 — REVOX STUDIO
   1) Western digits (0-9) everywhere while the UI stays Arabic
   2) New launch intro (single, light, skippable) with REVOX credit
   3) Performance helpers */
(function(){
'use strict';

/* ---------- 1) Western digits ---------- */
const NU='-u-nu-latn';
function fixLoc(l){
  try{
    if(l===undefined||l===null){const d=(navigator.language||'').toLowerCase();return d.indexOf('ar')===0?'ar'+NU:l;}
    if(Array.isArray(l))return l.map(x=>fixLoc(x));
    if(typeof l==='string'&&/^ar/i.test(l)&&l.indexOf('-u-')<0)return l+NU;
  }catch(e){}
  return l;
}
['toLocaleString','toLocaleDateString','toLocaleTimeString'].forEach(function(m){
  [Number.prototype,Date.prototype].forEach(function(P){
    const o=P[m];if(!o||o.__nx30)return;
    const f=function(l,opt){return o.call(this,fixLoc(l),opt)};f.__nx30=true;P[m]=f;
  });
});
['NumberFormat','DateTimeFormat'].forEach(function(k){
  const O=Intl[k];if(!O||O.__nx30)return;
  const W=function(l,o){return new O(fixLoc(l),o)};
  W.prototype=O.prototype;W.supportedLocalesOf=O.supportedLocalesOf.bind(O);W.__nx30=true;
  try{Intl[k]=W}catch(e){}
});
const MAP={'٠':'0','١':'1','٢':'2','٣':'3','٤':'4','٥':'5','٦':'6','٧':'7','٨':'8','٩':'9','۰':'0','۱':'1','۲':'2','۳':'3','۴':'4','۵':'5','۶':'6','۷':'7','۸':'8','۹':'9'};
const RX=/[٠-٩۰-۹]/;
const RXG=/[٠-٩۰-۹]/g;
const toLat=function(s){return s.replace(RXG,function(c){return MAP[c]})};
function fixNode(n){
  if(!n)return;
  if(n.nodeType===3){
    const p=n.parentNode;if(p&&(p.nodeName==='SCRIPT'||p.nodeName==='STYLE'||p.nodeName==='TEXTAREA'))return;
    const v=n.nodeValue;if(v&&RX.test(v))n.nodeValue=toLat(v);
  }else if(n.nodeType===1){
    if(n.nodeName==='SCRIPT'||n.nodeName==='STYLE'||n.nodeName==='TEXTAREA')return;
    ['placeholder','title','aria-label'].forEach(function(a){const v=n.getAttribute&&n.getAttribute(a);if(v&&RX.test(v))n.setAttribute(a,toLat(v))});
    const w=document.createTreeWalker(n,NodeFilter.SHOW_TEXT);let t;
    while((t=w.nextNode())){const p=t.parentNode;if(p&&(p.nodeName==='SCRIPT'||p.nodeName==='STYLE'||p.nodeName==='TEXTAREA'))continue;const v=t.nodeValue;if(v&&RX.test(v))t.nodeValue=toLat(v)}
  }
}
let q=[],sched=false;
function flush(){sched=false;const a=q;q=[];for(let i=0;i<a.length;i++){if(a[i].isConnected)fixNode(a[i])}}
function push(n){q.push(n);if(!sched){sched=true;requestAnimationFrame(flush)}}
function startDigits(){
  fixNode(document.body);
  new MutationObserver(function(rs){
    for(const r of rs){
      if(r.type==='childList')r.addedNodes.forEach(push);
      else if(r.type==='characterData'&&r.target.nodeValue&&RX.test(r.target.nodeValue))push(r.target);
    }
  }).observe(document.body,{subtree:true,childList:true,characterData:true});
}

/* ---------- 2) REVOX launch intro ---------- */
function intro(){
  let seen=false;
  try{seen=sessionStorage.getItem('nx30_intro')==='1';sessionStorage.setItem('nx30_intro','1')}catch(e){}
  if(seen)return;
  const reduce=!!(window.matchMedia&&matchMedia('(prefers-reduced-motion: reduce)').matches);
  const box=document.createElement('div');
  box.className='rvx-intro';box.setAttribute('aria-hidden','true');
  let dots='';for(let i=0;i<18;i++){dots+='<i style="--a:'+(i*20)+'deg;--d:'+(i%3)+'"></i>'}
  box.innerHTML=
    '<div class="rvx-grid"></div><div class="rvx-glow"></div>'+
    '<div class="rvx-stage"><canvas class="rvx-cv"></canvas><span class="rvx-ring r1"></span><span class="rvx-ring r2"></span><div class="rvx-dots">'+dots+'</div></div>'+
    '<div class="rvx-title">NEXUS&nbsp;X</div>'+
    '<div class="rvx-sub">مساحة العمل الذكية</div>'+
    '<div class="rvx-bar"><span></span></div>'+
    '<div class="rvx-credit-line"><small>تطوير</small><b>استوديو REVOX</b></div>'+
    '<div class="rvx-skip">اضغط للتخطي</div>';
  document.body.appendChild(box);
  let inst=null;
  try{
    const cv=box.querySelector('.rvx-cv');
    if(!reduce&&window.NX3D){inst=window.NX3D.create(cv,{energy:.4,intro:true,mini:true});if(inst&&inst.setQuality)try{inst.setQuality(.8)}catch(e){}}
    if(!inst)cv.remove();
  }catch(e){try{box.querySelector('.rvx-cv').remove()}catch(_){}}
  let done=false;
  function end(){
    if(done)return;done=true;box.classList.add('out');
    setTimeout(function(){try{inst&&inst.destroy&&inst.destroy()}catch(e){}box.remove()},600);
  }
  if(inst&&inst.burstNow)setTimeout(function(){try{inst.burstNow()}catch(e){}},1100);
  box.addEventListener('pointerdown',end);
  setTimeout(end,reduce?900:3000);
}

/* ---------- 3) Performance: pause heavy animation when app is hidden ---------- */
function perf(){
  document.addEventListener('visibilitychange',function(){
    document.documentElement.classList.toggle('rvx-paused',document.hidden);
  });
}

function boot(){startDigits();perf();intro();}
if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',boot);else boot();
window.NEXUS_V30={version:'30.0',studio:'REVOX'};
})();
