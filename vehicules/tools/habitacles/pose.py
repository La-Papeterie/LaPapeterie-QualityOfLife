# blender -b -P pose.py -- dossier part nparts : notes.txt -> ecrans_<part>.json (4 coins haut-gauche, haut-droit, bas-droit, bas-gauche, repère du véhicule)
import sys,os; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from rendu import *
from mathutils import geometry
import numpy as np
K=sorted(L); N={}; S=0
for l in open(D+'/notes.txt'):
    a=l.split('#')[0].split()
    if not a: continue
    if a[0]=='S': S=int(a[1]); continue
    i=int(a[0]); q=i-S; ox,oy=q%3*560,q//3*436+16; f=[float(x) for x in a[2:]]
    nb={'g':2,'p':8,'a':2,'c':2}[a[1]]; P=[((f[j]-ox)/W,(f[j+1]-oy)/H) for j in range(0,nb,2)]
    if any(not(0<=x<=1 and 0<=y<=1) for x,y in P): print('HORS CASE',l)
    N[i]=(a[1],P,f[nb:])
import glob
CAM={}; ZO={}
for f in glob.glob(D+'/fige_*.json'): CAM.update({int(a):b for a,b in json.load(open(f)).items()})
ids=sorted(CAM)
if os.path.exists(D+'/notes_zoom.txt') and CAM:
    for l in open(D+'/notes_zoom.txt'):
        a=l.split(); i=int(a[0]); f=[float(x) for x in a[1:]]; j=ids.index(i)%20; ox,oy=j%5*480,j//5*374+14
        ZO[i]=[((f[2*e]-ox)/480,(f[2*e+1]-oy)/360) for e in range(4)]
        if any(not(-.02<=x<=1.02 and -.02<=y<=1.02) for x,y in ZO[i]): print('HORS ZOOM',l)
R={}
def repere(c,n,h):
    # droite, haut pour une face de normale n (vers le conducteur), h = haut souhaité
    n=n.normalized(); r=h.cross(n).normalized(); u=n.cross(r).normalized(); return r,u,n
