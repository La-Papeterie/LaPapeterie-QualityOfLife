// YouTube Music lit souvent la version « son seul » d'un titre : dans une voiture à écran arrière, on passe à son clip officiel (voir Clip.java). Une seule tentative par morceau.
(async()=>{try{const p=document.getElementById('movie_player'),d=p&&p.getVideoData&&p.getVideoData(),v=document.querySelector('video');
if(!d||!d.video_id||!v||window.__mmC===d.video_id||document.querySelector('.ad-showing'))return;
const type=p.getPlayerResponse()?.videoDetails?.musicVideoType;if(!type)return;window.__mmC=d.video_id;if(type!=='MUSIC_VIDEO_TYPE_ATV')return;
const api=(m,b)=>fetch('/youtubei/v1/'+m+'?prettyPrint=false',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({context:ytcfg.get('INNERTUBE_CONTEXT'),...b})}).then(r=>r.json());
const net=s=>(s||'').toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g,'').replace(/[(\[].*?[)\]]/g,'').replace(/[^a-z0-9]+/g,' ').trim(),titre=net(d.title);
const s=await api('search',{query:d.title+' '+d.author.replace(/ - Topic$/,''),params:'EgWKAQIQAWoKEAkQChAFEAMQBA=='});let id='';
JSON.stringify(s,(k,x)=>{const r=x&&x.musicResponsiveListItemRenderer;if(r&&!id){const t=JSON.stringify(r),a=t.match(/"videoId":"([\w-]{11})"/),b=t.match(/"text":"((?:[^"\\]|\\.)+)"/);
 if(a&&b&&/MUSIC_VIDEO_TYPE_OMV/.test(t)){const n=net(JSON.parse('"'+b[1]+'"'));if(n&&titre&&(n.includes(titre)||titre.includes(n)))id=a[1]}}return x});
if(!id||p.getVideoData().video_id!==d.video_id)return;window.__mmC=id;p.loadVideoById({videoId:id,startSeconds:v.currentTime>8?v.currentTime:0})}catch(e){}})();
