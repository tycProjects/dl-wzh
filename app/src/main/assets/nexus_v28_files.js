/* REVOX STUDIOS V28 — Files & Permissions: runtime media permission, persistent work-folder (SAF), in-app browsing/preview. */
(()=>{
  'use strict';
  if(typeof modules!=='object'||typeof modal!=='function')return;
  const $=(s,r=document)=>r.querySelector(s);
  const esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
  const B=()=>window.NexusPermissions;
  const isNative=()=>!!(B()&&typeof B().getStatus==='function');
  const status=()=>{try{return JSON.parse(B().getStatus())}catch{return null}};
  const num=n=>Number(n).toLocaleString('ar-u-nu-latn');
  const sizeText=n=>n<0?'—':n<1024?num(n)+' B':n<1048576?num(+(n/1024).toFixed(1))+' KB':num(+(n/1048576).toFixed(2))+' MB';
  const dateText=ms=>{if(!ms)return '';try{return new Date(ms).toLocaleDateString('ar-u-nu-latn')}catch{return ''}};
  const TEXT_EXT=/\.(txt|md|json|xml|csv|html?|css|js|ts|kt|java|py|c|cpp|h|sh|yml|yaml|ini|log|gradle|properties|svg|sql)$/i;
  const isText=(m,n)=>/^text\//.test(m||'')||/json|xml|javascript/.test(m||'')||TEXT_EXT.test(n||'');
  const isImg=(m,n)=>/^image\//.test(m||'')&&!/svg/.test(m||'')||/\.(png|jpe?g|gif|webp|bmp)$/i.test(n||'');
  const icon=(it)=>it.dir?'📁':isImg(it.mime,it.name)?'🖼':/^video\//.test(it.mime)?'🎞':/^audio\//.test(it.mime)?'🎵':isText(it.mime,it.name)?'📄':'📎';
  const st={tab:'folder',stack:[],media:'images',items:null,err:'',busy:false};
  const toast=t=>{let x=document.getElementById('nxDlToast');if(!x){x=document.createElement('div');x.className='nx-dl-toast';x.id='nxDlToast';document.body.appendChild(x)}x.textContent=t;x.classList.add('show');clearTimeout(toast.t);toast.t=setTimeout(()=>x.classList.remove('show'),3200)};
  const b64=s=>{const b=new TextEncoder().encode(s);let r='';for(let i=0;i<b.length;i+=8192)r+=String.fromCharCode.apply(null,b.subarray(i,i+8192));return btoa(r)};
  const sheet=build=>{
    let host=document.getElementById('nxDlgHost');if(!host){host=document.createElement('div');host.className='nx-dlg-host';host.id='nxDlgHost';document.body.appendChild(host)}
    const back=document.createElement('div');back.className='nx-dlg-back';const box=document.createElement('div');box.className='nx-dlg';back.appendChild(box);host.appendChild(back);
    const close=()=>back.remove();build(box,close);return close;
  };
  const el=(t,c,x)=>{const e=document.createElement(t);if(c)e.className=c;if(x!=null)e.textContent=x;return e};
  const btn=(row,t,fn,c)=>{const b=el('button',c||'',t);b.type='button';b.onclick=fn;row.appendChild(b);return b};

  // ---------- preview ----------
  function preview(it,loader){
    sheet((box,close)=>{
      box.appendChild(el('h3','nx-dlg-title',it.name||'ملف'));
      box.appendChild(el('p','nx-dlg-msg',[it.mime||'نوع غير معروف',sizeText(it.size),dateText(it.mod||it.date*1000)].filter(Boolean).join(' · ')));
      const row=el('div','nx-dlg-row nx-wrap');
      const holder=el('div');box.appendChild(holder);
      const fin=()=>{box.appendChild(row);btn(row,'إغلاق',close,'nx-cancel')};
      const note=m=>{holder.appendChild(el('p','nx-dlg-msg',m))};
      if(isText(it.mime,it.name)&&(it.size<0||it.size<=1048576)){
        const ta=el('textarea','nx-dlg-text');ta.readOnly=true;ta.value='…';holder.appendChild(ta);
        Promise.resolve(loader('text')).then(r=>{
          if(typeof r!=='string'||!r.startsWith('ok:')){ta.remove();note(r==='error:too_large'?'الملف أكبر من حد المعاينة (١ ميغابايت).':'تعذّرت قراءة الملف.');return}
          ta.value=r.slice(3);
          btn(row,'نسخ النص',()=>{(navigator.clipboard&&navigator.clipboard.writeText?navigator.clipboard.writeText(ta.value):Promise.reject()).then(()=>toast('تم النسخ'),()=>{ta.removeAttribute('readonly');ta.select();try{document.execCommand('copy');toast('تم النسخ')}catch(_){}ta.setAttribute('readonly','')})},'nx-ok');
          btn(row,'حفظ كملاحظة',()=>{try{const a=db.get('notes',[]);a.unshift({t:it.name,b:ta.value.slice(0,50000),d:Date.now()});db.set('notes',a);toast('✓ حُفظت في «الملاحظات»')}catch(e){toast('تعذّر الحفظ')}});
        });
      }else if(isImg(it.mime,it.name)&&(it.size<0||it.size<=6291456)){
        const img=el('img');img.alt=it.name;img.style.cssText='max-width:100%;max-height:50vh;border-radius:14px;display:block;margin:0 auto 14px;background:rgba(255,255,255,.05)';holder.appendChild(img);
        Promise.resolve(loader('b64')).then(r=>{if(typeof r!=='string'||!r.startsWith('ok:')){img.remove();note('تعذّر تحميل الصورة.');return}const i=r.indexOf('|');img.src='data:'+r.slice(3,i)+';base64,'+r.slice(i+1)});
      }else note('لا توجد معاينة داخل التطبيق لهذا النوع من الملفات.');
      fin();
    });
  }
  const loaderDoc=it=>k=>{try{return k==='text'?B().readText(it.id,1048576):B().readBase64(it.id,6291456)}catch(e){return 'error:'+e}};
  const loaderMedia=it=>k=>{try{return B().readMedia(it.uri,6291456)}catch(e){return 'error:'+e}};

  // ---------- new text file in chosen folder ----------
  function newFile(){
    const parent=st.stack.length?st.stack[st.stack.length-1].id:'';
    sheet((box,close)=>{
      box.appendChild(el('h3','nx-dlg-title','ملف نصي جديد'));
      const name=el('input','nx-dlg-input');name.type='text';name.placeholder='اسم الملف (مثل ideas.txt)';name.value='nexus-note.txt';
      const body=el('textarea','nx-dlg-text');body.style.direction='rtl';body.style.textAlign='right';body.readOnly=false;body.placeholder='اكتب المحتوى هنا…';body.style.fontFamily='inherit';
      box.append(name,body);const row=el('div','nx-dlg-row');
      btn(row,'إلغاء',close,'nx-cancel');
      btn(row,'حفظ في المجلد',()=>{const n=name.value.trim();if(!n){toast('أدخل اسماً للملف');return}
        let r;try{r=B().createFile(parent,n,'text/plain',b64(body.value))}catch(e){r='error:'+e}
        if(r==='ok'){close();toast('✓ تم إنشاء الملف');load()}else toast(r==='error:no_folder'?'اختر مجلداً أولاً':'تعذّر إنشاء الملف (قد يكون المجلد للقراءة فقط)')},'nx-ok');
      box.appendChild(row);
    });
  }

  // ---------- data ----------
  function load(){
    st.err='';st.items=null;
    try{
      if(st.tab==='folder'){
        const cur=st.stack.length?st.stack[st.stack.length-1].id:'';
        const r=JSON.parse(B().listFolder(cur));
        if(!r.ok){st.err=r.error==='no_folder'?'':'تعذّر فتح المجلد.';st.items=[]}
        else st.items=r.items.sort((a,b)=>(b.dir-a.dir)||a.name.localeCompare(b.name,'ar'));
      }else{
        const r=JSON.parse(B().listMedia(st.media,120));
        if(!r.ok){st.err=r.error==='no_permission'?'يلزم السماح بالوصول إلى الوسائط أولاً.':'تعذّر قراءة الوسائط.';st.items=[]}
        else st.items=r.items;
      }
    }catch(e){st.err='تعذّر الاتصال بنظام الملفات.';st.items=[]}
    render();
  }

  // ---------- UI ----------
  const chip=(ok,label)=>`<span class="chip ${ok?'good':''}">${ok?'✓':'✕'} ${label}</span>`;
  function html(){
    if(!isNative()){
      return `<div class="toolbox"><h3>الوصول إلى الملفات</h3><p class="hint">أنت تستخدم نسخة المتصفح، فلا توجد أذونات نظام هنا. يمكنك اختيار ملفات يدوياً وسيقرؤها التطبيق محلياً دون رفعها.</p>
        <label class="nxf-pick"><input type="file" id="nxfBrowserPick" multiple><span>＋ اختيار ملفات من الجهاز</span></label></div>
        <div class="toolbox"><h3>على أندرويد</h3><p class="hint">في تطبيق أندرويد ستظهر هنا أزرار السماح بالوصول للوسائط واختيار مجلد عمل دائم.</p></div>`;
    }
    const s=status()||{};
    const anyMedia=s.images||s.video||s.audio;
    const perm=`<div class="toolbox"><h3>أذونات الملفات</h3>
      <p class="hint">يقرأ REVOX STUDIOS ملفاتك على جهازك فقط لعرضها وفحصها داخل التطبيق. لا يُرسل شيء إلى الإنترنت، ويمكنك سحب الإذن في أي وقت من إعدادات الهاتف.</p>
      <div class="nxf-chips">${chip(s.images,'الصور')}${chip(s.video,'الفيديو')}${chip(s.audio,'الصوتيات')}</div>
      ${s.partial?'<p class="hint">تم منح وصول جزئي (صور مختارة فقط). اضغط «السماح» لتغييره.</p>':''}
      <div class="nxf-row"><button type="button" class="primary" data-act="perm">${anyMedia?'تحديث الإذن':'السماح بالوصول للوسائط'}</button><button type="button" data-act="settings">إعدادات التطبيق</button></div></div>
      <div class="toolbox"><h3>مجلد العمل</h3>
      <p class="hint">اختر مجلداً واحداً (مثل Download أو مشاريعك) ليتصفحه التطبيق ويقرأ ملفاته ويحفظ فيه. لا يحتاج إذن تخزين عاماً، والوصول محصور في هذا المجلد.</p>
      <div class="nxf-chips">${s.folder?`<span class="chip good">📁 ${esc(s.folderName||'مجلد محدد')}</span>`:'<span class="chip">لم يتم اختيار مجلد</span>'}</div>
      <div class="nxf-row"><button type="button" class="primary" data-act="pick">${s.folder?'تغيير المجلد':'اختيار مجلد عمل'}</button>${s.folder?'<button type="button" data-act="clear">إزالة</button>':''}</div></div>`;
    const tabs=`<div class="nxf-tabs"><button type="button" data-act="tab" data-v="folder" class="${st.tab==='folder'?'on':''}">📁 مجلدي</button><button type="button" data-act="tab" data-v="media" class="${st.tab==='media'?'on':''}">🖼 الوسائط</button></div>`;
    let body='';
    if(st.tab==='media'){
      body+=`<div class="nxf-tabs sub">${[['images','الصور'],['video','الفيديو'],['audio','الصوتيات']].map(([k,l])=>`<button type="button" data-act="mk" data-v="${k}" class="${st.media===k?'on':''}">${l}</button>`).join('')}</div>`;
    }else if(s.folder){
      const path=['الجذر',...st.stack.map(x=>x.name)].map(esc).join(' › ');
      body+=`<div class="nxf-path"><button type="button" data-act="up" ${st.stack.length?'':'disabled'}>↑ للأعلى</button><span>${path}</span><button type="button" data-act="newfile">＋ ملف</button></div>`;
    }
    if(st.tab==='folder'&&!s.folder)body+='<p class="hint nxf-empty">اختر مجلد عمل أولاً لتصفح ملفاته هنا.</p>';
    else if(st.items===null)body+='<p class="hint nxf-empty">جارٍ التحميل…</p>';
    else if(st.err)body+=`<p class="warning nxf-empty">${esc(st.err)}</p>`;
    else if(!st.items.length)body+='<p class="hint nxf-empty">لا توجد عناصر هنا.</p>';
    else body+='<div class="nxf-list">'+st.items.map((it,i)=>`<button type="button" class="nxf-item" data-act="${it.dir?'dir':'file'}" data-i="${i}"><span class="nxf-ic">${icon(it)}</span><span class="nxf-nm">${esc(it.name)}</span><small>${it.dir?'':sizeText(it.size)}</small></button>`).join('')+'</div>';
    return perm+tabs+body;
  }
  function bind(root){
    root.onclick=e=>{
      const t=e.target.closest&&e.target.closest('[data-act]');if(!t||!root.contains(t))return;
      const a=t.dataset.act,i=+t.dataset.i;
      try{
        if(a==='perm')B().requestMedia();
        else if(a==='settings')B().openSettings();
        else if(a==='pick')B().pickFolder();
        else if(a==='clear'){B().clearFolder();st.stack=[];st.items=null;render();toast('تمت إزالة المجلد')}
        else if(a==='tab'){st.tab=t.dataset.v;st.stack=[];load()}
        else if(a==='mk'){st.media=t.dataset.v;load()}
        else if(a==='up'){st.stack.pop();load()}
        else if(a==='newfile')newFile();
        else if(a==='dir'){const it=st.items[i];st.stack.push({id:it.id,name:it.name});load()}
        else if(a==='file'){const it=st.items[i];preview(it,st.tab==='folder'?loaderDoc(it):loaderMedia(it))}
      }catch(err){console.error(err);toast('حدث خطأ غير متوقع')}
    };
    const pick=root.querySelector('#nxfBrowserPick');
    if(pick)pick.onchange=()=>{[...pick.files].slice(0,12).forEach(f=>{
      const it={name:f.name,mime:f.type,size:f.size,mod:f.lastModified};
      preview(it,k=>new Promise(res=>{const r=new FileReader();r.onerror=()=>res('error:read');
        if(k==='text'){r.onload=()=>res('ok:'+r.result);r.readAsText(f)}else{r.onload=()=>res('ok:'+(f.type||'application/octet-stream')+'|'+String(r.result).split(',')[1]);r.readAsDataURL(f)}}));
    })};
  }
  let open=false;
  function render(){
    const root=$('#nxFilesRoot');if(!root)return;
    root.innerHTML=html();bind(root);
  }
  modules.filesAccess=()=>{
    open=true;st.stack=[];st.tab='folder';st.items=null;st.err='';
    modal('الملفات والأذونات','<div id="nxFilesRoot" class="nxf"></div>','NEXUS FILES');
    const s=isNative()?status():null;
    if(s&&s.folder)load();else render();
  };
  window.addEventListener('nx-modal-close',()=>{open=false});
  window.NEXUS_PERMS={onNative(kind){
    if(kind==='perm')toast('تم تحديث حالة الأذونات');
    if(kind==='folder')toast('تم تحديث مجلد العمل');
    if($('#nxFilesRoot')){const s=status();if(st.tab==='folder'&&s&&s.folder){st.stack=[];load()}else if(st.tab==='media'){load()}else render()}
  }};
  window.addEventListener('focus',()=>{if($('#nxFilesRoot')&&document.getElementById('modal').classList.contains('show'))render()});

  // ---------- registration: module card + workspace quick button ----------
  function register(){
    const grid=$('.modules');
    if(grid&&!grid.querySelector('[data-module="filesAccess"]')){
      const card=document.createElement('article');card.className='module';card.dataset.module='filesAccess';
      card.innerHTML='<div class="module-icon cyan">🗂</div><div><h3>الملفات والأذونات</h3><p>اسمح بالوصول إلى ملفاتك واختر مجلد عمل لتصفحه واستخدامه داخل التطبيق.</p><small>الملفات</small></div><button class="arrow" type="button" aria-label="فتح الملفات والأذونات">↗</button>';
      grid.insertBefore(card,grid.firstChild);
    }
    const qg=$('#workspace .quick-grid');
    if(qg&&!qg.querySelector('[data-module="filesAccess"]')){
      const b=document.createElement('button');b.type='button';b.className='quick';b.dataset.module='filesAccess';b.innerHTML='<span>🗂</span><small>ملفاتي</small>';qg.appendChild(b);
    }
  }
  register();setTimeout(register,600);setTimeout(register,1800);

  // ---------- first-run explanation (native only, once) ----------
  setTimeout(()=>{
    if(!isNative())return;
    let asked=false;try{asked=localStorage.getItem('nx_files_asked_v28')==='1'}catch{}
    if(asked)return;
    const s=status();if(!s||s.images||s.video||s.audio||s.folder)return;
    if(document.getElementById('modal').classList.contains('show'))return;
    try{localStorage.setItem('nx_files_asked_v28','1')}catch{}
    sheet((box,close)=>{
      box.appendChild(el('h3','nx-dlg-title','استخدم ملفاتك داخل REVOX STUDIOS'));
      box.appendChild(el('p','nx-dlg-msg','للسماح للتطبيق بفتح ملفاتك وفحصها، يلزم منحه إذن الوصول إلى الوسائط واختيار مجلد عمل. القراءة تتم على جهازك فقط ولا يُرسل أي شيء إلى الإنترنت، ويمكنك التراجع في أي وقت.'));
      const row=el('div','nx-dlg-row');
      btn(row,'ليس الآن',close,'nx-cancel');
      btn(row,'متابعة',()=>{close();try{modules.filesAccess()}catch(_){}},'nx-ok');
      box.appendChild(row);
    });
  },6500);
})();
