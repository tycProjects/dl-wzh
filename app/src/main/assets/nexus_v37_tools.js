/* REVOX STUDIOS V37 — nine new offline everyday tools. */
(function(){
'use strict';
const $=(s,r=document)=>r.querySelector(s), $$=(s,r=document)=>Array.from(r.querySelectorAll(s));
const esc=s=>String(s).replace(/[&<>"]/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;'}[c]));
const rd=(k,f)=>{try{const v=JSON.parse(localStorage.getItem(k));return v==null?f:v}catch(e){return f}};
const wr=(k,v)=>{try{localStorage.setItem(k,JSON.stringify(v))}catch(e){}};
const buzz=n=>{try{navigator.vibrate&&navigator.vibrate(n)}catch(e){}};
const rnd=n=>{const a=new Uint32Array(1),lim=Math.floor(4294967296/n)*n;let x;do{crypto.getRandomValues(a);x=a[0]}while(x>=lim);return x%n};
const timers=[];const clearTimers=()=>{while(timers.length)clearInterval(timers.pop())};
window.addEventListener('nx-modal-close',clearTimers);
async function copy(txt,btn){
  let ok=false;
  try{await navigator.clipboard.writeText(txt);ok=true}catch(e){try{const t=document.createElement('textarea');t.value=txt;t.style.cssText='position:fixed;opacity:0';document.body.appendChild(t);t.select();ok=document.execCommand('copy');t.remove()}catch(_){}}
  if(btn){const o=btn.textContent;btn.textContent=ok?'تم النسخ ✓':'تعذّر النسخ';setTimeout(()=>btn.textContent=o,1600)}
}
function show(id,title,html,skin){clearTimers();modal(title,html,'أداة يومية');const m=$('#modal');if(m){m.dataset.tool=id;m.dataset.skin=skin||'soft'}}
const num=(v,d=0)=>{const x=parseFloat(String(v).replace(/[٠-٩]/g,c=>'٠١٢٣٤٥٦٧٨٩'.indexOf(c)));return isNaN(x)?d:x};
const fmt=x=>Number.isFinite(x)?(Math.abs(x)>=1e12||(Math.abs(x)<1e-6&&x!==0)?x.toExponential(4):String(+x.toFixed(8))):'—';

/* ---- 1. password generator ---- */
function passgen(){
  show('passgen','مولّد كلمات المرور',
  '<div class="toolbox"><div class="rx-out" id="pgOut" dir="ltr">—</div><div class="rx-meter"><i id="pgBar"></i></div><p class="hint" id="pgInfo">اضغط «توليد».</p>'+
  '<label class="rx-row"><span>الطول: <b id="pgLenV">16</b></span><input type="range" id="pgLen" min="8" max="64" value="16"></label>'+
  ['pgLo|أحرف صغيرة a-z|1','pgUp|أحرف كبيرة A-Z|1','pgDi|أرقام 0-9|1','pgSy|رموز !@#$|1','pgAm|استبعاد الأحرف المتشابهة (O0 l1 I)|0'].map(x=>{const p=x.split('|');return '<label class="rx-chk"><input type="checkbox" id="'+p[0]+'"'+(p[2]==='1'?' checked':'')+'><span>'+p[1]+'</span></label>'}).join('')+
  '<div class="rx-btns"><button type="button" class="action" id="pgGen">توليد</button><button type="button" class="action" id="pgCopy">نسخ</button></div>'+
  '<p class="hint">تُولَّد بمولّد عشوائي آمن على جهازك، ولا يُرسل شيء إلى أي مكان.</p></div>','neon');
  const gen=()=>{
    let sets=[];const am=$('#pgAm').checked,strip=s=>am?s.replace(/[O0lI1]/g,''):s;
    if($('#pgLo').checked)sets.push(strip('abcdefghijklmnopqrstuvwxyz'));if($('#pgUp').checked)sets.push(strip('ABCDEFGHIJKLMNOPQRSTUVWXYZ'));
    if($('#pgDi').checked)sets.push(strip('0123456789'));if($('#pgSy').checked)sets.push('!@#$%^&*()-_=+[]{};:,.?');
    if(!sets.length){$('#pgInfo').textContent='اختر نوعاً واحداً على الأقل.';return}
    const L=+$('#pgLen').value,pool=sets.join(''),out=sets.map(s=>s[rnd(s.length)]);
    while(out.length<L)out.push(pool[rnd(pool.length)]);
    for(let i=out.length-1;i>0;i--){const j=rnd(i+1);[out[i],out[j]]=[out[j],out[i]]}
    const pw=out.join('').slice(0,L),bits=Math.round(L*Math.log2(pool.length));
    $('#pgOut').textContent=pw;
    const lvl=bits<40?['ضعيفة','#ff6b7a']:bits<60?['متوسطة','#ffb86b']:bits<80?['قوية','#7dffb2']:['ممتازة','#76e8ff'];
    $('#pgBar').style.cssText='width:'+Math.min(100,bits/1.28)+'%;background:'+lvl[1];
    $('#pgInfo').textContent='القوة: '+lvl[0]+' · نحو '+bits+' بت';
  };
  $('#pgLen').oninput=e=>{$('#pgLenV').textContent=e.target.value;gen()};
  $$('input[type=checkbox]').forEach(c=>c.onchange=gen);
  $('#pgGen').onclick=gen;$('#pgCopy').onclick=e=>{const t=$('#pgOut').textContent;if(t!=='—')copy(t,e.currentTarget)};gen();
}

/* ---- 2. encoding & hash ---- */
function cryptobox(){
  show('cryptobox','صندوق الترميز والتجزئة',
  '<div class="toolbox"><textarea class="field" id="cbIn" rows="4" placeholder="اكتب أو الصق النص هنا…"></textarea>'+
  '<div class="rx-grid">'+[['b64e','Base64 ترميز'],['b64d','Base64 فك'],['urle','URL ترميز'],['urld','URL فك'],['hex','HEX'],['rev','عكس النص'],['sha1','SHA-1'],['sha256','SHA-256'],['sha512','SHA-512']].map(x=>'<button type="button" class="small" data-op="'+x[0]+'">'+x[1]+'</button>').join('')+'</div>'+
  '<div class="rx-out" id="cbOut" dir="auto">النتيجة تظهر هنا</div><div class="rx-btns"><button type="button" class="action" id="cbCopy">نسخ النتيجة</button><button type="button" class="action" id="cbSwap">استخدام كمُدخل</button></div>'+
  '<p class="hint">التجزئة لمقارنة هوية النص فقط، وليست تشفيراً يمكن عكسه.</p></div>','scan');
  const enc=new TextEncoder(),hexs=b=>Array.from(new Uint8Array(b)).map(x=>x.toString(16).padStart(2,'0')).join('');
  const ops={
    b64e:s=>{let r='';enc.encode(s).forEach(x=>r+=String.fromCharCode(x));return btoa(r)},
    b64d:s=>new TextDecoder().decode(Uint8Array.from(atob(s.trim()),c=>c.charCodeAt(0))),
    urle:s=>encodeURIComponent(s),urld:s=>decodeURIComponent(s),
    hex:s=>hexs(enc.encode(s)),rev:s=>Array.from(s).reverse().join('')
  };
  $$('[data-op]').forEach(b=>b.onclick=async()=>{
    const s=$('#cbIn').value,op=b.dataset.op,o=$('#cbOut');
    try{
      if(/^sha/.test(op)){
        if(!(window.crypto&&crypto.subtle)){o.textContent='التجزئة غير مدعومة في هذا المتصفح.';return}
        o.textContent=hexs(await crypto.subtle.digest({sha1:'SHA-1',sha256:'SHA-256',sha512:'SHA-512'}[op],enc.encode(s)));
      }else o.textContent=ops[op](s);
    }catch(e){o.textContent='تعذّر التنفيذ: المُدخل غير صالح لهذه العملية.'}
  });
  $('#cbCopy').onclick=e=>copy($('#cbOut').textContent,e.currentTarget);
  $('#cbSwap').onclick=()=>{$('#cbIn').value=$('#cbOut').textContent};
}

/* ---- 3. calculator + units ---- */
function calcEval(src){
  const s=src.replace(/×/g,'*').replace(/÷/g,'/').replace(/−/g,'-').replace(/\s+/g,'');let i=0;
  const pct=v=>{while(s[i]==='%'){v/=100;i++}return v};
  function atom(){
    if(s[i]==='('){i++;const v=add();if(s[i]!==')')throw 0;i++;return pct(v)}
    if(s[i]==='-'){i++;return -atom()}if(s[i]==='+'){i++;return atom()}
    const m=/^\d*\.?\d+/.exec(s.slice(i));if(!m)throw 0;i+=m[0].length;return pct(parseFloat(m[0]))
  }
  function pow(){const b=atom();if(s[i]==='^'){i++;return Math.pow(b,pow())}return b}
  function mul(){let v=pow();while(s[i]==='*'||s[i]==='/'){const o=s[i++],r=pow();v=o==='*'?v*r:v/r}return v}
  function add(){let v=mul();while(s[i]==='+'||s[i]==='-'){const o=s[i++],r=mul();v=o==='+'?v+r:v-r}return v}
  const v=add();if(i!==s.length)throw 0;return v;
}
const UNITS={
 'الطول':{m:1,km:1000,cm:.01,mm:.001,mi:1609.344,ft:.3048,in:.0254,yd:.9144},
 'الوزن':{kg:1,g:.001,mg:1e-6,lb:.45359237,oz:.028349523},
 'الحجم':{L:1,mL:.001,gal:3.785411784,cup:.2365882365},
 'البيانات':{B:1,KB:1024,MB:1048576,GB:1073741824,TB:1099511627776},
 'الزمن':{s:1,min:60,h:3600,day:86400,week:604800},
 'الحرارة':{'°C':1,'°F':1,K:1}
};
function calc(){
  show('calc','الحاسبة والمحوّل',
  '<div class="toolbox"><div class="rx-out rx-calc" id="cxScr" dir="ltr">0</div><div class="rx-pad">'+
  ['C','(',')','⌫','7','8','9','÷','4','5','6','×','1','2','3','−','0','.','%','+'].map(k=>'<button type="button" class="rx-key'+(/[÷×−+]/.test(k)?' op':k==='C'||k==='⌫'?' fn':'')+'" data-k="'+k+'">'+k+'</button>').join('')+
  '<button type="button" class="rx-key eq" data-k="=">=</button></div></div>'+
  '<div class="toolbox"><h3>محوّل الوحدات</h3><select class="field" id="unCat">'+Object.keys(UNITS).map(k=>'<option>'+k+'</option>').join('')+'</select>'+
  '<div class="rx-two"><input class="field" id="unVal" inputmode="decimal" value="1" dir="ltr"><select class="field" id="unFrom"></select></div>'+
  '<div class="rx-two"><div class="rx-out" id="unRes" dir="ltr">—</div><select class="field" id="unTo"></select></div></div>','round');
  let ex='';const scr=$('#cxScr');
  const draw=()=>scr.textContent=ex||'0';
  $$('.rx-key').forEach(b=>b.onclick=()=>{
    const k=b.dataset.k;buzz(8);
    if(k==='C')ex='';else if(k==='⌫')ex=ex.slice(0,-1);
    else if(k==='='){try{const v=calcEval(ex);ex=Number.isFinite(v)?fmt(v):'';if(!Number.isFinite(v))scr.textContent='غير معرّف'}catch(e){scr.textContent='تعبير غير صالح';ex='';return}}
    else ex+=k;
    if(k!=='='||ex)draw();
  });
  const fill=()=>{const u=Object.keys(UNITS[$('#unCat').value]);$('#unFrom').innerHTML=u.map(x=>'<option>'+x+'</option>').join('');$('#unTo').innerHTML=u.map((x,i)=>'<option'+(i===1?' selected':'')+'>'+x+'</option>').join('');conv()};
  const conv=()=>{
    const cat=$('#unCat').value,v=num($('#unVal').value),f=$('#unFrom').value,t=$('#unTo').value;let r;
    if(cat==='الحرارة'){const c=f==='°C'?v:f==='°F'?(v-32)*5/9:v-273.15;r=t==='°C'?c:t==='°F'?c*9/5+32:c+273.15}
    else r=v*UNITS[cat][f]/UNITS[cat][t];
    $('#unRes').textContent=fmt(r);
  };
  $('#unCat').onchange=fill;['unVal','unFrom','unTo'].forEach(id=>$('#'+id).oninput=conv);fill();
}

/* ---- 4. text toolkit ---- */
function textkit(){
  show('textkit','أدوات النصوص',
  '<div class="toolbox"><textarea class="field" id="tkIn" rows="7" placeholder="الصق نصك هنا…"></textarea><p class="hint" id="tkStat">0 حرف · 0 كلمة · 0 سطر</p>'+
  '<div class="rx-grid">'+[['up','أحرف كبيرة'],['low','أحرف صغيرة'],['trim','تنظيف المسافات'],['uniq','حذف المكرر'],['sort','ترتيب الأسطر'],['empty','حذف الأسطر الفارغة'],['tashkeel','حذف التشكيل'],['rev','عكس الأسطر']].map(x=>'<button type="button" class="small" data-t="'+x[0]+'">'+x[1]+'</button>').join('')+'</div>'+
  '<div class="rx-btns"><button type="button" class="action" id="tkCopy">نسخ</button><button type="button" class="action" id="tkClear">مسح</button></div></div>','soft');
  const inp=$('#tkIn'),stat=()=>{const t=inp.value,w=(t.match(/\S+/g)||[]).length;$('#tkStat').textContent=t.length+' حرف · '+w+' كلمة · '+(t?t.split('\n').length:0)+' سطر · قراءة ≈ '+(w?Math.max(1,Math.round(w/200)):0)+' د'};
  const T={up:s=>s.toUpperCase(),low:s=>s.toLowerCase(),trim:s=>s.split('\n').map(l=>l.replace(/[ \t]+/g,' ').trim()).join('\n').trim(),
    uniq:s=>Array.from(new Set(s.split('\n'))).join('\n'),sort:s=>s.split('\n').sort((a,b)=>a.localeCompare(b,'ar')).join('\n'),
    empty:s=>s.split('\n').filter(l=>l.trim()).join('\n'),tashkeel:s=>s.replace(/[\u064B-\u065F\u0670\u0640]/g,''),rev:s=>s.split('\n').reverse().join('\n')};
  $$('[data-t]').forEach(b=>b.onclick=()=>{inp.value=T[b.dataset.t](inp.value);stat()});
  inp.oninput=stat;$('#tkCopy').onclick=e=>copy(inp.value,e.currentTarget);$('#tkClear').onclick=()=>{inp.value='';stat()};stat();
}

/* ---- 5. expenses ---- */
const CAT=['طعام','مواصلات','فواتير','تسوق','ترفيه','صحة','أخرى'],CCOL=['#ffb86b','#76e8ff','#a99bff','#ff7fb0','#7dffb2','#ff6b7a','#9aa6c6'];
function expenses(){
  show('expenses','دفتر المصروفات',
  '<div class="toolbox"><div class="dashboard-grid" id="exSum"></div><div class="rx-two"><input class="field" id="exAmt" inputmode="decimal" placeholder="المبلغ" dir="ltr"><select class="field" id="exCat">'+CAT.map(c=>'<option>'+c+'</option>').join('')+'</select></div>'+
  '<input class="field" id="exNote" maxlength="60" placeholder="ملاحظة (اختياري)"><div class="rx-btns"><button type="button" class="action" id="exAdd">إضافة مصروف</button><button type="button" class="action" id="exCsv">نسخ CSV</button></div></div>'+
  '<div class="toolbox"><h3>توزيع هذا الشهر</h3><div id="exBars"></div></div><div class="toolbox"><h3>آخر العمليات</h3><div id="exList"></div></div>','file');
  const load=()=>rd('rx_expenses',[]);
  const draw=()=>{
    const a=load(),now=new Date(),d0=new Date(now.getFullYear(),now.getMonth(),now.getDate()).getTime(),m0=new Date(now.getFullYear(),now.getMonth(),1).getTime();
    const sum=(f)=>a.filter(f).reduce((s,x)=>s+x.amt,0),today=sum(x=>x.ts>=d0),mon=sum(x=>x.ts>=m0);
    $('#exSum').innerHTML='<div class="dashbox"><small>اليوم</small><b>'+fmt(today)+'</b></div><div class="dashbox"><small>هذا الشهر</small><b>'+fmt(mon)+'</b></div><div class="dashbox"><small>العمليات</small><b>'+a.length+'</b></div>';
    const by=CAT.map((c,i)=>[c,a.filter(x=>x.cat===c&&x.ts>=m0).reduce((s,x)=>s+x.amt,0),CCOL[i]]).filter(x=>x[1]>0).sort((x,y)=>y[1]-x[1]);
    $('#exBars').innerHTML=by.length?by.map(x=>'<div class="rx-bar"><span>'+x[0]+'</span><div><i style="width:'+Math.round(100*x[1]/mon)+'%;background:'+x[2]+'"></i></div><b>'+fmt(x[1])+'</b></div>').join(''):'<p class="hint">لا توجد مصروفات هذا الشهر.</p>';
    $('#exList').innerHTML=a.length?a.slice().reverse().slice(0,15).map(x=>'<div class="rx-item"><div><b>'+fmt(x.amt)+' · '+esc(x.cat)+'</b><small>'+esc(x.note||'')+' '+new Date(x.ts).toLocaleDateString('ar')+'</small></div><button type="button" class="rx-x" data-id="'+x.id+'" aria-label="حذف">✕</button></div>').join(''):'<p class="hint">ابدأ بإضافة أول مصروف.</p>';
    $$('.rx-x').forEach(b=>b.onclick=()=>{wr('rx_expenses',load().filter(x=>String(x.id)!==b.dataset.id));draw()});
  };
  $('#exAdd').onclick=()=>{const v=num($('#exAmt').value);if(!(v>0)){$('#exAmt').focus();return}
    const a=load();a.push({id:Date.now(),amt:v,cat:$('#exCat').value,note:$('#exNote').value.trim(),ts:Date.now()});wr('rx_expenses',a.slice(-500));$('#exAmt').value='';$('#exNote').value='';buzz(15);draw()};
  $('#exCsv').onclick=e=>copy('التاريخ,التصنيف,المبلغ,ملاحظة\n'+load().map(x=>[new Date(x.ts).toISOString().slice(0,10),x.cat,x.amt,'"'+String(x.note||'').replace(/"/g,'""')+'"'].join(',')).join('\n'),e.currentTarget);
  draw();
}

/* ---- 6. stopwatch & timer ---- */
function stopwatch(){
  show('stopwatch','ساعة الإيقاف والمؤقت',
  '<div class="toolbox"><div class="rx-out rx-time" id="swT" dir="ltr">00:00.00</div><div class="rx-btns"><button type="button" class="action" id="swGo">ابدأ</button><button type="button" class="action" id="swLap">دورة</button><button type="button" class="action" id="swRs">تصفير</button></div><div id="swLaps"></div></div>'+
  '<div class="toolbox"><h3>مؤقت تنازلي</h3><div class="rx-out rx-time" id="tmT" dir="ltr">05:00</div><div class="rx-grid">'+[1,5,10,15,25,45].map(m=>'<button type="button" class="small" data-m="'+m+'">'+m+' د</button>').join('')+'</div><div class="rx-btns"><button type="button" class="action" id="tmGo">ابدأ المؤقت</button><button type="button" class="action" id="tmRs">إيقاف</button></div><p class="hint" id="tmMsg"></p></div>','arcade');
  let t0=0,acc=0,run=false,laps=[];const p2=n=>String(n).padStart(2,'0');
  const cs=ms=>{const c=Math.floor(ms/10)%100,s=Math.floor(ms/1000)%60,m=Math.floor(ms/60000);return p2(m)+':'+p2(s)+'.'+p2(c)};
  const cur=()=>acc+(run?performance.now()-t0:0);
  timers.push(setInterval(()=>{const e=$('#swT');if(e)e.textContent=cs(cur())},50));
  $('#swGo').onclick=e=>{if(run){acc+=performance.now()-t0;run=false;e.currentTarget.textContent='متابعة'}else{t0=performance.now();run=true;e.currentTarget.textContent='إيقاف مؤقت'}};
  $('#swLap').onclick=()=>{if(cur()>0){laps.unshift(cur());$('#swLaps').innerHTML=laps.slice(0,8).map((l,i)=>'<div class="rx-item"><b>دورة '+(laps.length-i)+'</b><span dir="ltr">'+cs(l)+'</span></div>').join('')}};
  $('#swRs').onclick=()=>{run=false;acc=0;laps=[];$('#swLaps').innerHTML='';$('#swGo').textContent='ابدأ'};
  let left=300,tm=null;const tmDraw=()=>$('#tmT').textContent=p2(Math.floor(left/60))+':'+p2(left%60);
  $$('[data-m]').forEach(b=>b.onclick=()=>{left=+b.dataset.m*60;tmDraw()});
  const beep=()=>{try{const a=new (window.AudioContext||window.webkitAudioContext)(),o=a.createOscillator();o.connect(a.destination);o.frequency.value=880;o.start();setTimeout(()=>{o.stop();a.close()},600)}catch(e){}};
  $('#tmGo').onclick=()=>{if(tm)return;$('#tmMsg').textContent='';tm=setInterval(()=>{left--;tmDraw();if(left<=0){clearInterval(tm);tm=null;left=0;tmDraw();$('#tmMsg').textContent='⏰ انتهى الوقت!';beep();buzz([200,100,200,100,400])}},1000);timers.push(tm)};
  $('#tmRs').onclick=()=>{if(tm){clearInterval(tm);tm=null}};
}

/* ---- 7. hijri converter ---- */
function hijri(){
  const H=(d,o)=>new Intl.DateTimeFormat('ar-SA-u-ca-islamic-umalqura-nu-latn',o).format(d);
  const parts=d=>{const p={};new Intl.DateTimeFormat('en-US-u-ca-islamic-umalqura',{year:'numeric',month:'numeric',day:'numeric'}).formatToParts(d).forEach(x=>p[x.type]=parseInt(x.value,10));return p};
  const months=['محرم','صفر','ربيع الأول','ربيع الآخر','جمادى الأولى','جمادى الآخرة','رجب','شعبان','رمضان','شوال','ذو القعدة','ذو الحجة'];
  const now=new Date(),iso=now.toISOString().slice(0,10);
  show('hijri','محوّل التاريخ الهجري',
  '<div class="toolbox"><div class="rx-out" dir="auto"><b>'+H(now,{dateStyle:'full'})+'</b><br><small>'+now.toLocaleDateString('ar',{dateStyle:'full'})+'</small></div></div>'+
  '<div class="toolbox"><h3>ميلادي ← هجري</h3><input class="field" type="date" id="hgIn" value="'+iso+'"><div class="rx-out" id="hgOut" dir="auto">—</div></div>'+
  '<div class="toolbox"><h3>هجري ← ميلادي</h3><div class="rx-two3"><input class="field" id="hyY" inputmode="numeric" placeholder="السنة" value="'+parts(now).year+'" dir="ltr"><select class="field" id="hyM">'+months.map((m,i)=>'<option value="'+(i+1)+'">'+m+'</option>').join('')+'</select><input class="field" id="hyD" inputmode="numeric" placeholder="اليوم" value="1" dir="ltr"></div><button type="button" class="action" id="hyGo">تحويل</button><div class="rx-out" id="hyOut" dir="auto">—</div></div>'+
  '<div class="toolbox"><h3>الفرق بين تاريخين</h3><div class="rx-two"><input class="field" type="date" id="dfA" value="'+iso+'"><input class="field" type="date" id="dfB" value="'+iso+'"></div><div class="rx-out" id="dfOut">0 يوم</div></div>','vault');
  $('#hyM').value=String(parts(now).month);
  const g2h=()=>{const v=$('#hgIn').value;if(!v){return}const d=new Date(v+'T12:00:00');$('#hgOut').textContent=H(d,{dateStyle:'full'})};
  $('#hgIn').oninput=g2h;g2h();
  $('#hyGo').onclick=()=>{
    const y=num($('#hyY').value),m=num($('#hyM').value),d=num($('#hyD').value),out=$('#hyOut');
    if(y<1300||y>1600||d<1||d>30){out.textContent='أدخل سنة بين 1300 و1600 ويوماً بين 1 و30.';return}
    const start=Date.UTC(Math.round(y*0.970229+621.5774),0,1)-45*864e5;
    for(let i=0;i<900;i++){const dt=new Date(start+i*864e5+12*36e5),p=parts(dt);
      if(p.year===y&&p.month===m&&p.day===d){out.textContent=dt.toLocaleDateString('ar',{dateStyle:'full',timeZone:'UTC'});return}}
    out.textContent='لا يوجد هذا التاريخ في التقويم (قد يكون الشهر 29 يوماً).';
  };
  const df=()=>{const a=new Date($('#dfA').value),b=new Date($('#dfB').value);if(isNaN(a)||isNaN(b)){return}const n=Math.round((b-a)/864e5);$('#dfOut').textContent=Math.abs(n)+' يوم ('+Math.floor(Math.abs(n)/7)+' أسبوع و'+Math.abs(n)%7+' أيام)'+(n<0?' — الثاني أسبق':'')};
  $('#dfA').oninput=$('#dfB').oninput=df;df();
}

/* ---- 8. tasbih ---- */
function tasbih(){
  const Z=['سبحان الله','الحمد لله','الله أكبر','لا إله إلا الله','أستغفر الله','اللهم صلِّ على محمد'];
  const day=new Date().toISOString().slice(0,10),S=rd('rx_tasbih',{day,total:0});if(S.day!==day){S.day=day;S.total=0}
  show('tasbih','المسبحة',
  '<div class="toolbox rx-center"><select class="field" id="tsZ">'+Z.map(z=>'<option>'+z+'</option>').join('')+'</select><button type="button" class="rx-tap" id="tsTap" aria-label="عدّ"><b id="tsN">0</b><small id="tsT">من 33</small></button>'+
  '<select class="field" id="tsG"><option value="33">الهدف 33</option><option value="99">الهدف 99</option><option value="100">الهدف 100</option><option value="1000">الهدف 1000</option><option value="0">بلا هدف</option></select>'+
  '<div class="rx-btns"><button type="button" class="action" id="tsRs">تصفير</button></div><p class="hint" id="tsDay"></p></div>','round');
  let n=0;const draw=()=>{const g=+$('#tsG').value;$('#tsN').textContent=n;$('#tsT').textContent=g?'من '+g:'حرّ';$('#tsDay').textContent='مجموع اليوم: '+S.total;$('#tsTap').style.setProperty('--p',g?Math.min(100,100*n/g):0)};
  $('#tsTap').onclick=()=>{n++;S.total++;wr('rx_tasbih',S);const g=+$('#tsG').value;buzz(g&&n%g===0?[80,60,80]:12);if(g&&n>=g){n=0;buzz([120,80,120])}draw()};
  $('#tsRs').onclick=()=>{n=0;draw()};$('#tsG').onchange=draw;draw();
}

/* ---- 9. random picker ---- */
function picker(){
  show('picker','القرعة والنرد',
  '<div class="toolbox"><h3>اسحب اسماً</h3><textarea class="field" id="pkIn" rows="4" placeholder="اكتب كل اسم في سطر…"></textarea><div class="rx-out rx-time" id="pkOut">؟</div><button type="button" class="action" id="pkGo">اسحب الآن</button></div>'+
  '<div class="toolbox"><h3>النرد والعملة</h3><div class="rx-out rx-time" id="dcOut" dir="ltr">🎲</div><div class="rx-grid"><button type="button" class="small" data-d="1">نرد واحد</button><button type="button" class="small" data-d="2">نردان</button><button type="button" class="small" data-d="3">ثلاثة</button><button type="button" class="small" data-c="1">عملة</button></div></div>'+
  '<div class="toolbox"><h3>رقم عشوائي</h3><div class="rx-two"><input class="field" id="rgA" inputmode="numeric" value="1" dir="ltr"><input class="field" id="rgB" inputmode="numeric" value="100" dir="ltr"></div><div class="rx-out rx-time" id="rgOut" dir="ltr">—</div><button type="button" class="action" id="rgGo">توليد</button></div>','arcade');
  $('#pkGo').onclick=()=>{const L=$('#pkIn').value.split('\n').map(x=>x.trim()).filter(Boolean);if(L.length<2){$('#pkOut').textContent='أضف اسمين على الأقل';return}
    let i=0;const tk=setInterval(()=>{$('#pkOut').textContent=L[rnd(L.length)];if(++i>=14){clearInterval(tk);const w=L[rnd(L.length)];$('#pkOut').textContent='🏆 '+w;buzz([60,40,120])}},70);timers.push(tk)};
  const F='⚀⚁⚂⚃⚄⚅';
  $$('[data-d]').forEach(b=>b.onclick=()=>{const r=Array.from({length:+b.dataset.d},()=>rnd(6));$('#dcOut').textContent=r.map(x=>F[x]).join(' ')+'  = '+r.reduce((a,x)=>a+x+1,0);buzz(20)});
  $('[data-c]').onclick=()=>{$('#dcOut').textContent=rnd(2)?'🪙 صورة':'🪙 كتابة';buzz(20)};
  $('#rgGo').onclick=()=>{let a=Math.floor(num($('#rgA').value)),b=Math.floor(num($('#rgB').value));if(a>b)[a,b]=[b,a];$('#rgOut').textContent=a+rnd(b-a+1)};
}

/* ---- register ---- */
const NEW=[
 ['passgen','🔐','util','مولّد كلمات المرور','كلمات مرور قوية وعشوائية مع مقياس قوة ونسخ فوري.','أمان'],
 ['cryptobox','⌗','util','صندوق الترميز والتجزئة','Base64 وURL وHEX وSHA-256 لأي نص.','ترميز'],
 ['calc','＋','util','الحاسبة والمحوّل','حاسبة بلوحة أرقام ومحوّل وحدات الطول والوزن والحرارة والبيانات.','حساب'],
 ['textkit','Aa','util','أدوات النصوص','عدّاد كلمات وتنظيف وترتيب وحذف التشكيل والمكرر.','نصوص'],
 ['expenses','◍','util','دفتر المصروفات','سجّل مصروفاتك وشاهد توزيع الشهر بالتصنيفات.','مالية'],
 ['stopwatch','◴','util','ساعة الإيقاف والمؤقت','ساعة إيقاف بدورات ومؤقت تنازلي بتنبيه.','وقت'],
 ['hijri','☪','util','محوّل التاريخ الهجري','تحويل بين الهجري والميلادي وحساب الفرق بين تاريخين.','تقويم'],
 ['tasbih','◉','util','المسبحة','عدّاد أذكار بأهداف واهتزاز ومجموع يومي.','أذكار'],
 ['picker','⚄','util','القرعة والنرد','سحب أسماء ونرد وعملة وأرقام عشوائية.','ترفيه']
];
function boot(){
  if(typeof modules==='undefined')return;
  Object.assign(modules,{passgen,cryptobox,calc,textkit,expenses,stopwatch,hijri,tasbih,picker});
  const v=window.NEXUS_V32;if(!v)return;
  if(v.cats&&!v.cats.some(c=>c[0]==='util'))v.cats.splice(2,0,['util','أدوات يومية']);
  if(!v.tools.some(t=>t[0]==='passgen'))v.tools.splice(7,0,...NEW);
  if(v.render)v.render();
}
if(document.readyState==='complete')setTimeout(boot,1000);else window.addEventListener('load',()=>setTimeout(boot,1000));
window.NEXUS_V37_TOOLS={ids:NEW.map(t=>t[0])};
})();
