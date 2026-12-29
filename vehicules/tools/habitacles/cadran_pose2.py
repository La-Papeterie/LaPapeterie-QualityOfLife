# cadran_notes.txt (rectangle en pixels sur la vue brute) -> cadran_main_<part>.json
import sys,os,glob; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from rendu import *
from mathutils import geometry
import numpy as np
V=set(json.load(open(D+'/voitures.json'))); K=sorted(L); CAM={}; R={}
for f in glob.glob(D+'/cadcam_brut_*.json'): CAM.update({int(a):b for a,b in json.load(open(f)).items()})
for li,l in enumerate(open(D+'/cadran_notes2.txt')):
    a=l.split(); 
    if li%n!=part or not a: continue
    i=int(a[0]); P=a[1]=='P'; x0,y0,x1,y1=map(float,a[2:5]+['0'] if P else a[1:5]); k=K[i]; v=L[k]; charge(v)
    for o in list(bpy.data.objects):
        if o.type=='MESH' and any(x in o.name.lower() for x in('rul','steer','wheel','volant')): bpy.data.objects.remove(o)
    s,c=scene(); M,t=CAM[i]; M=Matrix(M); o=M.to_translation(); bpy.context.view_layer.update(); dg=bpy.context.evaluated_depsgraph_get()
    di=lambda x,y:(M.to_3x3()@Vector(((x/320-1)*t,(1-y/240)*t*.75,-1))).normalized()
    if P:
        h,p,*_=s.ray_cast(dg,o,di(x0,y0)); d_=(p-o).normalized(); nn=Vector((0,-d_.y,-d_.z)).normalized(); O=p-d_*.035; r=Vector((0,1,0)).cross(nn).normalized(); u=nn.cross(r).normalized(); g=x1/2; hh=x1/7.2
        q=[O-r*g+u*hh,O+r*g+u*hh,O+r*g-u*hh,O-r*g-u*hh]; print('POSE',i,k,[round(z,2) for z in nn],round((p-o).length,2))
        for z in v['vehicules']:
            if z in V: R[z]=dict(q=[[round(a,4) for a in p] for p in q],l=x1,h=round(2*hh,3),pose=True)
        continue
    pts=[]
    for a_ in range(15):
        for b in range(9):
            h,p,*_=s.ray_cast(dg,o,di(x0+(x1-x0)*(.04+.92*a_/14),y0+(y1-y0)*(.05+.9*b/8)))
            if h: pts.append(np.array(p))
    A=np.array(pts); rg=np.random.default_rng(1); best=(-1,)
    for _ in range(600):
        x=A[rg.choice(len(A),3,False)]; w=np.cross(x[1]-x[0],x[2]-x[0]); q=np.linalg.norm(w)
        if q<1e-5: continue
        w/=q
        if abs(w[2])<.45 or abs(w[0])>.35: continue
        e=np.abs((A-x[0])@w); sc=(e<.006).sum()-20*e.clip(0,.05).sum()/len(A)*10
        if sc>best[0]: best=(sc,w,x[0])
    if len(best)<2: print('PLAN?',i,k); continue
    _,w,p0=best; I=A[np.abs((A-p0)@w)<.01]; m=I.mean(0)
    if len(I)>8: w2=np.linalg.svd(I-m)[2][2]; w=w2 if abs(w2@w)>.97 else w
    nn=Vector(w); m=Vector(m); nn=nn if nn.dot(m-o)<0 else -nn; dev=(A-np.array(m))@np.array(nn); eps=max([0]+[x for x in dev if x<.012])+.003
    r=Vector((0,1,0)).cross(nn).normalized(); u=nn.cross(r).normalized(); O=m+nn*eps
    C=[geometry.intersect_line_plane(o,o+di(x,y),O,nn)-O for x,y in((x0,y0),(x1,y0),(x1,y1),(x0,y1))]
    X=[p.dot(r) for p in C]; Y=[p.dot(u) for p in C]; g,d,b,h=(X[0]+X[3])/2,(X[1]+X[2])/2,(Y[2]+Y[3])/2,(Y[0]+Y[1])/2
    q=[O+r*g+u*h,O+r*d+u*h,O+r*d+u*b,O+r*g+u*b]
    print('OK',i,k,round(d-g,3),round(h-b,3),f'{len(I)}/{len(A)}',[round(z,2) for z in nn],'<<<' if not(.2<d-g<.6 and .08<h-b<.25) or len(I)<len(A)*.5 else '')
    for z in v['vehicules']:
        if z in V: R[z]=dict(q=[[round(a,4) for a in p] for p in q],l=round(d-g,3),h=round(h-b,3))
json.dump(R,open(f'{D}/cadran_mainb_{part}.json','w'))
