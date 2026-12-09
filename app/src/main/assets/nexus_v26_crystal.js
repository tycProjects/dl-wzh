/* REVOX STUDIOS V26.0 — "Nexus Crystal": real-time WebGL 3D core (no libraries, fully offline). */
(()=>{
  'use strict';
  const buzz=p=>{try{if(navigator.vibrate&&(!navigator.userActivation||navigator.userActivation.hasBeenActive))navigator.vibrate(p)}catch(_){}};
  if(window.NX3D)return;
  const REDUCED=matchMedia&&matchMedia('(prefers-reduced-motion: reduce)').matches;
  // ---------- tiny mat4 (column-major) ----------
  const I=()=>new Float32Array([1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1]);
  const mul=(a,b)=>{const o=new Float32Array(16);for(let c=0;c<4;c++)for(let r=0;r<4;r++){let s=0;for(let k=0;k<4;k++)s+=a[k*4+r]*b[c*4+k];o[c*4+r]=s}return o};
  const persp=(f,a,n,fr)=>{const t=1/Math.tan(f/2),o=new Float32Array(16);o[0]=t/a;o[5]=t;o[10]=(fr+n)/(n-fr);o[11]=-1;o[14]=2*fr*n/(n-fr);return o};
  const rotX=a=>{const c=Math.cos(a),s=Math.sin(a),m=I();m[5]=c;m[6]=s;m[9]=-s;m[10]=c;return m};
  const rotY=a=>{const c=Math.cos(a),s=Math.sin(a),m=I();m[0]=c;m[2]=-s;m[8]=s;m[10]=c;return m};
  const rotZ=a=>{const c=Math.cos(a),s=Math.sin(a),m=I();m[0]=c;m[1]=s;m[4]=-s;m[5]=c;return m};
  const trans=(x,y,z)=>{const m=I();m[12]=x;m[13]=y;m[14]=z;return m};
  const scl=s=>{const m=I();m[0]=m[5]=m[10]=s;return m};
  // ---------- geometry ----------
  function gem(){
    const t=(1+Math.sqrt(5))/2;
    let v=[[-1,t,0],[1,t,0],[-1,-t,0],[1,-t,0],[0,-1,t],[0,1,t],[0,-1,-t],[0,1,-t],[t,0,-1],[t,0,1],[-t,0,-1],[-t,0,1]].map(p=>{const l=Math.hypot(...p);return [p[0]/l,p[1]/l*1.22,p[2]/l]});
    const F=[[0,11,5],[0,5,1],[0,1,7],[0,7,10],[0,10,11],[1,5,9],[5,11,4],[11,10,2],[10,7,6],[7,1,8],[3,9,4],[3,4,2],[3,2,6],[3,6,8],[3,8,9],[4,9,5],[2,4,11],[6,2,10],[8,6,7],[9,8,1]];
    const pos=[],nor=[],bar=[];
    F.forEach(f=>{const a=v[f[0]];let b=v[f[1]],c=v[f[2]];const u=[b[0]-a[0],b[1]-a[1],b[2]-a[2]],w=[c[0]-a[0],c[1]-a[1],c[2]-a[2]];let n=[u[1]*w[2]-u[2]*w[1],u[2]*w[0]-u[0]*w[2],u[0]*w[1]-u[1]*w[0]];const l=Math.hypot(...n);n=n.map(x=>x/l);
      const cx=(a[0]+b[0]+c[0])/3,cy=(a[1]+b[1]+c[1])/3,cz=(a[2]+b[2]+c[2])/3;if(n[0]*cx+n[1]*cy+n[2]*cz<0){n=n.map(x=>-x);const tmp=b;b=c;c=tmp}
      [a,b,c].forEach((p,i)=>{pos.push(...p);nor.push(...n);bar.push(i==0?1:0,i==1?1:0,i==2?1:0)})});
    return{pos:new Float32Array(pos),nor:new Float32Array(nor),bar:new Float32Array(bar),count:F.length*3};
  }
  function torus(R,r,seg,tube){
    const pos=[],nor=[],u=[],idx=[];
    for(let i=0;i<=seg;i++){const a=i/seg*Math.PI*2,ca=Math.cos(a),sa=Math.sin(a);
      for(let j=0;j<=tube;j++){const b=j/tube*Math.PI*2,cb=Math.cos(b),sb=Math.sin(b);
        pos.push((R+r*cb)*ca,r*sb,(R+r*cb)*sa);nor.push(cb*ca,sb,cb*sa);u.push(i/seg)}}
    for(let i=0;i<seg;i++)for(let j=0;j<tube;j++){const a=i*(tube+1)+j,b=a+tube+1;idx.push(a,b,a+1,b,b+1,a+1)}
    return{pos:new Float32Array(pos),nor:new Float32Array(nor),u:new Float32Array(u),idx:new Uint16Array(idx),count:idx.length};
  }
  // ---------- shaders ----------
  const GV=`precision highp float;attribute vec3 aP;attribute vec3 aN;attribute vec3 aB;uniform mat4 uMVP;uniform mat4 uM;uniform float uExp;varying vec3 vN;varying vec3 vW;varying vec3 vB;
void main(){vec3 p=aP+aN*uExp;vN=mat3(uM)*aN;vW=(uM*vec4(p,1.)).xyz;vB=aB;gl_Position=uMVP*vec4(p,1.);}`;
  const GF=`#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\nvarying vec3 vN;varying vec3 vW;varying vec3 vB;uniform float uT;uniform float uE;uniform float uPulse;uniform float uInner;uniform vec3 uCam;uniform vec3 uCA;uniform vec3 uCB;
void main(){vec3 N=normalize(vN);if(!gl_FrontFacing)N=-N;vec3 V=normalize(uCam-vW);float nv=max(dot(N,V),0.);float fr=pow(1.-nv,2.4);
vec3 fr3=vec3(pow(1.-nv,2.0),pow(1.-nv,2.5),pow(1.-nv,3.1));
float e=1.-smoothstep(0.,.04,min(vB.x,min(vB.y,vB.z)));
vec3 warmA=vec3(1.,.55,.25),warmB=vec3(1.,.83,.45);
vec3 cool=mix(uCA,uCB,N.y*.5+.5),warm=mix(warmA,warmB,N.y*.5+.5);vec3 base=mix(cool,warm,uE);
if(uInner>.5){vec3 c=mix(mix(uCA,uCB,.5),vec3(1.),e*.45);c=mix(c,vec3(1.,.72,.38),uE);c*=(e*1.55+.06+fr*.5)*(.8+uPulse*.9);gl_FragColor=vec4(c*.85,0.);return;}
float t=nv*2.6+uT*.12+vW.y*.7;vec3 ir=.5+.5*cos(6.2831*(vec3(0.,.33,.67)+t));
vec3 L=normalize(vec3(cos(uT*.35)*.7,.8,sin(uT*.35)*.7+.45));float spec=pow(max(dot(reflect(-L,N),V),0.),52.);float dif=max(dot(N,L),0.)*.55+.45;
vec3 R=reflect(-V,N);
float sb=smoothstep(0.,.05,.16-abs(R.y-.38+.18*sin(uT*.3)))*smoothstep(1.,.2,abs(R.x));
float sb2=smoothstep(0.,.04,.1-abs(R.x-.6*sin(uT*.22+1.)))*smoothstep(1.,.3,abs(R.y));
vec3 env=(sb*.6+sb2*.75)*mix(vec3(.82,.95,1.),vec3(1.,.9,.7),uE);
vec3 edgeC=mix(mix(uCA,vec3(1.),.55),vec3(1.,.86,.55),uE);
vec3 col=base*dif*.32+ir*fr3*.8+vec3(spec)*1.15+env*(.22+fr*1.0)+base*.1+e*edgeC*(.5+uPulse*.95);
float a=clamp(.14+fr*.7+spec*.8+e*.5+(sb+sb2)*.22,0.,.93);gl_FragColor=vec4(col*a,a);}`;
  const RV=`precision highp float;attribute vec3 aP;attribute vec3 aN;attribute float aU;uniform mat4 uMVP;uniform mat4 uM;varying vec3 vN;varying float vU;varying vec3 vW;
void main(){vN=mat3(uM)*aN;vU=aU;vW=(uM*vec4(aP,1.)).xyz;gl_Position=uMVP*vec4(aP,1.);}`;
  const RF=`#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\nvarying vec3 vN;varying float vU;varying vec3 vW;uniform float uT;uniform float uE;uniform float uA;uniform float uPh;uniform float uSide;uniform vec3 uCam;uniform vec3 uCA;uniform vec3 uCB;
void main(){if(uSide<0.&&vW.z>0.)discard;if(uSide>0.&&vW.z<0.)discard;vec3 N=normalize(vN);vec3 V=normalize(uCam-vW);float fr=.35+.65*pow(1.-abs(dot(N,V)),1.5);
float comet=.25+.75*pow(.5+.5*sin(6.2831*(vU*1.-uT*.16*uPh)),6.);vec3 c=mix(mix(uCA,uCB,vU)*1.35+.12,mix(vec3(1.,.6,.3),vec3(1.,.9,.5),vU),uE);
float a=fr*comet*uA;gl_FragColor=vec4(c*a,a);}`;
  const PV=`precision highp float;attribute vec4 aS;uniform mat4 uMVP;uniform float uT;uniform float uB;uniform float uSz;uniform float uE;varying float vT;varying float vH;
void main(){float ang=aS.x+uT*aS.w*(1.+uE*1.6+uB*3.);float r=aS.y*(1.+uB*1.2);vec3 p=vec3(cos(ang)*r,aS.z+sin(uT*.6+aS.x*3.)*.06,sin(ang)*r);
vec4 c=uMVP*vec4(p,1.);gl_Position=c;gl_PointSize=uSz*(.5+aS.w*1.4)/c.w;vT=.5+.5*sin(uT*2.2+aS.x*11.);vH=aS.w;}`;
  const PF=`#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\nvarying float vT;varying float vH;uniform float uE;uniform vec3 uCA;uniform vec3 uCB;
void main(){vec2 d=gl_PointCoord-.5;float r=length(d)*2.;float a=smoothstep(1.,0.,r);a*=a;a*=.35+.65*vT;vec3 c=mix(mix(uCA,uCB,fract(vH*7.))*1.2+.2,mix(vec3(1.,.8,.5),vec3(1.,.95,.7),vH),uE);gl_FragColor=vec4(c*a,a);}`;
  const QV=`precision highp float;attribute vec2 aP;uniform vec2 uS;varying vec2 vUv;void main(){vUv=aP*.5+.5;gl_Position=vec4(aP*uS,0.,1.);}`;
  const QF=`#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\nvarying vec2 vUv;uniform float uE;uniform float uI;uniform float uT;uniform vec3 uCA;uniform vec3 uCB;
void main(){vec2 d=vUv-.5;float r=length(d)*2.;float g=(exp(-r*r*3.2)*.95+exp(-r*r*14.)*.7)*smoothstep(1.,.55,r);vec3 c=mix(uCA*1.15+.1,vec3(1.,.62,.25),uE);c=mix(c,mix(uCB,vec3(1.,.8,.4),uE),smoothstep(.2,.9,r)*.6);
float a=g*uI*(.86+.14*sin(uT*2.));gl_FragColor=vec4(c*a,a);}`;
  const TF=`#ifdef GL_FRAGMENT_PRECISION_HIGH\nprecision highp float;\n#else\nprecision mediump float;\n#endif\nvarying vec2 vUv;uniform sampler2D uTex;uniform float uI;void main(){vec4 t=texture2D(uTex,vec2(vUv.x,1.-vUv.y));gl_FragColor=vec4(t.rgb*t.a*uI,t.a*uI);}`;

  function nxTexture(gl){
    const c=document.createElement('canvas');c.width=c.height=256;const x=c.getContext('2d');x.clearRect(0,0,256,256);
    x.font='900 118px system-ui,Arial,sans-serif';x.textAlign='center';x.textBaseline='middle';x.shadowColor='rgba(120,230,255,.95)';x.shadowBlur=26;x.fillStyle='#fff';x.fillText('RX',128,134);x.shadowBlur=8;x.fillText('RX',128,134);
    const t=gl.createTexture();gl.bindTexture(gl.TEXTURE_2D,t);gl.pixelStorei(gl.UNPACK_PREMULTIPLY_ALPHA_WEBGL,false);gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,c);
    gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_MIN_FILTER,gl.LINEAR);gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_MAG_FILTER,gl.LINEAR);gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_WRAP_S,gl.CLAMP_TO_EDGE);gl.texParameteri(gl.TEXTURE_2D,gl.TEXTURE_WRAP_T,gl.CLAMP_TO_EDGE);return t;
  }
  const instances=new Set();let raf=0,last=0;
  function loop(now){
    raf=0;const dt=Math.min(.05,(now-last)/1000||.016);last=now;let any=false;
    instances.forEach(i=>{if(!i.canvas.isConnected){i.destroy();return}if(i.visible&&!document.hidden){any=true;i.frame(dt,now/1000)}});
    if(any)raf=requestAnimationFrame(loop);
  }
  const kick=()=>{if(!raf&&instances.size){last=performance.now();raf=requestAnimationFrame(loop)}};
  document.addEventListener('visibilitychange',()=>{if(!document.hidden)kick()});

  // ---------- palettes & global prefs ----------
  const PALETTES={
    aurora:{n:'أورورا',a:[.12,.78,.95],b:[.62,.42,1.]},
    ember:{n:'عنبري',a:[1.,.55,.3],b:[1.,.82,.42]},
    rose:{n:'وردي',a:[1.,.45,.7],b:[.65,.4,1.]},
    emerald:{n:'زمردي',a:[.2,.95,.62],b:[.1,.68,.92]},
    ice:{n:'جليدي',a:[.78,.9,1.],b:[.55,.66,1.]}
  };
  const store=(k,v)=>{try{if(v===undefined)return localStorage.getItem(k);localStorage.setItem(k,v)}catch(_){return null}};
  let GPAL=PALETTES[store('nx2_v28_palette')]?store('nx2_v28_palette'):'aurora';
  const LOWEND=(navigator.hardwareConcurrency||8)<=4||(navigator.deviceMemory||8)<=3;
  let GQ=['auto','high','low'].includes(store('nx2_v28_quality'))?store('nx2_v28_quality'):(LOWEND?'low':'auto');
  const pinchDist=m=>{const p=[...m.values()];return Math.hypot(p[0].x-p[1].x,p[0].y-p[1].y)};

  function create(canvas,opts={}){
    const gl=canvas.getContext('webgl',{alpha:true,premultipliedAlpha:true,antialias:true,powerPreference:'high-performance'})||canvas.getContext('experimental-webgl');
    if(!gl)return null;
    const mini=!!opts.mini;const D=mini?7:4.9;let quality=1,qmode=GQ;
    const capFor=()=>qmode==='low'?1:Math.min(window.devicePixelRatio||1,qmode==='high'?2.5:(mini?1.75:2.25));
    const prog=(vs,fs)=>{const p=gl.createProgram();[[gl.VERTEX_SHADER,vs],[gl.FRAGMENT_SHADER,fs]].forEach(([t,src])=>{const h=gl.createShader(t);gl.shaderSource(h,src);gl.compileShader(h);if(!gl.getShaderParameter(h,gl.COMPILE_STATUS))throw new Error(gl.getShaderInfoLog(h));gl.attachShader(p,h)});gl.linkProgram(p);if(!gl.getProgramParameter(p,gl.LINK_STATUS))throw new Error('link');return p};
    let P={};
    try{P={g:prog(GV,GF),r:prog(RV,RF),p:prog(PV,PF),q:prog(QV,QF),t:prog(QV,TF)}}catch(e){console.warn('NX3D shader',e);return null}
    const buf=(d,t=gl.ARRAY_BUFFER)=>{const b=gl.createBuffer();gl.bindBuffer(t,b);gl.bufferData(t,d,gl.STATIC_DRAW);return b};
    const G=gem(),T=torus(1,.011,mini?64:120,6);
    const gb={p:buf(G.pos),n:buf(G.nor),b:buf(G.bar)},tb={p:buf(T.pos),n:buf(T.nor),u:buf(T.u),i:buf(T.idx,gl.ELEMENT_ARRAY_BUFFER)};
    const N=mini?70:160,S=new Float32Array(N*4);for(let i=0;i<N;i++){S[i*4]=Math.random()*6.283;S[i*4+1]=1.35+Math.random()*1.15;S[i*4+2]=(Math.random()-.5)*1.7;S[i*4+3]=(.12+Math.random()*.38)*(Math.random()<.5?1:-1)}
    const sb=buf(S),qb=buf(new Float32Array([-1,-1,1,-1,-1,1,1,1]));const tex=nxTexture(gl);
    const U=(p,n)=>gl.getUniformLocation(p,n),A=(p,n)=>gl.getAttribLocation(p,n);
    const pal0=PALETTES[opts.palette||GPAL];
    const st={rx:-.38,ry:.6,vx:0,vy:0,auto:opts.auto!==false&&!REDUCED,idle:0,drag:false,energy:opts.energy||0,eT:opts.energy||0,pulse:0,burst:0,intro:opts.intro?0:1,speed:1,time:0,resetT:null,zoom:1,zT:1,
      pa:pal0.a.slice(),pb:pal0.b.slice(),ta:pal0.a.slice(),tb:pal0.b.slice()};
    const inst={canvas,visible:true,frame,destroy(){instances.delete(inst);try{ro.disconnect();io.disconnect()}catch(_){}
      ['pointerdown','pointermove','pointerup','pointercancel'].forEach((n,i)=>canvas.removeEventListener(n,[pd,pm,pu,pu][i]));
      window.removeEventListener('deviceorientation',dev);window.removeEventListener('nx:palette',onPal);window.removeEventListener('nx:quality',onQ);
      const e=gl.getExtension('WEBGL_lose_context');e&&e.loseContext()}};
    let W=0,H=0;
    function size(){const r=canvas.getBoundingClientRect(),d=capFor()*quality,w=Math.max(2,Math.round(r.width*d)),h=Math.max(2,Math.round(r.height*d));if(w!==canvas.width||h!==canvas.height){canvas.width=w;canvas.height=h}W=w;H=h}
    const ro=new ResizeObserver(size);ro.observe(canvas);size();
    const io=new IntersectionObserver(es=>{inst.visible=es[es.length-1].isIntersecting;if(inst.visible)kick()},{threshold:0.01});io.observe(canvas);
    // ----- interaction: drag = rotate, pinch = zoom, tap = pulse, double-tap = reset -----
    const ptrs=new Map();let lt=0,moved=0,t0=0,lastTap=0,pinch0=0,zoom0=1;
    const pd=e=>{ptrs.set(e.pointerId,{x:e.clientX,y:e.clientY});try{canvas.setPointerCapture(e.pointerId)}catch(_){}
      if(ptrs.size===1){st.drag=true;st.idle=0;moved=0;t0=performance.now();lt=t0}
      else if(ptrs.size===2){pinch0=pinchDist(ptrs)||1;zoom0=st.zT;st.drag=false;moved=99}};
    const pm=e=>{const p=ptrs.get(e.pointerId);if(!p)return;const dx=e.clientX-p.x,dy=e.clientY-p.y;p.x=e.clientX;p.y=e.clientY;
      if(ptrs.size===2){st.zT=Math.max(.7,Math.min(1.7,zoom0*pinchDist(ptrs)/pinch0));return}
      if(!st.drag)return;const n=performance.now(),dt=Math.max(8,n-lt)/1000;lt=n;moved+=Math.abs(dx)+Math.abs(dy);
      st.ry+=dx*.011;st.rx=Math.max(-1.25,Math.min(1.25,st.rx+dy*.009));st.vy=st.vy*.4+(dx*.011/dt)*.6;st.vx=st.vx*.4+(dy*.009/dt)*.6;st.idle=0};
    const pu=e=>{const had=ptrs.delete(e.pointerId);if(!had)return;
      if(ptrs.size===0&&st.drag){st.drag=false;const now=performance.now();
        if(moved<8&&now-t0<320){if(now-lastTap<340){inst.reset();st.zT=1;inst.pulse();lastTap=0}else{inst.pulse();lastTap=now}}}
      if(ptrs.size===1){const r=[...ptrs.values()][0];st.drag=true;lt=performance.now()}};
    canvas.style.touchAction='none';['pointerdown','pointermove','pointerup','pointercancel'].forEach((n,i)=>canvas.addEventListener(n,[pd,pm,pu,pu][i]));
    let tiltX=0,tiltY=0;const dev=e=>{if(e.gamma==null)return;tiltY=Math.max(-1,Math.min(1,e.gamma/40))*.22;tiltX=Math.max(-1,Math.min(1,((e.beta||0)-45)/40))*.16};
    if(!REDUCED)window.addEventListener('deviceorientation',dev,{passive:true});
    const onPal=e=>{const q=PALETTES[e.detail];if(q){st.ta=q.a.slice();st.tb=q.b.slice()}};
    const onQ=e=>{qmode=e.detail;quality=1;size()};
    window.addEventListener('nx:palette',onPal);window.addEventListener('nx:quality',onQ);
    gl.enable(gl.BLEND);gl.disable(gl.DEPTH_TEST);gl.clearColor(0,0,0,0);
    const attr=(p,name,b,n)=>{const l=A(p,name);if(l<0)return;gl.bindBuffer(gl.ARRAY_BUFFER,b);gl.enableVertexAttribArray(l);gl.vertexAttribPointer(l,n,gl.FLOAT,false,0,0)};
    const setPal=p=>{gl.uniform3fv(U(p,'uCA'),st.pa);gl.uniform3fv(U(p,'uCB'),st.pb)};
    let acc=0,cnt=0;
    function frame(dt,tm){
      st.time+=dt*st.speed;const t=st.time;
      if(st.intro<1)st.intro=Math.min(1,st.intro+dt/1.5);
      const ease=1-Math.pow(1-st.intro,3);
      st.energy+=(st.eT-st.energy)*Math.min(1,dt*3);
      st.pulse=Math.max(0,st.pulse-dt*1.6);st.burst=Math.max(0,st.burst-dt*.8);
      st.zoom+=(st.zT-st.zoom)*Math.min(1,dt*8);
      for(let i=0;i<3;i++){st.pa[i]+=(st.ta[i]-st.pa[i])*Math.min(1,dt*4);st.pb[i]+=(st.tb[i]-st.pb[i])*Math.min(1,dt*4)}
      if(!st.drag){
        st.idle+=dt;
        const spin=(st.auto&&st.idle>(st.vy?0:.2)?(.42+st.energy*1.1):0);
        st.ry+=(st.vy+(st.auto?spin*(1-Math.min(1,Math.abs(st.vy)/1.5)):0))*dt;
        st.rx+=st.vx*dt;
        const f=Math.exp(-dt*2.1);st.vx*=f;st.vy*=f;
        if(st.auto||st.idle>2.5){const tr=-.36+Math.sin(t*.55)*.1;st.rx+=(tr-st.rx)*Math.min(1,dt*.9)}
      }
      if(st.resetT){const k=Math.min(1,dt*5);st.rx+=(st.resetT.rx-st.rx)*k;let d=((st.resetT.ry-st.ry+Math.PI)%(Math.PI*2)+Math.PI*2)%(Math.PI*2)-Math.PI;st.ry+=d*k;st.vx=st.vy=0;if(Math.abs(d)<.01&&Math.abs(st.resetT.rx-st.rx)<.01)st.resetT=null}
      size();gl.viewport(0,0,W,H);gl.clear(gl.COLOR_BUFFER_BIT);
      const Dz=D/st.zoom,asp=W/H,proj=persp(.72,asp,.1,60),view=trans(0,0,-Dz+(1-ease)*3),
        bob=trans(0,Math.sin(t*1.1)*.07,0),
        sc=scl((.9+st.pulse*.1+Math.sin(t*2)*.008)*(.3+.7*ease)),
        scene=mul(bob,mul(rotX(st.rx+tiltX),rotY(st.ry+tiltY))),
        VP=mul(proj,view),cam=[0,0,Dz-(1-ease)*3],E=st.energy,low=qmode==='low';
      const expl=Math.pow(1-ease,2)*2.4+Math.sin(Math.min(1,st.burst)*Math.PI)*.2;
      // 1) particles
      gl.useProgram(P.p);gl.blendFunc(gl.ONE,gl.ONE);
      attr(P.p,'aS',sb,4);gl.uniformMatrix4fv(U(P.p,'uMVP'),false,mul(VP,mul(scene,scl(.62+.38*ease))));setPal(P.p);
      gl.uniform1f(U(P.p,'uT'),t);gl.uniform1f(U(P.p,'uB'),st.burst);gl.uniform1f(U(P.p,'uE'),E);gl.uniform1f(U(P.p,'uSz'),(mini?5.5:8)*(W/Math.max(1,canvas.clientWidth))*Dz);
      gl.drawArrays(gl.POINTS,0,low?Math.round(N*.45):N);
      // rings helper (side -1 = behind crystal, +1 = in front)
      const rings=[[1.62,rotZ(.35),1,.9],[1.95,mul(rotX(1.15),rotZ(-.4)),-1,.75],[2.3,mul(rotX(.5),rotZ(1.1)),.7,.6]];
      const drawRings=side=>{
        gl.useProgram(P.r);gl.blendFunc(gl.ONE,gl.ONE);
        attr(P.r,'aP',tb.p,3);attr(P.r,'aN',tb.n,3);attr(P.r,'aU',tb.u,1);gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER,tb.i);
        gl.uniform1f(U(P.r,'uT'),t);gl.uniform1f(U(P.r,'uE'),E);gl.uniform3fv(U(P.r,'uCam'),cam);gl.uniform1f(U(P.r,'uSide'),side);setPal(P.r);
        rings.forEach(([R,tilt,ph,al])=>{const m=mul(scene,mul(tilt,mul(rotY(t*.25*ph*(1+E)),scl(R*(.55+.45*ease)))));
          gl.uniformMatrix4fv(U(P.r,'uM'),false,m);gl.uniformMatrix4fv(U(P.r,'uMVP'),false,mul(VP,m));gl.uniform1f(U(P.r,'uA'),al*ease);gl.uniform1f(U(P.r,'uPh'),ph);gl.drawElements(gl.TRIANGLES,T.count,gl.UNSIGNED_SHORT,0)});
        if(st.pulse>.02||st.burst>.02){const k=1-Math.max(st.pulse,st.burst*1.1),m=mul(scene,mul(rotX(1.5708),scl(1.2+k*2.2)));gl.uniform1f(U(P.r,'uSide'),0);gl.uniformMatrix4fv(U(P.r,'uM'),false,m);gl.uniformMatrix4fv(U(P.r,'uMVP'),false,mul(VP,m));gl.uniform1f(U(P.r,'uA'),(side<=0?Math.max(st.pulse,st.burst):0)*1.6);gl.uniform1f(U(P.r,'uPh'),0);gl.drawElements(gl.TRIANGLES,T.count,gl.UNSIGNED_SHORT,0)}
      };
      drawRings(-1);
      // 2) core glow + NX
      const sq=(.8+st.pulse*.4+E*.1)*ease,base=asp>=1?[sq/asp,sq]:[sq,sq*asp];
      gl.useProgram(P.q);gl.blendFunc(gl.ONE,gl.ONE);attr(P.q,'aP',qb,2);gl.uniform2fv(U(P.q,'uS'),base);gl.uniform1f(U(P.q,'uE'),E);gl.uniform1f(U(P.q,'uI'),.9+st.pulse*.7);gl.uniform1f(U(P.q,'uT'),t);setPal(P.q);gl.drawArrays(gl.TRIANGLE_STRIP,0,4);
      gl.useProgram(P.t);gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);attr(P.t,'aP',qb,2);gl.uniform2fv(U(P.t,'uS'),base.map(v=>v*.42*(1+st.pulse*.18)));gl.activeTexture(gl.TEXTURE0);gl.bindTexture(gl.TEXTURE_2D,tex);gl.uniform1i(U(P.t,'uTex'),0);gl.uniform1f(U(P.t,'uI'),ease);gl.drawArrays(gl.TRIANGLE_STRIP,0,4);
      // 3) glass crystal (+ inner counter-rotating gem)
      gl.useProgram(P.g);
      attr(P.g,'aP',gb.p,3);attr(P.g,'aN',gb.n,3);attr(P.g,'aB',gb.b,3);setPal(P.g);
      gl.uniform1f(U(P.g,'uT'),t);gl.uniform1f(U(P.g,'uE'),E);gl.uniform1f(U(P.g,'uPulse'),st.pulse);gl.uniform3fv(U(P.g,'uCam'),cam);
      if(!low){
        const im=mul(scene,mul(scl(.5*(.3+.7*ease)),mul(rotY(-t*.9),rotX(t*.55))));
        gl.blendFunc(gl.ONE,gl.ONE);gl.uniform1f(U(P.g,'uInner'),1);gl.uniform1f(U(P.g,'uExp'),expl*.3);
        gl.uniformMatrix4fv(U(P.g,'uM'),false,im);gl.uniformMatrix4fv(U(P.g,'uMVP'),false,mul(VP,im));
        gl.enable(gl.CULL_FACE);gl.cullFace(gl.BACK);gl.drawArrays(gl.TRIANGLES,0,G.count);gl.disable(gl.CULL_FACE);
      }
      const gm=mul(scene,sc);gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);gl.uniform1f(U(P.g,'uInner'),0);gl.uniform1f(U(P.g,'uExp'),expl);
      gl.uniformMatrix4fv(U(P.g,'uM'),false,gm);gl.uniformMatrix4fv(U(P.g,'uMVP'),false,mul(VP,gm));
      gl.enable(gl.CULL_FACE);gl.cullFace(gl.FRONT);gl.drawArrays(gl.TRIANGLES,0,G.count);gl.cullFace(gl.BACK);gl.drawArrays(gl.TRIANGLES,0,G.count);gl.disable(gl.CULL_FACE);
      // 4) front halves of the rings pass over the crystal
      drawRings(1);
      // adaptive quality (auto mode only; "high" keeps a floor)
      acc+=dt;cnt++;if(cnt>=40){const avg=acc/cnt,floor=qmode==='high'?.85:.55;if(qmode!=='low'){if(avg>.03&&quality>floor)quality*=.8;else if(avg<.019&&quality<1)quality=Math.min(1,quality*1.1)}acc=cnt=0}
    }
    canvas.addEventListener('webglcontextlost',e=>{e.preventDefault();inst.destroy();canvas.dispatchEvent(new CustomEvent('nx3d-lost'))});
    const buzz=p=>{try{if(navigator.vibrate&&(!navigator.userActivation||navigator.userActivation.hasBeenActive))navigator.vibrate(p)}catch(_){}};
    Object.assign(inst,{
      pulse(){st.pulse=1;st.burst=Math.max(st.burst,.5);buzz(18)},
      burstNow(){st.burst=1;st.pulse=1;buzz([30,40,30])},
      impulse(dx,dy){st.vy+=dx;st.vx+=dy;st.idle=0},
      setAuto(v){st.auto=!!v;st.idle=0},isAuto:()=>st.auto,
      setEnergy(v){st.eT=Math.max(0,Math.min(1,v))},getEnergy:()=>st.eT,
      reset(){st.resetT={rx:-.38,ry:.6};st.zT=1;st.idle=0},
      setSpeed(v){st.speed=v},getZoom:()=>st.zT
    });
    instances.add(inst);kick();return inst;
  }
  const setPalette=n=>{if(!PALETTES[n])return;GPAL=n;store('nx2_v28_palette',n);window.dispatchEvent(new CustomEvent('nx:palette',{detail:n}))};
  const setQuality=m=>{if(!['auto','high','low'].includes(m))return;GQ=m;store('nx2_v28_quality',m);window.dispatchEvent(new CustomEvent('nx:quality',{detail:m}))};
  window.NX3D={create,palettes:PALETTES,setPalette,setQuality,getPalette:()=>GPAL,getQuality:()=>GQ,supported:(()=>{try{const c=document.createElement('canvas');return !!(c.getContext('webgl')||c.getContext('experimental-webgl'))}catch{return false}})(),reduced:REDUCED};
})();
