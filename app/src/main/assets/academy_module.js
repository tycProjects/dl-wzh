/* REVOX STUDIOS V21.0 — Offline Arabic learning academy. */
(()=>{
'use strict';
const lessons=[
 {id:'html',title:'أساسيات HTML',level:'مبتدئ',desc:'تعرف إلى بنية صفحات الويب والعناصر الأساسية.',steps:[
  ['ما هي HTML؟','HTML هي لغة توصيف تحدد بنية صفحة الويب. تستخدم العناصر مثل العناوين والفقرات والروابط والصور لتنظيم المحتوى.'],
  ['العناصر والخصائص','يبدأ العنصر عادة بوسم افتتاحي وينتهي بوسم إغلاق. تضيف الخصائص معلومات مثل href للرابط وalt لوصف الصورة.'],
  ['بنية الصفحة','تتضمن الصفحة عادة <!doctype html> ثم html وhead وbody. يوضع المحتوى المرئي داخل body.']
 ],quiz:{q:'أي عنصر يُستخدم لعنوان رئيسي؟',opts:['<p>','<h1>','<img>'],a:1,why:'العنصر h1 يمثل العنوان الرئيسي في الصفحة.'}},
 {id:'css',title:'أساسيات CSS',level:'مبتدئ',desc:'تعلم تنسيق الألوان والمسافات والتخطيطات.',steps:[
  ['ما هي CSS؟','CSS مسؤولة عن مظهر الصفحة: الألوان والخطوط والمسافات والحدود وتخطيط العناصر.'],
  ['المحددات','يحدد CSS العنصر المراد تنسيقه. يبدأ محدد الصنف بنقطة مثل .card، ويبدأ محدد المعرّف بالرمز # مثل #header.'],
  ['التصميم المتجاوب','تسمح قواعد @media بتعديل التصميم حسب عرض الشاشة. استخدم Flexbox وGrid لبناء تخطيطات مرنة.']
 ],quiz:{q:'ما الخاصية التي تغيّر لون النص؟',opts:['background','font-size','color'],a:2,why:'الخاصية color تحدد لون النص.'}},
 {id:'js',title:'مبادئ JavaScript',level:'متوسط',desc:'افهم المتغيرات والدوال والتفاعل مع الصفحة.',steps:[
  ['المتغيرات','تستخدم const للقيم التي لا يعاد إسنادها، وlet للقيم التي قد تتغير. تجنب var في الشيفرات الجديدة.'],
  ['الدوال','الدالة تجمع خطوات قابلة لإعادة الاستخدام. يمكن تمرير قيم إليها وإرجاع نتيجة باستخدام return.'],
  ['التعامل مع الصفحة','تتيح DOM API اختيار عناصر الصفحة وتحديث محتواها والاستجابة للأحداث مثل click وinput.']
 ],quiz:{q:'أي كلمة تعرّف متغيراً قابلاً لإعادة الإسناد؟',opts:['const','let','return'],a:1,why:'let تسمح بإعادة إسناد قيمة المتغير.'}},
 {id:'safe',title:'مبادئ الأمن الرقمي',level:'مبتدئ',desc:'تعلم حماية البيانات وتطوير تطبيقات أكثر أماناً.',steps:[
  ['التحقق من المدخلات','تحقق من نوع البيانات وطولها وحدودها قبل استخدامها. لا تثق بالمدخلات القادمة من المستخدم أو الملفات.'],
  ['عرض النص بأمان','استخدم textContent لعرض النص غير الموثوق. تجنب إدخال بيانات المستخدم مباشرة داخل innerHTML.'],
  ['الخصوصية أولاً','اجمع أقل قدر ممكن من البيانات، واطلب الأذونات الضرورية فقط، ووضّح للمستخدم ما الذي يحفظ محلياً.']
 ],quiz:{q:'ما الخيار الأكثر أماناً لعرض نص أدخله المستخدم؟',opts:['innerHTML مباشرة','textContent','eval'],a:1,why:'textContent يعرض النص دون تفسيره كـ HTML.'}}
];
const getProgress=()=>db.get('academyProgress',{done:[],score:0,attempts:0});
const setDone=id=>{const p=getProgress();if(!p.done.includes(id))p.done.push(id);db.set('academyProgress',p);};
const escText=s=>String(s).replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
modules.academy=function(){
 const draw=()=>{
  const p=getProgress(),pct=Math.round(p.done.length/lessons.length*100);
  modal('أكاديمية NEXUS','<div class="nx-academy-hero"><small>مسار تعلم محلي</small><h3>طوّر مهاراتك خطوة بخطوة</h3><p>دروس قصيرة واختبارات بسيطة. تقدمك محفوظ على هذا الجهاز فقط.</p><div class="nx-progress"><span style="width:'+pct+'%"></span></div><b>'+p.done.length+' من '+lessons.length+' مسارات مكتملة · '+pct+'%</b></div><div id="nxAcademyList">'+lessons.map(l=>'<div class="nx-course"><div class="nx-course-head"><b>'+l.title+'</b><span class="chip">'+(p.done.includes(l.id)?'مكتمل':l.level)+'</span></div><p class="muted">'+l.desc+'</p><button class="action" data-course="'+l.id+'">'+(p.done.includes(l.id)?'مراجعة المسار':'ابدأ التعلم')+'</button></div>').join('')+'</div><div class="toolbox"><b>نتائجك</b><p>إجابات صحيحة: '+p.score+' · محاولات: '+p.attempts+'</p><button class="action danger" id="nxAcademyReset">إعادة تقدم الأكاديمية</button></div>','التعلم والتطوير');
  document.querySelectorAll('[data-course]').forEach(b=>b.onclick=()=>openLesson(b.dataset.course,0));
  const reset=document.getElementById('nxAcademyReset');if(reset)reset.onclick=()=>{if(confirm('هل تريد إعادة ضبط تقدم الأكاديمية؟')){db.set('academyProgress',{done:[],score:0,attempts:0});draw();}};
 };
 const openLesson=(id,index)=>{
  const l=lessons.find(x=>x.id===id);if(!l)return;
  const step=l.steps[index];
  modal(l.title,'<div class="nx-course-head"><span class="chip">الدرس '+(index+1)+' من '+l.steps.length+'</span><span class="muted">'+l.level+'</span></div><div class="nx-progress"><span style="width:'+Math.round((index+1)/(l.steps.length+1)*100)+'%"></span></div><div class="nx-lesson"><h3>'+step[0]+'</h3><p>'+step[1]+'</p></div><button class="action" id="nxLessonNext">'+(index<l.steps.length-1?'الدرس التالي':'ابدأ الاختبار')+'</button><button class="action" id="nxLessonBack">العودة إلى الأكاديمية</button>','أكاديمية NEXUS');
  document.getElementById('nxLessonNext').onclick=()=>index<l.steps.length-1?openLesson(id,index+1):openQuiz(id);
  document.getElementById('nxLessonBack').onclick=draw;
 };
 const openQuiz=id=>{
  const l=lessons.find(x=>x.id===id),q=l.quiz;
  modal('اختبار: '+l.title,'<div class="nx-lesson"><b>'+q.q+'</b>'+q.opts.map((o,i)=>'<button class="nx-quiz-option" data-answer="'+i+'">'+o+'</button>').join('')+'</div><p id="nxQuizFeedback" class="muted">اختر إجابة واحدة.</p><button class="action" id="nxQuizFinish" disabled>إنهاء الاختبار</button>','اختبر معلوماتك');
  let chosen=null;
  document.querySelectorAll('[data-answer]').forEach(b=>b.onclick=()=>{chosen=Number(b.dataset.answer);document.querySelectorAll('[data-answer]').forEach(x=>x.style.borderColor='');b.style.borderColor='var(--cyan)';});
  document.getElementById('nxQuizFinish').disabled=false;
  document.getElementById('nxQuizFinish').onclick=()=>{
   if(chosen===null){document.getElementById('nxQuizFeedback').textContent='اختر إجابة أولاً.';return;}
   const p=getProgress();p.attempts++;if(chosen===q.a){p.score++;if(!p.done.includes(id))p.done.push(id);document.getElementById('nxQuizFeedback').textContent='إجابة صحيحة! '+q.why;}else document.getElementById('nxQuizFeedback').textContent='ليست الإجابة الصحيحة. '+q.why;
   db.set('academyProgress',p);document.getElementById('nxQuizFinish').textContent='العودة إلى الأكاديمية';document.getElementById('nxQuizFinish').onclick=draw;
   log('تم إكمال اختبار أكاديمية NEXUS: '+l.title);
  };
 };
 draw();
};
const grid=document.querySelector('.modules');
if(grid&&!grid.querySelector('[data-module="academy"]')){
 const card=document.createElement('article');card.className='module';card.dataset.module='academy';
 card.innerHTML='<div class="module-icon violet">✦</div><div><h3>أكاديمية NEXUS</h3><p>دروس HTML وCSS وJavaScript والأمن الرقمي مع اختبارات محلية.</p><small>تعلم وتطوير المهارات</small></div><button class="arrow" type="button" aria-label="فتح الأكاديمية">←</button>';
 card.onclick=()=>modules.academy();grid.append(card);
}
const quick=document.querySelector('.quick-grid');
if(quick&&!quick.querySelector('[data-module="academy"]')){
 const b=document.createElement('button');b.className='quick';b.dataset.module='academy';b.innerHTML='✦<small>الأكاديمية</small>';b.onclick=()=>modules.academy();quick.append(b);
}
})();
