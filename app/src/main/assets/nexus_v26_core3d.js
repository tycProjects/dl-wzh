/* REVOX STUDIOS V26.0 — Nexus Core 3D: custom WebGL crystal core (no libraries, fully offline).
   Used in: launch intro, home hero, and the upgraded Command Center stage. The old CSS cube stays as a fallback. */
(()=>{
  'use strict';
  if(window.NEXUS_CORE3D)return;
  const reduce=!!(window.matchMedia&&matchMedia('(prefers-reduced-motion: reduce)').matches);
  const PAL={
    ember:[[1,.62,.36],[1,.83,.47],[.37,.92,.83]],
    aurora:[[.37,.92,.83],[.65,.55,.98],[1,.83,.47]],
    rose:[[1,.49,.71],[.65,.55,.98],[.37,.92,.83]]
  };
  // ---------- tiny matrix helpers (column-major) ----------
  const I=()=>new Float32Array([1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1]);
  const mul=(a,b)=>{const o=new Float32Array(16);for(let i=0;i<4;i++)for(let j=0;j<4;j++){let s=0;for(let k=0;k<4;k++)s+=a[k*4+j]*b[i*4+k];o[i*4+j]=s}return o};
  const persp=(f,a,n,r)=>{const t=1/Math.tan(f/2),q=1/(n-r);return new Float32Array([t/a,0,0,0,0,t,0,0,0,0,(r+n)*q,-1,0,0,2*r*n*q,0])};
  const trans=(x,y,z)=>{const m=I();m[12]=x;m[13]=y;m[14]=z;return m};
  const rotX=a=>{const c=Math.cos(a),s=Math.sin(a);return new Float32Array([1,0,0,0,0,c,s,0,0,-s,c,0,0,0,0,1])};
  const rotY=a=>{const c=Math.cos(a),s=Math.sin(a);return new Float32Array([c,0,-s,0,0,1,0,0,s,0,c,0,0,0,0,1])};
  const rotZ=a=>{const c=Math.cos(a),s=Math.sin(a);return new Float32Array([c,s,0,0,-s,c,0,0,0,0,1,0,0,0,0,1])};
  const scl=s=>new Float32Array([s,0,0,0,0,s,0,0,0,0,s,0,0,0,0,1]);
  const lerp=(a,b,t)=>a+(b-a)*t, clamp=(v,a,b)=>Math.max(a,Math.min(b,v));
  const easeOutBack=t=>{const c1=1.70158,c3=c1+1;return 1+c3*Math.pow(t-1,3)+c1*Math.pow(t-1,2)};
  const easeOut=t=>1-Math.pow(1-t,3);

  // ---------- geometry ----------
  function icosphere(level){
    const t=(1+Math.sqrt(5))/2;
    let v=[[-1,t,0],[1,t,0],[-1,-t,0],[1,-t,0],[0,-1,t],[0,1,t],[0,-1,-t],[0,1,-t],[t,0,-1],[t,0,1],[-t,0,-1],[-t,0,1]].map(p=>{const l=Math.hypot(...p);return p.map(x=>x/l)});
    let f=[[0,11,5],[0,5,1],[0,1,7],[0,7,10],[0,10,11],[1,5,9],[5,11,4],[11,10,2],[10,7,6],[7,1,8],[3,9,4],[3,4,2],[3,2,6],[3,6,8],[3,8,9],[4,9,5],[2,4,11],[6,2,10],[8,6,7],[9,8,1]];
    for(let l=0;l<level;l++){
      const cache={},mid=(a,b)=>{const k=a<b?a+'_'+b:b+'_'+a;if(cache[k]!==undefined)return cache[k];const p=[(v[a][0]+v[b][0])/2,(v[a][1]+v[b][1])/2,(v[a][2]+v[b][2])/2],ln=Math.hypot(...p);v.push(p.map(x=>x/ln));return cache[k]=v.length-1};
      const nf=[];f.forEach(([a,b,c])=>{const ab=mid(a,b),bc=mid(b,c),ca=mid(c,a);nf.push([a,ab,ca],[b,bc,ab],[c,ca,bc],[ab,bc,ca])});f=nf;
    }
    const pos=[],nor=[],bar=[];
    f.forEach(([a,b,c])=>{
      const A=v[a],B=v[b],C=v[c];
      const e1=[B[0]-A[0],B[1]-A[1],B[2]-A[2]],e2=[C[0]-A[0],C[1]-A[1],C[2]-A[2]];
      let n=[e1[1]*e2[2]-e1[2]*e2[1],e1[2]*e2[0]-e1[0]*e2[2],e1[0]*e2[1]-e1[1]*e2[0]];const l=Math.hypot(...n)||1;n=n.map(x=>x/l);
      const cx=(A[0]+B[0]+C[0]),cy=(A[1]+B[1]+C[1]),cz=(A[2]+B[2]+C[2]);if(n[0]*cx+n[1]*cy+n[2]*cz<0)n=n.map(x=>-x);
      [[A,[1,0,0]],[B,[0,1,0]],[C,[0,0,1]]].forEach(([p,bb])=>{pos.push(...p);nor.push(...n);bar.push(...bb)});
    });
    return{pos:new Float32Array(pos),nor:new Float32Array(nor),bar:new Float32Array(bar),count:pos.length/3};
  }
  function ribbon(seg){const d=[];for(let i=0;i<=seg;i++){const u=i/seg;d.push(u,-1,u,1)}return new Float32Array(d)}

  // ---------- shaders ----------
  const VS_CORE=`attribute vec3 aPos;attribute vec3 aBary;attribute vec3 aFN;uniform mat4 uModel;uniform mat4 uVP;uniform float uTime;uniform float uAmp;varying vec3 vN;varying vec3 vW;varying vec3 vB;
void main(){float n=sin(dot(aPos,vec3(3.1,2.3,1.7))+uTime*1.7)+sin(dot(aPos,vec3(-2.2,3.3,2.9))-uTime*1.3);vec3 p=aPos*(1.0+uAmp*n*0.5);vec4 w=uModel*vec4(p,1.0);vW=w.xyz;vN=(uModel*vec4(aFN,0.0)).xyz;vB=aBary;gl_Position=uVP*w;}`;
  const FS_CORE=`precision mediump float;varying vec3 vN;varying vec3 vW;varying vec3 vB;uniform vec3 uA;uniform vec3 uB;uniform vec3 uC;uniform vec3 uCam;uniform float uGlow;uniform float uAlpha;
void main(){vec3 N=normalize(vN);vec3 V=normalize(uCam-vW);float fres=pow(1.0-max(dot(N,V),0.0),2.4);vec3 L=normalize(vec3(0.5,0.8,0.7));float diff=max(dot(N,L),0.0)*0.65+0.22;vec3 base=mix(uA,uB,0.5+0.5*N.y);vec3 col=base*diff*0.85+uC*fres*1.5;float e=1.0-smoothstep(0.0,0.07,min(min(vB.x,vB.y),vB.z));col+=mix(uC,vec3(1.0),0.35)*e*(0.55+0.6*uGlow);float a=(0.50+0.45*fres+e*0.45)*uAlpha;gl_FragColor=vec4(col*a,a);}`;
  const VS_RING=`attribute vec2 aUV;uniform mat4 uModel;uniform mat4 uVP;uniform float uR;uniform float uW;varying float vU;varying float vV;
void main(){float ang=aUV.x*6.2831853;float r=uR+aUV.y*uW;vec4 w=uModel*vec4(cos(ang)*r,0.0,sin(ang)*r,1.0);vU=aUV.x;vV=aUV.y;gl_Position=uVP*w;}`;
  const FS_RING=`precision mediump float;varying float vU;varying float vV;uniform vec3 uA;uniform vec3 uB;uniform float uAlpha;uniform float uTime;uniform float uDash;uniform float uSpeed;
void main(){float d=0.5+0.5*sin(vU*uDash*6.2831853-uTime*uSpeed);d=d*d*d;float a=uAlpha*(0.18+0.82*d)*(1.0-abs(vV));vec3 c=mix(uA,uB,vU);gl_FragColor=vec4(c*a,a);}`;
  const VS_PART=`attribute vec4 aSeed;uniform mat4 uModel;uniform mat4 uVP;uniform float uTime;uniform float uSize;uniform float uDpr;uniform float uSpread;uniform float uSpeed;varying float vT;
void main(){float a=aSeed.x+uTime*aSeed.z*uSpeed;float r=aSeed.y*uSpread;vec3 p=vec3(cos(a)*r,aSeed.w*uSpread*0.85,sin(a)*r);vec4 w=uModel*vec4(p,1.0);gl_Position=uVP*w;gl_PointSize=uSize*uDpr*(0.55+fract(aSeed.x*7.3))/gl_Position.w;vT=fract(aSeed.x*3.7);}`;
  const FS_PART=`precision mediump float;varying float vT;uniform vec3 uA;uniform vec3 uB;uniform float uBright;
void main(){float d=length(gl_PointCoord-0.5);float a=smoothstep(0.5,0.0,d);a*=a;vec3 c=mix(uA,uB,vT);gl_FragColor=vec4(c*a*uBright,a*uBright);}`;
  const VS_GLOW=`uniform mat4 uVP;uniform float uSize;uniform float uDpr;void main(){gl_Position=uVP*vec4(0.0,0.0,0.0,1.0);gl_PointSize=uSize*uDpr/gl_Position.w;}`;
  const FS_GLOW=`precision mediump float;uniform vec3 uA;uniform vec3 uC;uniform float uBright;
void main(){float d=length(gl_PointCoord-0.5)*2.0;float a=pow(clamp(1.0-d,0.0,1.0),2.2)*uBright;vec3 c=mix(uA,uC,d);gl_FragColor=vec4(c*a,a);}`;

  function create(canvas,opts){
    opts=opts||{};
    const gl=canvas.getContext('webgl',{antialias:opts.antialias!==false,alpha:true,premultipliedAlpha:true,powerPreference:'low-power'})||canvas.getContext('experimental-webgl');
    if(!gl)return null;
    const sh=(t,s)=>{const o=gl.createShader(t);gl.shaderSource(o,s);gl.compileShader(o);if(!gl.getShaderParameter(o,gl.COMPILE_STATUS)){console.error('NX3D shader',gl.getShaderInfoLog(o));return null}return o};
    const prog=(vs,fs)=>{const a=sh(gl.VERTEX_SHADER,vs),b=sh(gl.FRAGMENT_SHADER,fs);if(!a||!b)return null;const p=gl.createProgram();gl.attachShader(p,a);gl.attachShader(p,b);gl.linkProgram(p);if(!gl.getProgramParameter(p,gl.LINK_STATUS)){console.error('NX3D link',gl.getProgramInfoLog(p));return null}const u={},n=gl.getProgramParameter(p,gl.ACTIVE_UNIFORMS);for(let i=0;i<n;i++){const inf=gl.getActiveUniform(p,i);u[inf.name]=gl.getUniformLocation(p,inf.name)}p.u=u;return p};
    const pCore=prog(VS_CORE,FS_CORE),pRing=prog(VS_RING,FS_RING),pPart=prog(VS_PART,FS_PART),pGlow=prog(VS_GLOW,FS_GLOW);
    if(!pCore||!pRing||!pPart||!pGlow)return null;
    const buf=(data)=>{const b=gl.createBuffer();gl.bindBuffer(gl.ARRAY_BUFFER,b);gl.bufferData(gl.ARRAY_BUFFER,data,gl.STATIC_DRAW);return b};
    const ico=icosphere(2),bPos=buf(ico.pos),bNor=buf(ico.nor),bBar=buf(ico.bar);
    const SEG=120,rib=ribbon(SEG),bRib=buf(rib);
    const PN=opts.particles||520;const seed=new Float32Array(PN*4);
    for(let i=0;i<PN;i++){seed[i*4]=Math.random()*6.2832;seed[i*4+1]=1.55+Math.pow(Math.random(),1.6)*1.7;seed[i*4+2]=(Math.random()<.5?-1:1)*(.12+Math.random()*.38);seed[i*4+3]=(Math.random()-.5)*1.5}
    const bSeed=buf(seed);
    const attr=(p,name,b,size)=>{const l=gl.getAttribLocation(p,name);if(l<0)return;gl.bindBuffer(gl.ARRAY_BUFFER,b);gl.enableVertexAttribArray(l);gl.vertexAttribPointer(l,size,gl.FLOAT,false,0,0);return l};
    const S={yaw:.6,pitch:-.35,vy:0,vp:0,zoom:1,zoomT:1,palName:opts.palette||'ember',cur:PAL[opts.palette||'ember'].map(c=>c.slice()),energy:.4,energyT:.4,auto:opts.auto!==false,idle:0,t0:performance.now(),intro:opts.intro?0:1,introDur:opts.introDur||1.5,pulseT:-10,running:false,raf:0,dpr:1,w:0,h:0,quality:1,frames:0,acc:0,dead:false,resetAnim:null};
    const initial={yaw:.6,pitch:-.35,zoom:1};
    const energyNow=()=>{try{return localStorage.getItem('nx2_v25_focus_active')?1:.38}catch{return .38}};

    function resize(){
      const dprMax=opts.dprMax||2;S.dpr=Math.min(window.devicePixelRatio||1,dprMax)*S.quality;
      const w=Math.max(1,canvas.clientWidth),h=Math.max(1,canvas.clientHeight);
      const cw=Math.round(w*S.dpr),ch=Math.round(h*S.dpr);
      if(canvas.width!==cw||canvas.height!==ch){canvas.width=cw;canvas.height=ch}
      S.w=cw;S.h=ch;gl.viewport(0,0,cw,ch);
    }
    function drawRing(model,vp,R,W,alpha,time,dash,speed,A,B){
      gl.useProgram(pRing);const u=pRing.u;
      attr(pRing,'aUV',bRib,2);
      gl.uniformMatrix4fv(u.uModel,false,model);gl.uniformMatrix4fv(u.uVP,false,vp);
      gl.uniform1f(u.uR,R);gl.uniform1f(u.uW,W);gl.uniform1f(u.uAlpha,alpha);gl.uniform1f(u.uTime,time);gl.uniform1f(u.uDash,dash);gl.uniform1f(u.uSpeed,speed);
      gl.uniform3fv(u.uA,A);gl.uniform3fv(u.uB,B);
      gl.drawArrays(gl.TRIANGLE_STRIP,0,(SEG+1)*2);
    }
    function frame(now){
      if(S.dead)return;
      const t=(now-S.t0)/1000;
      const dt=Math.min(.05,(S._last?(now-S._last):16)/1000);S._last=now;
      // adaptive quality
      S.acc+=dt;S.frames++;if(S.frames===45){const avg=S.acc/45;if(avg>.026&&S.quality>.6){S.quality=Math.max(.6,S.quality-.2);resize()}S.frames=0;S.acc=0}
      // inputs & inertia
      S.energyT=energyNow();S.energy=lerp(S.energy,S.energyT,.04);
      const spin=reduce?.08:(.16+.5*S.energy);
      S.idle+=dt;
      if(S.resetAnim){const r=S.resetAnim;r.p=Math.min(1,r.p+dt/.7);const e=easeOut(r.p);S.yaw=lerp(r.y0,initial.yaw,e);S.pitch=lerp(r.p0,initial.pitch,e);S.zoomT=lerp(r.z0,1,e);S.vy=S.vp=0;if(r.p>=1)S.resetAnim=null}
      else{S.yaw+=S.vy*dt;S.pitch=clamp(S.pitch+S.vp*dt,-1.35,1.35);const damp=Math.pow(.04,dt);S.vy*=damp;S.vp*=damp;if(S.auto&&S.idle>1.8&&!S.dragging){S.yaw+=spin*dt;S.pitch=lerp(S.pitch,initial.pitch+Math.sin(t*.35)*.12,.02)}}
      S.zoom=lerp(S.zoom,S.zoomT,.12);
      for(let i=0;i<3;i++)for(let k=0;k<3;k++)S.cur[k][i]=lerp(S.cur[k][i],PAL[S.palName][k][i],.06);
      const A=S.cur[0],B=S.cur[1],C=S.cur[2];
      // intro progress
      let ip=1;if(S.intro<1){S.intro=Math.min(1,S.intro+dt/S.introDur);ip=S.intro}
      const eIn=easeOutBack(clamp(ip*1.15,0,1)),eSoft=easeOut(ip);
      // scene matrices
      const dist=4.5/ S.zoom;const asp=S.w/S.h;
      const proj=persp(.95,asp,.1,50),view=trans(0,0,-dist),vp=mul(proj,view);
      const rot=mul(rotX(S.pitch),rotY(S.yaw));
      const pulse=Math.max(0,1-(t-S.pulseT)/1.6);
      const bump=1+Math.max(0,1-(t-S.pulseT)/.5)*.14;
      const coreScale=(.82+.04*Math.sin(t*(1.2+S.energy)))*eIn*bump;
      const model=mul(rot,scl(coreScale));
      gl.disable(gl.SCISSOR_TEST);gl.clearColor(0,0,0,0);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
      gl.enable(gl.DEPTH_TEST);gl.depthMask(true);gl.enable(gl.BLEND);
      // core (premultiplied alpha)
      gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);
      gl.useProgram(pCore);const u=pCore.u;
      attr(pCore,'aPos',bPos,3);attr(pCore,'aFN',bNor,3);attr(pCore,'aBary',bBar,3);
      gl.uniformMatrix4fv(u.uModel,false,model);gl.uniformMatrix4fv(u.uVP,false,vp);gl.uniform1f(u.uTime,t);gl.uniform1f(u.uAmp,.045+.07*S.energy+.06*pulse);
      gl.uniform3fv(u.uA,A);gl.uniform3fv(u.uB,B);gl.uniform3fv(u.uC,C);gl.uniform3f(u.uCam,0,0,dist);gl.uniform1f(u.uGlow,S.energy+pulse);gl.uniform1f(u.uAlpha,eSoft);
      gl.drawArrays(gl.TRIANGLES,0,ico.count);
      // additive layers: no depth write
      gl.depthMask(false);gl.blendFunc(gl.ONE,gl.ONE);
      // inner glow
      gl.useProgram(pGlow);const g=pGlow.u;gl.uniformMatrix4fv(g.uVP,false,vp);gl.uniform1f(g.uSize,520*coreScale);gl.uniform1f(g.uDpr,S.dpr);gl.uniform3fv(g.uA,A);gl.uniform3fv(g.uC,C);gl.uniform1f(g.uBright,(.38+.3*S.energy+.4*pulse)*eSoft);
      gl.disable(gl.DEPTH_TEST);gl.drawArrays(gl.POINTS,0,1);gl.enable(gl.DEPTH_TEST);
      // rings
      const rm=(rx,rz,ry)=>mul(rot,mul(rotY(ry),mul(rotX(rx),rotZ(rz))));
      const ra=.85*eSoft;
      drawRing(rm(1.15,.0,t*.30),vp,1.62*eIn,.045,ra,t,3,1.6+S.energy*2,A,B);
      drawRing(rm(.35,.6,-t*.22),vp,1.98*eIn,.035,ra*.85,t,2,-1.2-S.energy,B,C);
      drawRing(rm(1.85,-.5,t*.16),vp,2.36*eIn,.03,ra*.7,t,4,1.0+S.energy,C,A);
      if(pulse>0){const k=1-pulse;drawRing(rm(1.05,0,0),vp,1.1+k*2.6,.07+k*.05,pulse*1.1,t,1,0,C,B)}
      // particles
      gl.useProgram(pPart);const q=pPart.u;attr(pPart,'aSeed',bSeed,4);
      gl.uniformMatrix4fv(q.uModel,false,rot);gl.uniformMatrix4fv(q.uVP,false,vp);gl.uniform1f(q.uTime,t);gl.uniform1f(q.uSize,15);gl.uniform1f(q.uDpr,S.dpr);
      gl.uniform1f(q.uSpread,lerp(3.2,1,eSoft)*(1+pulse*.25));gl.uniform1f(q.uSpeed,.6+S.energy);gl.uniform3fv(q.uA,A);gl.uniform3fv(q.uB,B);gl.uniform1f(q.uBright,(.55+.35*S.energy)*eSoft);
      gl.drawArrays(gl.POINTS,0,Math.round(PN*(S.quality<.8?.6:1)));
      if(opts.onframe)opts.onframe(S,t);
      if(S.running)S.raf=requestAnimationFrame(frame);
    }
    // ---------- interaction ----------
    const ptrs=new Map();let pinch0=0,zoom0=1,moved=0,downT=0,lastTap=0;
    const down=e=>{if(opts.noInput)return;canvas.setPointerCapture&&canvas.setPointerCapture(e.pointerId);ptrs.set(e.pointerId,{x:e.clientX,y:e.clientY});S.dragging=true;S.idle=0;S.resetAnim=null;moved=0;downT=performance.now();if(ptrs.size===2){const [a,b]=[...ptrs.values()];pinch0=Math.hypot(a.x-b.x,a.y-b.y);zoom0=S.zoomT}};
    const move=e=>{const p=ptrs.get(e.pointerId);if(!p)return;const dx=e.clientX-p.x,dy=e.clientY-p.y;p.x=e.clientX;p.y=e.clientY;S.idle=0;
      if(ptrs.size>=2){const [a,b]=[...ptrs.values()];const d=Math.hypot(a.x-b.x,a.y-b.y);if(pinch0>0)S.zoomT=clamp(zoom0*d/pinch0,.65,1.7);return}
      moved+=Math.abs(dx)+Math.abs(dy);const k=.011;S.yaw+=dx*k;S.pitch=clamp(S.pitch+dy*k*(opts.hero?0:1),-1.35,1.35);
      const dt=Math.max(.008,(performance.now()-(S._mt||performance.now()-16))/1000);S._mt=performance.now();S.vy=clamp(dx*k/dt,-9,9);S.vp=opts.hero?0:clamp(dy*k/dt,-9,9)};
    const up=e=>{ptrs.delete(e.pointerId);if(ptrs.size<2)pinch0=0;if(ptrs.size===0){S.dragging=false;S._mt=0;
        if(moved<8&&performance.now()-downT<350){const n=performance.now();if(n-lastTap<320){api.reset()}else{api.pulse()}lastTap=n}}};
    canvas.addEventListener('pointerdown',down);canvas.addEventListener('pointermove',move);canvas.addEventListener('pointerup',up);canvas.addEventListener('pointercancel',up);
    canvas.addEventListener('wheel',e=>{if(opts.noInput)return;e.preventDefault();S.zoomT=clamp(S.zoomT*(e.deltaY<0?1.08:.93),.65,1.7);S.idle=0},{passive:false});
    canvas.addEventListener('webglcontextlost',e=>{e.preventDefault();api.stop();S.dead=true;opts.onfail&&opts.onfail()});

    const api={
      state:S,
      start(){if(S.running||S.dead)return;S.running=true;S._last=0;resize();S.raf=requestAnimationFrame(frame)},
      stop(){S.running=false;cancelAnimationFrame(S.raf)},
      pulse(){S.pulseT=(performance.now()-S.t0)/1000;S.idle=0;try{navigator.vibrate&&navigator.vibrate(18)}catch{}},
      reset(){S.resetAnim={p:0,y0:S.yaw,p0:S.pitch,z0:S.zoomT};S.idle=0},
      nudge(d){S.vy+=d*3.2;S.idle=0},
      zoomBy(f){S.zoomT=clamp(S.zoomT*f,.65,1.7);S.idle=0},
      setAuto(v){S.auto=!!v;S.idle=0},
      setPalette(n){if(PAL[n])S.palName=n},
      resize,
      dispose(){S.dead=true;api.stop();try{const ext=gl.getExtension('WEBGL_lose_context');ext&&ext.loseContext()}catch{}}
    };
    resize();
    if('ResizeObserver'in window){new ResizeObserver(()=>{if(!S.dead)resize()}).observe(canvas)}else window.addEventListener('resize',resize);
    return api;
  }
  window.NEXUS_CORE3D={create,PAL,version:'26.0'};
})();
