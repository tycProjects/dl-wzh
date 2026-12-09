/* REVOX STUDIOS V44 — cinematic launch intro (self-contained, skippable). */
(function(){
'use strict';
try{if(sessionStorage.getItem('rx44_shown')==='1')return;sessionStorage.setItem('rx44_shown','1')}catch(e){}
const reduce=!!(window.matchMedia&&matchMedia('(prefers-reduced-motion: reduce)').matches);
const lite=(navigator.hardwareConcurrency||8)<=4||(navigator.deviceMemory||8)<=3;
let first=true;try{first=localStorage.getItem('rx_intro_seen')!=='1';localStorage.setItem('rx_intro_seen','1')}catch(e){}
const TOTAL=reduce?1100:(first?4800:2800);
const box=document.createElement('div');
box.className='rx44'+(reduce?' static':'')+(first?'':' short');
box.setAttribute('role','presentation');
const letters='REVOX'.split('').map((c,i)=>'<span style="animation-delay:'+(first?1.55+i*.13:.9+i*.09)+'s">'+c+'</span>').join('');
box.innerHTML='<canvas></canvas><div class="rx44-aura"></div><div class="rx44-vig"></div><div class="rx44-flash"></div>'+
 '<button type="button" class="rx44-skip">تخطّي ›</button>'+
 '<div class="rx44-center"><div class="rx44-mark"><span class="rx44-ring a"></span><span class="rx44-ring b"></span>'+
 '<svg viewBox="0 0 200 120" aria-hidden="true"><defs><linearGradient id="rx44g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#76e8ff"/><stop offset=".55" stop-color="#9b8cff"/><stop offset="1" stop-color="#ff9d6b"/></linearGradient></defs>'+
 '<path pathLength="1" d="M22 104V16H58a26 26 0 0 1 0 52H22"/><path pathLength="1" d="M52 68L82 104"/><path pathLength="1" d="M108 16L178 104"/><path pathLength="1" d="M178 16L108 104"/></svg></div>'+
 '<div class="rx44-title" aria-label="REVOX">'+letters+'</div><div class="rx44-studios">STUDIOS</div><div class="rx44-tag">مساحتك الذكية للأدوات والإبداع</div></div>'+
 '<div class="rx44-load"><div class="rx44-bar"><i></i></div><div class="rx44-msg"></div></div>';
const attach=()=>{if(!document.body){return setTimeout(attach,5)}document.body.appendChild(box);run()};
let done=false,raf=0,t0=0;
function end(){
  if(done)return;done=true;cancelAnimationFrame(raf);
  box.classList.add('out');setTimeout(()=>{box.remove()},760);
}
function run(){
  box.querySelector('.rx44-skip').addEventListener('click',e=>{e.stopPropagation();end()});
  box.addEventListener('pointerdown',()=>{if(performance.now()-t0>700)end()});
  t0=performance.now();
  setTimeout(end,TOTAL+400);
  const bar=box.querySelector('.rx44-bar i'),msg=box.querySelector('.rx44-msg');
  const M=first?['تهيئة النواة…','تجهيز المساحات…','تحميل الأدوات…','كل شيء جاهز ✦']:['تجهيز مساحتك…','أهلاً بعودتك ✦'];
  const flashAt=first?1500:900;
  setTimeout(()=>{box.querySelector('.rx44-flash').classList.add('go')},flashAt);
  if(reduce){bar.style.width='100%';msg.textContent=M[M.length-1];return}
  const cv=box.querySelector('canvas'),ctx=cv.getContext('2d');
  const dpr=lite?1:Math.min(window.devicePixelRatio||1,2);
  let W=0,H=0;const resize=()=>{W=cv.width=Math.floor(innerWidth*dpr);H=cv.height=Math.floor(innerHeight*dpr)};resize();
  const N=lite?70:150,COL=['118,232,255','155,140,255','255,157,107','255,255,255'];
  const S=[];const spawn=(z)=>({x:(Math.random()-.5)*2,y:(Math.random()-.5)*2,z:z===undefined?Math.random():z,c:COL[(Math.random()*COL.length)|0],pz:0});
  for(let i=0;i<N;i++)S.push(spawn());
  let last=0;
  const loop=(ts)=>{
    if(done)return;
    const el=ts-t0,p=Math.min(1,Math.max(0,el/(TOTAL)));
    if(ts-last>(lite?33:16)){
      last=ts;
      ctx.fillStyle='rgba(4,6,15,.32)';ctx.fillRect(0,0,W,H);
      const cx=W/2,cy=H*.44,speed=.0045+ (el>flashAt?.02*Math.exp(-(el-flashAt)/700):0)+.002*(1-p);
      for(const s of S){
        s.pz=s.z;s.z-=speed*(1+ (1-s.z)*2);
        if(s.z<=.02){Object.assign(s,spawn(1));continue}
        const k=1/s.z,x=cx+s.x*k*W*.12,y=cy+s.y*k*H*.12,px=cx+s.x*(1/s.pz)*W*.12,py=cy+s.y*(1/s.pz)*H*.12;
        if(x<-20||x>W+20||y<-20||y>H+20){Object.assign(s,spawn(1));continue}
        const a=Math.min(1,(1-s.z)*1.4);
        ctx.strokeStyle='rgba('+s.c+','+a.toFixed(2)+')';ctx.lineWidth=Math.max(.6,(1-s.z)*2.2)*dpr;
        ctx.beginPath();ctx.moveTo(px,py);ctx.lineTo(x,y);ctx.stroke();
      }
    }
    bar.style.width=(Math.min(1,el/(TOTAL-300))*100).toFixed(1)+'%';
    const mi=Math.min(M.length-1,Math.floor(p*M.length));if(msg.textContent!==M[mi])msg.textContent=M[mi];
    raf=requestAnimationFrame(loop);
  };
  ctx.fillStyle='#04060f';ctx.fillRect(0,0,W,H);
  raf=requestAnimationFrame(loop);
  window.addEventListener('resize',resize);
  document.addEventListener('visibilitychange',()=>{if(document.hidden)end()});
}
attach();
window.RX_INTRO={replay:()=>{try{sessionStorage.removeItem('rx44_shown');localStorage.removeItem('rx_intro_seen')}catch(e){}location.reload()}};
})();
