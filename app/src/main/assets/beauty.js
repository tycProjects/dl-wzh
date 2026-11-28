/* Efeito Beleza: alisa e clareia só os tons de pele (GPU), preservando olhos, cabelo e contornos. */
const beautify = (() => {
  const VERTEX = 'attribute vec2 p;varying vec2 uv;void main(){uv=vec2(p.x,-p.y)*.5+.5;gl_Position=vec4(p,0.,1.);}';
  const FRAGMENT = `
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform sampler2D t;uniform vec2 radius;uniform float power;varying vec2 uv;
void main(){
  vec3 c=texture2D(t,uv).rgb,sum=c;float total=1.;
  for(int i=0;i<24;i++){
    float f=float(i)+.5,a=f*2.39996;
    vec3 s=texture2D(t,uv+vec2(cos(a),sin(a))*sqrt(f/24.)*radius).rgb,d=s-c;
    float w=exp(-dot(d,d)*30.);sum+=s*w;total+=w;
  }
  vec3 soft=sum/total;
  float y=dot(soft,vec3(.299,.587,.114)),cb=(soft.b-y)*.564+.5,cr=(soft.r-y)*.713+.5;
  float skin=smoothstep(.29,.32,cb)*(1.-smoothstep(.49,.52,cb))*smoothstep(.51,.535,cr)*(1.-smoothstep(.68,.71,cr))*smoothstep(.12,.25,y);
  float k=skin*power;
  vec3 o=mix(c,soft,k);
  gl_FragColor=vec4(o+o*(1.-o)*.18*k,1.);
}`;
  let canvas, gl, uniform, last, failed;
  function setup() {
    canvas = document.createElement('canvas'); last = '';
    gl = canvas.getContext('webgl', { preserveDrawingBuffer: true, antialias: false, depth: false });
    if (!gl) return false;
    const program = gl.createProgram();
    [[gl.VERTEX_SHADER, VERTEX], [gl.FRAGMENT_SHADER, FRAGMENT]].forEach(([type, source]) => {
      const shader = gl.createShader(type); gl.shaderSource(shader, source); gl.compileShader(shader); gl.attachShader(program, shader);
    });
    gl.linkProgram(program);
    if (!gl.getProgramParameter(program, gl.LINK_STATUS)) return false;
    gl.useProgram(program);
    gl.bindBuffer(gl.ARRAY_BUFFER, gl.createBuffer());
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
    const p = gl.getAttribLocation(program, 'p');
    gl.enableVertexAttribArray(p); gl.vertexAttribPointer(p, 2, gl.FLOAT, false, 0, 0);
    gl.bindTexture(gl.TEXTURE_2D, gl.createTexture());
    [gl.TEXTURE_WRAP_S, gl.TEXTURE_WRAP_T].forEach(k => gl.texParameteri(gl.TEXTURE_2D, k, gl.CLAMP_TO_EDGE));
    [gl.TEXTURE_MIN_FILTER, gl.TEXTURE_MAG_FILTER].forEach(k => gl.texParameteri(gl.TEXTURE_2D, k, gl.LINEAR));
    uniform = name => gl.getUniformLocation(program, name);
    return true;
  }
  // Devolve o quadro tratado; sem WebGL, devolve o próprio vídeo
  return (video, power) => {
    if (failed) return video;
    if (!gl || gl.isContextLost()) { if (!setup()) { failed = true; return video; } }
    const w = video.videoWidth, h = video.videoHeight, frame = `${video.currentTime} ${w} ${h} ${power}`;
    if (frame === last) return canvas;
    last = frame;
    if (canvas.width !== w || canvas.height !== h) { canvas.width = w; canvas.height = h; gl.viewport(0, 0, w, h); }
    const radius = Math.min(w, h) * .014;
    gl.texImage2D(gl.TEXTURE_2D, 0, gl.RGB, gl.RGB, gl.UNSIGNED_BYTE, video);
    gl.uniform2f(uniform('radius'), radius / w, radius / h); gl.uniform1f(uniform('power'), power);
    gl.drawArrays(gl.TRIANGLES, 0, 3);
    return canvas;
  };
})();
