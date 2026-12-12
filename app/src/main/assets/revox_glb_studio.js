/* REVOX GLB / GLTF Studio — real Three.js + GLTFLoader integration.
 * The renderer and loader are fetched from the pinned jsDelivr package via import map.
 * Models are parsed locally in the WebView; no model is uploaded.
 */
(function () {
  'use strict';
  const CDN_VERSION = '0.170.0';
  let THREE = null, GLTFLoader = null, renderer = null, scene = null, camera = null;
  let activeModel = null, mixer = null, frame = 0, resizeObserver = null;
  let dragging = false, lastX = 0, lastY = 0, autoRotate = false;
  let urls = [];
  let backdropHandler = null;
  const $ = (s, r = document) => r.querySelector(s);
  const escapeHtml = s => String(s).replace(/[&<>"']/g, c => ({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));

  function status(message, bad = false) {
    const el = $('#rx3d-status');
    if (el) { el.textContent = message; el.classList.toggle('rx3d-error', !!bad); }
  }
  function openPanel() {
    const modal = $('#modal'), title = $('#modalTitle'), eyebrow = $('#modalEyebrow'), body = $('#modalBody');
    if (!modal || !body) return;
    title.textContent = 'REVOX 3D MODEL STUDIO';
    if (eyebrow) eyebrow.textContent = 'REAL GLB / GLTF VIEWER · THREE.JS';
    body.innerHTML = `
      <section class="rx3d-wrap">
        <div class="rx3d-intro"><b>عارض نماذج ثلاثية الأبعاد حقيقي</b><p>يدعم ملفات GLB وGLTF. تتم المعالجة محلياً داخل WebView؛ لا يتم رفع ملفاتك إلى خادم.</p></div>
        <label class="rx3d-pick">اختيار نموذج وملفاته المرافقة
          <input id="rx3d-files" type="file" accept=".glb,.gltf,.bin,.png,.jpg,.jpeg,.webp,.ktx2" multiple>
        </label>
        <div class="rx3d-toolbar">
          <button type="button" class="action" id="rx3d-reset" disabled>إعادة العرض</button>
          <button type="button" class="action" id="rx3d-rotate" disabled>تدوير تلقائي: إيقاف</button>
          <button type="button" class="action" id="rx3d-wire" disabled>Wireframe</button>
        </div>
        <div id="rx3d-view" class="rx3d-view"><div class="rx3d-empty">اختر ملف GLB أو GLTF لعرضه هنا.<small>اسحب داخل المشهد للتدوير، واستخدم إصبعين أو عجلة الفأرة للتقريب.</small></div></div>
        <div id="rx3d-status" class="rx3d-status" role="status">جاهز. سيتم تحميل محرك Three.js عند فتح أول نموذج.</div>
        <div id="rx3d-info" class="rx3d-info">لم يتم تحميل نموذج بعد.</div>
        <p class="rx3d-note">ملاحظة: يحتاج المحرك إلى اتصال إنترنت لتحميل مكتبة Three.js أول مرة. ملفات GLTF ذات الموارد الخارجية تحتاج اختيار ملفاتها المرافقة مع النموذج. ملفات GLB المضمنة هي الأسهل للنقل.</p>
      </section>`;
    modal.classList.add('show');
    $('#rx3d-files').addEventListener('change', onFiles);
    $('#rx3d-reset').addEventListener('click', resetCamera);
    $('#rx3d-rotate').addEventListener('click', toggleRotate);
    $('#rx3d-wire').addEventListener('click', toggleWireframe);
    $('#closeModal')?.addEventListener('click', cleanup, { once: true });
    const backdrop = $('#modal');
    backdropHandler = e => { if (e.target === backdrop) { cleanup(); backdrop.classList.remove('show'); } };
    backdrop?.addEventListener('click', backdropHandler);
  }
  async function loadEngine() {
    if (THREE && GLTFLoader) return;
    status('تحميل محرك Three.js وGLTFLoader…');
    try {
      THREE = await import('three');
      ({ GLTFLoader } = await import('three/addons/loaders/GLTFLoader.js'));
    } catch (e) {
      THREE = GLTFLoader = null;
      throw new Error('تعذر تحميل مكتبة 3D. تحقق من الإنترنت أو دعم WebGL في WebView. ' + (e?.message || e));
    }
  }
  function initRenderer() {
    const host = $('#rx3d-view');
    if (!host) throw new Error('منطقة العرض غير موجودة.');
    if (renderer) { renderer.dispose(); renderer = null; }
    scene = new THREE.Scene();
    scene.background = new THREE.Color(0x0a1020);
    camera = new THREE.PerspectiveCamera(45, Math.max(1, host.clientWidth) / Math.max(1, host.clientHeight), 0.01, 10000);
    camera.position.set(3.5, 2.4, 4.5);
    renderer = new THREE.WebGLRenderer({ antialias: false, alpha: false, powerPreference: 'low-power' });
    renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 1.5));
    renderer.setSize(host.clientWidth || 320, host.clientHeight || 300, false);
    renderer.outputColorSpace = THREE.SRGBColorSpace;
    host.replaceChildren(renderer.domElement);
    const hemi = new THREE.HemisphereLight(0xc9ddff, 0x182033, 2.0); scene.add(hemi);
    const key = new THREE.DirectionalLight(0xffffff, 2.2); key.position.set(4, 6, 5); scene.add(key);
    const fill = new THREE.DirectionalLight(0x657dff, 0.8); fill.position.set(-4, 2, -3); scene.add(fill);
    const grid = new THREE.GridHelper(10, 20, 0x33476d, 0x1a2942); grid.position.y = -1.2; scene.add(grid);
    renderer.domElement.addEventListener('pointerdown', e => { dragging = true; lastX = e.clientX; lastY = e.clientY; renderer.domElement.setPointerCapture?.(e.pointerId); });
    renderer.domElement.addEventListener('pointermove', e => {
      if (!dragging || !activeModel) return;
      const dx = e.clientX - lastX, dy = e.clientY - lastY; lastX = e.clientX; lastY = e.clientY;
      activeModel.rotation.y += dx * 0.008; activeModel.rotation.x += dy * 0.008;
      renderOnce();
    });
    ['pointerup','pointercancel','lostpointercapture'].forEach(n => renderer.domElement.addEventListener(n, () => dragging = false));
    renderer.domElement.addEventListener('wheel', e => {
      e.preventDefault(); camera.position.multiplyScalar(e.deltaY > 0 ? 1.08 : 0.92); camera.position.clampLength(0.15, 500); renderOnce();
    }, { passive: false });
    if (resizeObserver) resizeObserver.disconnect();
    resizeObserver = new ResizeObserver(() => {
      if (!renderer || !camera || !host.isConnected) return;
      const w = Math.max(1, host.clientWidth), h = Math.max(1, host.clientHeight);
      camera.aspect = w / h; camera.updateProjectionMatrix(); renderer.setSize(w, h, false); renderOnce();
    });
    resizeObserver.observe(host);
    renderOnce();
  }
  function renderOnce() { if (renderer && scene && camera) renderer.render(scene, camera); }
  function disposeObject(obj) {
    obj?.traverse?.(o => {
      if (o.geometry) o.geometry.dispose();
      if (o.material) (Array.isArray(o.material) ? o.material : [o.material]).forEach(m => {
        Object.values(m).forEach(v => { if (v && v.isTexture) v.dispose(); }); m.dispose();
      });
    });
  }
  function frameModel(root) {
    const box = new THREE.Box3().setFromObject(root);
    if (box.isEmpty()) return;
    const size = box.getSize(new THREE.Vector3()), center = box.getCenter(new THREE.Vector3());
    root.position.sub(center);
    const maxDim = Math.max(size.x, size.y, size.z, 0.001);
    const distance = maxDim / (2 * Math.tan(THREE.MathUtils.degToRad(camera.fov / 2))) * 1.65;
    camera.position.set(distance * 0.8, distance * 0.55, distance);
    camera.near = Math.max(0.001, maxDim / 1000); camera.far = Math.max(100, maxDim * 100); camera.updateProjectionMatrix();
    camera.lookAt(0, 0, 0);
  }
  function modelStats(gltf, root) {
    let meshes = 0, vertices = 0, triangles = 0, materials = new Set();
    root.traverse(o => { if (o.isMesh) { meshes++; const count=o.geometry?.attributes?.position?.count || 0; vertices += count; const idx=o.geometry?.index; triangles += idx ? idx.count / 3 : count / 3; (Array.isArray(o.material)?o.material:[o.material]).forEach(m=>m&&materials.add(m)); } });
    const el = $('#rx3d-info'); if (el) el.textContent = `Meshes: ${meshes} · Vertices: ${vertices.toLocaleString()} · Materials: ${materials.size} · Animations: ${gltf.animations?.length || 0}`;
  }
  async function onFiles(e) {
    const files = [...(e.target.files || [])]; if (!files.length) return;
    const modelFile = files.find(f => /\.(glb|gltf)$/i.test(f.name));
    if (!modelFile) { status('اختر ملفاً بامتداد .glb أو .gltf.', true); return; }
    if (modelFile.size > 150 * 1024 * 1024) { status('حجم النموذج أكبر من الحد الآمن البالغ 150 MB.', true); return; }
    try {
      status('تهيئة المحرك…'); await loadEngine(); initRenderer();
      urls.forEach(URL.revokeObjectURL); urls = [];
      const fileMap = new Map();
      files.forEach(f => { const u = URL.createObjectURL(f); urls.push(u); fileMap.set(f.name, u); if (f.webkitRelativePath) fileMap.set(f.webkitRelativePath, u); });
      const manager = new THREE.LoadingManager();
      manager.setURLModifier(url => {
        if (/^(data:|blob:)/i.test(url)) return url;
        if (/^https?:/i.test(url)) throw new Error('تم منع الموارد الخارجية. اختر ملفات النموذج وموارده المحلية معاً.');
        const clean = decodeURIComponent(url).replace(/^\.\//, '');
        if (fileMap.has(clean)) return fileMap.get(clean);
        const base = clean.split('/').pop();
        const match = [...fileMap.entries()].find(([k]) => k === base || k.endsWith('/' + clean));
        if (match) return match[1];
        throw new Error('الملف المرافق غير محدد: ' + clean);
      });
      const loader = new GLTFLoader(manager);
      status('قراءة النموذج وتحميل موارده محلياً…');
      const buffer = await modelFile.arrayBuffer();
      const isGlb = /\.glb$/i.test(modelFile.name);
      const gltf = await new Promise((resolve, reject) => loader.parse(isGlb ? buffer : new TextDecoder().decode(buffer), '', resolve, reject));
      if (mixer) mixer.stopAllAction(); mixer = null;
      if (activeModel) { scene.remove(activeModel); disposeObject(activeModel); }
      activeModel = gltf.scene || gltf.scenes?.[0];
      if (!activeModel) throw new Error('لم يعثر GLTFLoader على مشهد داخل الملف.');
      scene.add(activeModel); frameModel(activeModel); modelStats(gltf, activeModel);
      if (mixer) mixer.stopAllAction(); mixer = gltf.animations?.length ? new THREE.AnimationMixer(activeModel) : null;
      if (mixer) gltf.animations.forEach(clip => mixer.clipAction(clip).play());
      $('#rx3d-reset').disabled = $('#rx3d-rotate').disabled = $('#rx3d-wire').disabled = false;
      status(`تم تحميل ${modelFile.name} بنجاح. ${files.length - 1} ملف مرافق محدد.`);
      if (frame) cancelAnimationFrame(frame); animate();
    } catch (err) { console.error('[REVOX 3D]', err); status('فشل تحميل النموذج: ' + (err?.message || err), true); }
    finally { e.target.value = ''; }
  }
  let previousTime = 0;
  function animate(time = 0) {
    if (!renderer || !$('#rx3d-view')?.isConnected) return;
    frame = requestAnimationFrame(animate);
    const delta = Math.min(0.05, Math.max(0, (time - previousTime) / 1000)); previousTime = time;
    if (autoRotate && activeModel) activeModel.rotation.y += delta * 0.35;
    if (mixer) mixer.update(delta);
    renderOnce();
  }
  function resetCamera() { if (activeModel) { activeModel.rotation.set(0,0,0); frameModel(activeModel); renderOnce(); } }
  function toggleRotate() { autoRotate = !autoRotate; const b=$('#rx3d-rotate'); if(b)b.textContent='تدوير تلقائي: '+(autoRotate?'تشغيل':'إيقاف'); }
  function toggleWireframe() { if (!activeModel) return; let enabled=false; activeModel.traverse(o=>{if(o.isMesh){(Array.isArray(o.material)?o.material:[o.material]).forEach(m=>{m.wireframe=!m.wireframe;enabled=m.wireframe;});}}); const b=$('#rx3d-wire'); if(b)b.textContent=enabled?'Wireframe: ON':'Wireframe: OFF'; renderOnce(); }
  function cleanup() {
    if (frame) cancelAnimationFrame(frame); frame = 0; autoRotate = false;
    if (backdropHandler) { $('#modal')?.removeEventListener('click', backdropHandler); backdropHandler = null; }
    if (resizeObserver) resizeObserver.disconnect(); resizeObserver = null;
    if (mixer) mixer.stopAllAction(); mixer = null;
    if (activeModel) disposeObject(activeModel); activeModel = null;
    urls.forEach(URL.revokeObjectURL); urls = [];
    if (renderer) { renderer.dispose(); renderer.forceContextLoss?.(); renderer.domElement.remove(); renderer = null; }
    scene = camera = null;
  }
  function install() {
    if (!window.modules) window.modules = {};
    window.modules.glbStudio = openPanel;
    const grid = document.querySelector('.modules');
    if (grid && !grid.querySelector('[data-module="glbStudio"]')) {
      const card = document.createElement('article'); card.className='module rx48-module'; card.dataset.module='glbStudio';
      card.innerHTML='<div class="rx48-module-icon blue">◇</div><div><h3>3D MODEL STUDIO</h3><p>عارض Three.js حقيقي لملفات GLB وGLTF والمواد والرسوم المتحركة.</p><small>يتطلب اتصالاً لتحميل المحرك</small></div><button class="arrow" type="button" aria-label="فتح استوديو النماذج">←</button>';
      card.addEventListener('click', openPanel); grid.appendChild(card);
      const chip=document.querySelector('#modules .chip'); if(chip)chip.textContent=grid.querySelectorAll('[data-module]').length+' وحدة';
    }
  }
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', install, { once: true }); else install();
  window.REVOX_3D = { version: CDN_VERSION, open: openPanel, cleanup };
})();