for i in sorted(N):
    if i%n!=part: continue
    k=K[i]; v=L[k]; t,P,ex=N[i]
    if i in ZO: t,P="p",ZO[i]
    try:
        charge(v)
        for o in list(bpy.data.objects):
            if o.type=='MESH' and volant(o.name) and not (t=='g'): bpy.data.objects.remove(o)
        s,c=scene(); o,ct=camera(v); M=mat(o,ct); c.matrix_world=M; bpy.context.view_layer.update(); dg=bpy.context.evaluated_depsgraph_get()
        tx=math.tan(FOV/2); ty=tx*H/W
        def rayon(p):
            if t=='p' and i in ZO: MZ,tz=CAM[i]; d=(Matrix(MZ).to_3x3()@Vector(((2*p[0]-1)*tz,(1-2*p[1])*tz*.75,-1))).normalized(); h,loc,no,fi,ob,_=s.ray_cast(dg,o,d); return (loc,no if no.dot(d)<0 else -no,fi,ob,d) if h else (None,None,None,None,d)
            d=(M.to_3x3()@Vector(((2*p[0]-1)*tx,(1-2*p[1])*ty,-1))).normalized(); h,loc,no,fi,ob,_=s.ray_cast(dg,o,d); return (loc,no if no.dot(d)<0 else -no,fi,ob,d) if h else (None,None,None,None,d)
        Y=Vector((0,1,0)); info=dict(mode=t)
        if t=='a':
            loc,no,fi,ob,d=rayon(P[0]); 
            if loc is None: print('RIEN',i,k); continue
            la=ex[0] if ex else .30; ha=la*.6; av=ex[1] if len(ex)>1 else 0; 
            vise=Vector((o.x*.55,loc.y+ha*.5+.12,o.z)); base=loc+Vector((0,.018,-av)); cen=base+Vector((0,ha/2,0)); r,u,nn=repere(cen,vise-cen,Y)
            q=[cen-r*la/2+u*ha/2,cen+r*la/2+u*ha/2,cen+r*la/2-u*ha/2,cen-r*la/2-u*ha/2]; info['pied']=[round(x,4) for x in loc]
        elif t=='c':
            # tablette plaquée sur le milieu de la planche de bord, tournée à demi vers le conducteur, avancée juste ce qu'il faut pour ne rien traverser
            loc,no,fi,ob,d=rayon(P[0])
            if loc is None: print('RIEN',i,k); continue
            la=ex[0] if ex else .27; ha=la*.6; vise=Vector((o.x*.6,o.y-.05,o.z)); q=None
            for av in [x/200 for x in range(4,70)]:
                cen=loc-d*(av+(.008 if av>.02 else 0)); r,u,nn=repere(cen,vise-cen,Y); m=.012
                c4=[cen-r*(la/2+m)+u*(ha/2+m),cen+r*(la/2+m)+u*(ha/2+m),cen+r*(la/2+m)-u*(ha/2+m),cen-r*(la/2+m)-u*(ha/2+m)]
                ok=True
                for e in range(15):
                    for f in range(10):
                        x=c4[0].lerp(c4[1],e/14).lerp(c4[3].lerp(c4[2],e/14),f/9); dd=x-o; h,*_=s.ray_cast(dg,o,dd.normalized(),distance=dd.length)
                        if h: ok=False;break
                    if not ok: break
                if ok: cen=cen-d*.01; q=[cen-r*la/2+u*ha/2,cen+r*la/2+u*ha/2,cen+r*la/2-u*ha/2,cen-r*la/2-u*ha/2]; break
            if q is None: print('BLOQUE',i,k); continue
            info['av']=av
        elif t=='p':
            # plan porté par l'intérieur de l'écran (les bords peuvent tomber à côté), avancé devant tout ce qui dépasse
            pts=[]
            for iu in range(9):
                for iv in range(7):
                    a,b=.06+.88*iu/8,.08+.84*iv/6; p=[(P[0][e]*(1-a)+P[1][e]*a)*(1-b)+(P[3][e]*(1-a)+P[2][e]*a)*b for e in(0,1)]; h=rayon(p)
                    if h[0] is not None: pts.append(np.array(h[0]))
            A=np.array(pts); rg=np.random.default_rng(1); best=(-1,)
            for _ in range(400):
                x=A[rg.choice(len(A),3,False)]; w=np.cross(x[1]-x[0],x[2]-x[0]); l=np.linalg.norm(w)
                if l<1e-4: continue
                w/=l; e=np.abs((A-x[0])@w); c_=(e<.006).sum()-e.clip(0,.05).sum()
                if c_>best[0]: best=(c_,w,x[0])
            _,w,x0=best; I=A[np.abs((A-x0)@w)<.012]; m=I.mean(0)
            if len(I)>5: w=np.linalg.svd(I-m)[2][2]
            nn=Vector(w); m=Vector(m); nn=nn if nn.dot(m-o)<0 else -nn
            dev=(A-np.array(m))@np.array(nn); eps=max([0]+[x for x in dev if x<.05]); q=[]
            for p in P: h=rayon(p); q.append(geometry.intersect_line_plane(o,o+h[4],m+nn*(eps+.006),nn))
            info['dedans']=f'{len(I)}/{len(A)}'
        else:
            loc,no,fi,ob,d=rayon(P[0])
            if loc is None: print('RIEN',i,k); continue
            me=ob.data; vs=[tuple(round(x,4) for x in w.co) for w in me.vertices]; so={}
            for p in me.polygons:
                for w in p.vertices: so.setdefault(vs[w],[]).append(p.index)
            sg=1 if me.polygons[fi].normal.dot(no)>0 else -1; vu={fi}; pile=[fi]
            while pile:
                f=pile.pop()
                for w in me.polygons[f].vertices:
                    for g in so[vs[w]]:
                        if g in vu: continue
                        pg=me.polygons[g]
                        if (pg.normal*sg).dot(no)>.985 and len(set(vs[x] for x in pg.vertices)&set(vs[x] for x in me.polygons[f].vertices))>=2: vu.add(g); pile.append(g)
            pts=[Vector(vs[w]) for f in vu for w in me.polygons[f].vertices]
            h=Y-no*Y.dot(no); 
            if h.length<.15: h=Vector((0,0,1))-no*no.z
            # rectangle d'aire minimale, haut le plus proche de la verticale
            r,u,nn=repere(loc,no,h); XY=[((p-loc).dot(r),(p-loc).dot(u)) for p in pts]; best=None
            for a in range(-45,45):
                ca,sa=math.cos(math.radians(a)),math.sin(math.radians(a)); X=[x*ca+y*sa for x,y in XY]; Z=[-x*sa+y*ca for x,y in XY]; ar=(max(X)-min(X))*(max(Z)-min(Z))*(1+abs(a)*.0004)
                if best is None or ar<best[0]-1e-9: best=(ar,a,min(X),max(X),min(Z),max(Z))
            _,a,x0,x1,y0,y1=best; ca,sa=math.cos(math.radians(a)),math.sin(math.radians(a)); r2=r*ca+u*sa; u2=u*ca-r*sa
            z=ex[0] if ex else 1; cx,cy=(x0+x1)/2,(y0+y1)/2; w2,h2=(x1-x0)/2*z,(y1-y0)/2*z; C=loc+r2*cx+u2*cy+nn*(.004+max(0,max((p-loc).dot(nn) for p in pts)))
            if len(ex)>1: hh=w2/ex[1]; C=C+u2*(h2-hh)*.94; h2=hh; w2*=.96; h2*=.96
            q=[C-r2*w2+u2*h2,C+r2*w2+u2*h2,C+r2*w2-u2*h2,C-r2*w2-u2*h2]; info['faces']=len(vu)
        lar=(q[1]-q[0]).length; hau=(q[3]-q[0]).length; info.update(q=[[round(x,4) for x in p] for p in q],l=round(lar,3),h=round(hau,3)); R[k]=info
        print('OK',i,k.split(':')[1],t,info['l'],info['h'],info.get('faces',info.get('av',info.get('dedans',''))), '<<<' if not(.1<lar<.7 and .06<hau<.5 and .75<lar/hau<3.2) else '')
    except Exception as x:
        import traceback; traceback.print_exc(); print('RATE',i,k,x)
json.dump(R,open(f'{D}/ecrans_{part}.json','w'))
