import sys,json,os
from PIL import Image,ImageDraw
mode,deb,nb,col=sys.argv[1],int(sys.argv[2]),int(sys.argv[3]),int(sys.argv[4]); K=sorted(json.load(open('vehicules.json')))
ids=[int(x) for x in sys.argv[5].split(',')] if len(sys.argv)>5 else range(deb,min(deb+nb,len(K)))
W,H=560,420; lig=(len(ids)+col-1)//col; S=Image.new('RGB',(col*W,lig*(H+16)),'black'); d=ImageDraw.Draw(S)
for j,i in enumerate(ids):
    p=f'{mode}/{i:03d}.png'; x,y=j%col*W,j//col*(H+16); d.text((x+4,y+2),f'{i} {K[i]}','white')
    if not os.path.exists(p): continue
    m=Image.open(p).convert('RGBA'); f=Image.new('RGBA',m.size,(90,130,190,255)); f.alpha_composite(m); q=ImageDraw.Draw(f)
    if mode=='vue':
        for t in range(10,100,10):
            c=(255,0,0,255) if t==50 else (0,255,0,255)
            q.line((t*W//100,0,t*W//100,6),c); q.line((0,t*H//100,6,t*H//100),c); q.line((t*W//100,H-7,t*W//100,H),c); q.line((W-7,t*H//100,W,t*H//100),c)
            for u in range(10,100,10): q.point((t*W//100,u*H//100),(0,255,0,255)); q.point((t*W//100+1,u*H//100),(0,255,0,255)); q.point((t*W//100,u*H//100+1),(255,0,255,255))
    S.paste(f.convert('RGB').point(lambda a:int(255*(a/255)**.62)),(x,y+16))
S.save(f'pl_{mode}_{ids[0]:03d}.png')
