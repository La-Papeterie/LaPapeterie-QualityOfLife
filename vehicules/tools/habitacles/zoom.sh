B="/c/Program Files/Blender Foundation/Blender 5.3/blender.exe"; for p in 0 1 2; do "$B" -b -P zoom.py -- . $p 3 > z$p.log 2>&1 & done; wait; grep -h Traceback -A6 z?.log
python - <<'P'
import json,glob
from PIL import Image,ImageDraw
P={}
for f in glob.glob('zoom_[0-9].json'): P.update({int(a):b for a,b in json.load(open(f)).items()})
K=sorted(json.load(open('vehicules.json'))); ids=sorted(P); print(len(ids))
for n in range(0,len(ids),20):
    S=Image.new('RGB',(5*480,4*374)); d=ImageDraw.Draw(S)
    for j,i in enumerate(ids[n:n+20]):
        m=Image.open(f'zoom/{i:03d}.png').convert('RGB').point(lambda q:int(255*(q/255)**.5)); e=ImageDraw.Draw(m); q=[tuple(x) for x in P[i]]; e.line(q+[q[0]],(255,0,255),2)
        for t in range(0,640,64): e.line((t,0,t,8),(0,255,0)); 
        for t in range(0,480,48): e.line((0,t,8,t),(0,255,0))
        x,y=j%5*480,j//5*374; S.paste(m.resize((480,360)),(x,y+14)); d.text((x+2,y+1),f'{i} {K[i]}','white')
    S.save(f'zz_{n:03d}.png')
P
