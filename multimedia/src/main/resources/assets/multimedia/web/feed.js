// Envoie au jeu les images brutes de la vidéo principale quand elle remplit la page (voir VideoFeed). Sinon, le jeu garde la capture de la page.
(()=>{if(window.__mmV||window.top!==window)return;const S=window.__mmV={hold:false,on:false,stat:{n:0,skip:0,c:0,s:0,err:''}},st=S.stat;
const src=`let ws,buf,wait,ok=new Promise(r=>{ws=new WebSocket('ws://127.0.0.1:__PORT__/__TOKEN__');ws.binaryType='arraybuffer';ws.onopen=()=>r(1);ws.onerror=()=>r(0);ws.onclose=()=>{wait&&wait();postMessage({closed:1})};ws.onmessage=()=>wait&&wait()});
onmessage=async e=>{const {f,at,q}=e.data,T=performance.now();try{if(!await ok)throw 'connexion';const n=f.allocationSize();if(!buf||buf.byteLength!=n+56)buf=new ArrayBuffer(n+56);const r=f.visibleRect;
const nv=f.format=='NV12';if(!nv&&f.format!='I420')throw 'format '+f.format;const L=await f.copyTo(new Uint8Array(buf,56)),d=new DataView(buf),cs=f.colorSpace,sd=cs.matrix=='smpte170m'||cs.matrix=='bt470bg'||!cs.matrix&&r.height<720;
[r.width,r.height,nv?0:1,L[0].stride,L[1].stride,L[1].offset,nv?0:L[2].offset,(sd?0:1)|(cs.fullRange?2:0)].forEach((v,i)=>d.setInt32(i*4,v,true));d.setFloat64(32,at,true);q.forEach((v,i)=>d.setFloat32(40+i*4,v,true));
f.close();const t1=performance.now(),done=new Promise(r=>wait=r);ws.send(buf);await done;postMessage({c:t1-T,s:performance.now()-t1})}catch(x){try{f.close()}catch(_){}postMessage({err:String(x)})}}`;
let free=null,v=null,gen=0,odd=0,last=0,gap=33,bad=0;
function lanes(){const u=URL.createObjectURL(new Blob([src],{type:'text/javascript'}));free=[];for(let i=0;i<3;i++){const w=new Worker(u);
 w.onmessage=e=>{if(e.data.closed){bad=99;return}free.push(w);if(e.data.err){st.err=e.data.err;bad++}else{bad=0;st.n++;st.c+=e.data.c;st.s+=e.data.s}};free.push(w)}}
// Place de l'image dans la page (fractions), selon object-fit
function place(m){const r=m.getBoundingClientRect(),W=innerWidth,H=innerHeight,fit=getComputedStyle(m).objectFit,a=m.videoWidth/m.videoHeight;let w=r.width,h=r.height;
 if(fit!='fill'){const k=fit=='cover'?Math.max(w/a,h):Math.min(w/a,h);w=k*a;h=k}return [(r.left+(r.width-w)/2)/W,(r.top+(r.height-h)/2)/H,w/W,h/H]}
function fills(m){if(!m.videoWidth||m.paused||m.ended||m.readyState<2||getComputedStyle(m).visibility=='hidden')return false;const p=place(m);
 return (p[2]>.97||p[3]>.97)&&Math.abs(p[0]+p[2]/2-.5)<.03&&Math.abs(p[1]+p[3]/2-.5)<.03}
function pump(m,g){m.requestVideoFrameCallback((now,meta)=>{if(g!==gen||m!==v)return;pump(m,g);const t=meta.presentationTime;if(last&&t-last<200)gap+=(t-last-gap)*.05;last=t;
 if(S.hold||!S.on)return;if(m.videoHeight>1440&&gap<24&&(odd^=1))return; // 4K à 60 images/s : une sur deux, régulière
 const w=free.shift();if(!w){st.skip++;return}try{const f=new VideoFrame(m);w.postMessage({f,at:performance.timeOrigin+meta.expectedDisplayTime,q:S.rect},[f])}catch(x){st.err=String(x);bad++;free.push(w)}})}
setInterval(()=>{if(bad>20)return void(S.on=false); // protégée (DRM) ou liaison refusée : capture normale
 const l=[...document.querySelectorAll('video')].filter(fills),m=l.find(x=>x===v)||l[0];S.on=!!m&&!S.hold;if(!m)return;S.rect=place(m);if(!free)lanes();if(m!==v){v=m;gen++;last=0;pump(m,gen)}},250);
if(/(^|\.)youtube\.com$/.test(location.hostname))setInterval(()=>{for(const p of document.querySelectorAll('.html5-video-player'))try{const l=p.getAvailableQualityLevels?.()||[],o=['highres','hd2880','hd2160','hd1440','hd1080','hd720','large','medium'];
 const q=o.find((x,i)=>i>=o.indexOf('__MAX__')&&l.includes(x)),k=q+p.getVideoData?.().video_id;if(q&&p.__mmQ!==k){p.setPlaybackQualityRange(q,q);p.__mmQ=k}}catch(e){}},1500);
})()
