// Envoie au jeu les images brutes de la vidéo principale quand elle remplit la page (voir VideoFeed). Sinon, le jeu garde la capture de la page.
(()=>{if(window.__mmV||window.top!==window)return;const S=window.__mmV={any:0,hold:false,on:false,stat:{n:0,skip:0,c:0,s:0,err:''}},st=S.stat;
// Film HDR ou 10 bits : Chrome n'en donne pas les images brutes. Un canevas 2D les passe en couleurs ordinaires, comme à
// l'écran (WebGL seul les laisse ternes), puis WebGL les range en I420 et les relit : une lecture directe du canevas 2D prend 300 ms.
const PACK=`#version 300 es
precision highp float;precision highp int;uniform sampler2D t;uniform ivec2 s;out vec4 o;const vec3 L=vec3(.2126,.7152,.0722);
float at(int b,int y){vec2 z=vec2(s);if(y<s.y)return dot(texture(t,(vec2(b,y)+.5)/z).rgb,L);
int r=y-s.y,q=s.y/4,w=s.x/2;bool v=r>=q;if(v)r-=q;vec3 c=texture(t,vec2(2*(b%w)+1,2*(2*r+b/w)+1)/z).rgb;float l=dot(c,L);return (v?(c.r-l)/1.5748:(c.b-l)/1.8556)+128./255.;}
void main(){ivec2 p=ivec2(gl_FragCoord.xy);int b=p.x*4;o=vec4(at(b,p.y),at(b+1,p.y),at(b+2,p.y),at(b+3,p.y));}`;
const src=`let ws,buf,wait,gl,cv,cx,W,H,ok=new Promise(r=>{ws=new WebSocket('ws://127.0.0.1:__PORT__/__TOKEN__');ws.binaryType='arraybuffer';ws.onopen=()=>r(1);ws.onerror=()=>r(0);ws.onclose=()=>{wait&&wait();postMessage({closed:1})};ws.onmessage=()=>wait&&wait()});
onmessage=async e=>{const {f,at,q}=e.data,T=performance.now();try{if(!await ok)throw 'connexion';if(f.format!='NV12'&&f.format!='I420'){const k=Math.min(1,3840/f.displayWidth,2160/f.displayHeight),w=Math.round(f.displayWidth*k)&~7,h=Math.round(f.displayHeight*k)&~3,n=w*h*3/2;
if(!gl){gl=new OffscreenCanvas(8,8).getContext('webgl2');if(!gl)throw 'webgl';const p=gl.createProgram();for(const [k,c] of [[gl.VERTEX_SHADER,'#version 300 es\\nvoid main(){gl_Position=vec4(vec2((gl_VertexID<<1)&2,gl_VertexID&2)*2.-1.,0,1);}'],[gl.FRAGMENT_SHADER,${JSON.stringify(PACK)}]]){const x=gl.createShader(k);gl.shaderSource(x,c);gl.compileShader(x);gl.attachShader(p,x)}gl.linkProgram(p);if(!gl.getProgramParameter(p,gl.LINK_STATUS))throw 'webgl '+gl.getProgramInfoLog(p);gl.useProgram(p);gl.u=gl.getUniformLocation(p,'s');
gl.bindTexture(gl.TEXTURE_2D,gl.createTexture());for(const [a,b] of [[gl.TEXTURE_MIN_FILTER,gl.LINEAR],[gl.TEXTURE_WRAP_S,gl.CLAMP_TO_EDGE],[gl.TEXTURE_WRAP_T,gl.CLAMP_TO_EDGE]])gl.texParameteri(gl.TEXTURE_2D,a,b);gl.bindFramebuffer(gl.FRAMEBUFFER,gl.createFramebuffer());gl.bindRenderbuffer(gl.RENDERBUFFER,gl.createRenderbuffer());gl.bindBuffer(gl.PIXEL_PACK_BUFFER,gl.createBuffer())}
if(W!=w||H!=h){W=w;H=h;cv=new OffscreenCanvas(w,h);cx=cv.getContext('2d',{alpha:false});gl.renderbufferStorage(gl.RENDERBUFFER,gl.RGBA8,w/4,h*3/2);gl.framebufferRenderbuffer(gl.FRAMEBUFFER,gl.COLOR_ATTACHMENT0,gl.RENDERBUFFER,gl.getParameter(gl.RENDERBUFFER_BINDING));gl.bufferData(gl.PIXEL_PACK_BUFFER,n,gl.STREAM_READ);gl.viewport(0,0,w/4,h*3/2);gl.uniform2i(gl.u,w,h)}
cx.drawImage(f,0,0,w,h);f.close();gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA8,gl.RGBA,gl.UNSIGNED_BYTE,cv);gl.drawArrays(gl.TRIANGLES,0,3);gl.readPixels(0,0,w/4,h*3/2,gl.RGBA,gl.UNSIGNED_BYTE,0);const y=gl.fenceSync(gl.SYNC_GPU_COMMANDS_COMPLETE,0);gl.flush();while(gl.clientWaitSync(y,0,0)==gl.TIMEOUT_EXPIRED)await new Promise(r=>setTimeout(r,1));gl.deleteSync(y);
if(!buf||buf.byteLength!=n+56)buf=new ArrayBuffer(n+56);gl.getBufferSubData(gl.PIXEL_PACK_BUFFER,0,new Uint8Array(buf,56));const d=new DataView(buf);[w,h,1,w,w/2,w*h,w*h*5/4,3].forEach((v,i)=>d.setInt32(i*4,v,true));d.setFloat64(32,at,true);q.forEach((v,i)=>d.setFloat32(40+i*4,v,true));const t1=performance.now(),done=new Promise(r=>wait=r);ws.send(buf);await done;postMessage({c:t1-T,s:performance.now()-t1});return}const n=f.allocationSize();if(!buf||buf.byteLength!=n+56)buf=new ArrayBuffer(n+56);const r=f.visibleRect;
const nv=f.format=='NV12';const L=await f.copyTo(new Uint8Array(buf,56)),d=new DataView(buf),cs=f.colorSpace,sd=cs.matrix=='smpte170m'||cs.matrix=='bt470bg'||!cs.matrix&&r.height<720;
[r.width,r.height,nv?0:1,L[0].stride,L[1].stride,L[1].offset,nv?0:L[2].offset,(sd?0:1)|(cs.fullRange?2:0)].forEach((v,i)=>d.setInt32(i*4,v,true));d.setFloat64(32,at,true);q.forEach((v,i)=>d.setFloat32(40+i*4,v,true));
f.close();const t1=performance.now(),done=new Promise(r=>wait=r);ws.send(buf);await done;postMessage({c:t1-T,s:performance.now()-t1})}catch(x){try{f.close()}catch(_){}postMessage({err:String(x)})}}`;
let free=null,v=null,gen=0,odd=0,last=0,gap=33,bad=0,pm=0,pt=null;
// Heure de l'image d'après la vidéo elle-même : l'écran de Chrome avance par pas de 16 ms, un film à 24 images/s y sort irrégulier
function clock(m,meta){const ex=performance.timeOrigin+meta.expectedDisplayTime,mt=meta.mediaTime*1000;let t=pt===null?ex:pt+(mt-pm)/(m.playbackRate||1);if(Math.abs(ex-t)>80)t=ex;else t+=(ex-t)*.06;pm=mt;pt=t;return t}
function lanes(){const u=URL.createObjectURL(new Blob([src],{type:'text/javascript'}));free=[];for(let i=0;i<3;i++){const w=new Worker(u);
 w.onmessage=e=>{if(e.data.closed){bad=99;return}free.push(w);if(e.data.err){st.err=e.data.err;bad++}else{bad=0;st.n++;st.c+=e.data.c;st.s+=e.data.s}};free.push(w)}}
// Place de l'image dans la page (fractions), selon object-fit
function place(m){const r=m.getBoundingClientRect(),W=innerWidth,H=innerHeight,fit=getComputedStyle(m).objectFit,a=m.videoWidth/m.videoHeight;let w=r.width,h=r.height;
 if(fit!='fill'){const k=fit=='cover'?Math.max(w/a,h):Math.min(w/a,h);w=k*a;h=k}return [(r.left+(r.width-w)/2)/W,(r.top+(r.height-h)/2)/H,w/W,h/H]}
// S.any (heure, renouvelée par Clip.java) : la vidéo seule est voulue, où qu'elle soit dans la page ; __SEUL__ : jamais autrement
const any=()=>Date.now()-S.any<2500;
function fills(m){if(!m.videoWidth||m.paused||m.ended||m.readyState<2||getComputedStyle(m).visibility=='hidden')return false;if(__SEUL__||any())return any();const p=place(m);
 return (p[2]>.97||p[3]>.97)&&Math.abs(p[0]+p[2]/2-.5)<.03&&Math.abs(p[1]+p[3]/2-.5)<.03}
function pump(m,g){m.requestVideoFrameCallback((now,meta)=>{if(g!==gen||m!==v)return;pump(m,g);const t=meta.presentationTime;if(last&&t-last<200)gap+=(t-last-gap)*.05;last=t;const at=clock(m,meta);
 if(S.on)cast(m,now,meta.expectedDisplayTime);if(S.hold||!S.on)return;if(m.videoHeight>1440&&gap<24&&(odd^=1))return; // 4K à 60 images/s : une sur deux, régulière
 const w=free.shift();if(!w){st.skip++;return}try{const f=new VideoFrame(m);w.postMessage({f,at,q:S.rect},[f])}catch(x){st.err=String(x);bad++;free.push(w)}})}
// Diffusion aux autres joueurs : la vidéo est encodée ici (720p, 30 images/s) et le jeu transmet les morceaux. Le jeu renouvelle S.cast tant qu'il en veut.
const KINDS=[{codec:'avc1.42E01F',avc:{format:'annexb'}},{codec:'vp8'}];let enc=null,ews=null,ekey='',en=0,eskip=0,force=true,kind=-1;S.cast=0;
function stopCast(){if(enc){try{enc.close()}catch(e){}enc=null}if(ews){ews.close();ews=null}ekey=''}
function cast(m,now,at){if(Date.now()-S.cast>2000||kind>=KINDS.length||typeof VideoEncoder=='undefined'){if(ews)stopCast();return}if(gap<25&&++eskip%Math.round(33/gap))return; // 60 images/s : une sur deux, régulière
 if(!ews){ews=new WebSocket('ws://127.0.0.1:__PORT__/__TOKEN__-c');ews.binaryType='arraybuffer';ews.onclose=stopCast;return}if(ews.readyState!=1)return;
 if(kind<0){kind=-2;(async()=>{let i=0;for(;i<KINDS.length;i++)try{if((await VideoEncoder.isConfigSupported({...KINDS[i],width:1280,height:720,bitrate:2.5e6,framerate:30,latencyMode:'realtime'})).supported)break}catch(e){}kind=i})();return}
 const a=m.videoWidth/m.videoHeight;let h=Math.min(720,m.videoHeight),w=h*a;if(w>1280){w=1280;h=w/a}w=Math.max(64,Math.round(w/2)*2);h=Math.max(64,Math.round(h/2)*2);const k=w+'x'+h;
 if(!enc||k!==ekey){if(enc)try{enc.close()}catch(e){}ekey=k;force=true;const c=kind;enc=new VideoEncoder({error:e=>{st.err='encodeur '+e;enc=null;kind=c+1},output:o=>{if(!ews||ews.readyState!=1)return;if(ews.bufferedAmount>1.5e6){force=true;return}
   const b=new ArrayBuffer(32+o.byteLength),d=new DataView(b);d.setInt32(0,o.type=='key'?1:0,true);d.setInt32(4,c,true);d.setFloat64(8,o.timestamp/1000,true);(S.rect||[0,0,1,1]).forEach((v,i)=>d.setFloat32(16+i*4,v,true));o.copyTo(new Uint8Array(b,32));ews.send(b)}});
  enc.configure({...KINDS[kind],width:w,height:h,bitrate:2.5e6,framerate:30,latencyMode:'realtime'})}
 if(enc.encodeQueueSize>4)return;let f;try{f=new VideoFrame(m,{timestamp:Math.round((performance.timeOrigin+at)*1000)});enc.encode(f,{keyFrame:force||en%60==0});en++;force=false}catch(x){st.err=String(x);bad++}finally{f&&f.close()}}
// Chez les autres : reçoit ces morceaux du jeu, les décode et lui rend les images comme celles d'une vidéo
S.recv=()=>{lanes();let dec=null,c=-1,base=null;const q=new Map(),ws=new WebSocket('ws://127.0.0.1:__PORT__/__TOKEN__-r');ws.binaryType='arraybuffer';
 const out=f=>{const r=q.get(f.timestamp)||[0,0,1,1];for(const k of q.keys())if(k<=f.timestamp)q.delete(k);const t=f.timestamp/1000,lag=performance.timeOrigin+performance.now()-t;
  if(base===null||lag<base||lag-base>1500)base=lag;else base+=.05; // le plus court trajet récent sert de repère : les images sortent à intervalles réguliers
  const w=free.shift();if(!w){st.skip++;f.close();return}w.postMessage({f,at:t+base+50,q:r},[f])};
 ws.onmessage=e=>{const d=new DataView(e.data),key=d.getInt32(0,true)==1,k=d.getInt32(4,true),t=Math.round(d.getFloat64(8,true)*1000);if(!KINDS[k])return;
  try{if(key&&(!dec||dec.state!='configured'||k!==c)){dec=new VideoDecoder({output:out,error:x=>{st.err='decodeur '+x;dec=null}});dec.configure({codec:KINDS[k].codec,optimizeForLatency:true});c=k}
  if(!dec||dec.state!='configured')return;q.set(t,[16,20,24,28].map(i=>d.getFloat32(i,true)));dec.decode(new EncodedVideoChunk({type:key?'key':'delta',timestamp:t,data:new Uint8Array(e.data,32)}))}catch(x){st.err=String(x);dec=null}}};
setInterval(()=>{if(bad>20)return void(S.on=false); // protégée (DRM) ou liaison refusée : capture normale
 const l=[...document.querySelectorAll('video')].filter(fills),m=l.find(x=>x===v)||l[0];S.on=!!m&&!S.hold;if(!m)return;S.rect=any()?[0,0,1,1]:place(m);if(!free)lanes();if(m!==v){v=m;gen++;last=0;pt=null;pump(m,gen)}},250);
if(/(^|\.)youtube\.com$/.test(location.hostname))setInterval(()=>{for(const p of document.querySelectorAll('.html5-video-player'))try{const l=p.getAvailableQualityLevels?.()||[],o=['highres','hd2880','hd2160','hd1440','hd1080','hd720','large','medium'];
 const q=o.find((x,i)=>i>=o.indexOf('__MAX__')&&l.includes(x)),k=q+p.getVideoData?.().video_id;if(q&&p.__mmQ!==k){p.setPlaybackQualityRange(q,q);p.__mmQ=k}}catch(e){}},1500);
})()
