# vue rapprochée de l'écran d'origine, avec le contour posé
import sys,os; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from rendu import *
E=json.load(open(D+'/ecrans.json')); K=sorted(L); os.makedirs(D+'/zoom',exist_ok=True); P={}; CAM={}
for i,k in enumerate(K):
    if i%n!=part or k not in E or E[k]['mode']=='c': continue
    v=L[k]; charge(v)
    for ob in list(bpy.data.objects):
        if ob.type=='MESH' and any(x in ob.name.lower() for x in('rul','steer','wheel','volant')): bpy.data.objects.remove(ob)
    s,c=scene(); o,_=camera(v); q=[Vector(p) for p in E[k]['q']]; ce=sum(q,Vector())/4
    M=mat(o,ce); c.matrix_world=M; la=max((a-o).normalized().angle((ce-o).normalized()) for a in q); c.data.angle=min(1.3,la*2.7); s.render.resolution_x,s.render.resolution_y=640,480
    s.render.filepath=os.path.abspath(f'{D}/zoom/{i:03d}.png'); bpy.ops.render.render(write_still=True)
    t=math.tan(c.data.angle/2); CAM[i]=[[list(r) for r in M],t]; I=M.inverted(); P[i]=[((p.x/-p.z/t+1)*320,240-p.y/-p.z/t*320) for p in (I@a for a in q)]
json.dump(CAM,open(f'{D}/cam_{part}.json','w')); json.dump(P,open(f'{D}/zoom_{part}.json','w'))
