# voitures sans rétroviseur intérieur : où l'accrocher, au milieu, en haut du pare-brise -> milieu.json et vues de contrôle
import sys,os; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from rendu import *
R=json.load(open(D+'/retros.json')); K=sorted(L); X={}; os.makedirs(D+'/milieu',exist_ok=True)
sauf=(26,27,208,215,218,239,51,161,36)
for i,k in enumerate(K):
    if i%n!=part or 'c' in R[k] or i in sauf or '/bus' in k or 'buses' in k or 'truck' in k: continue
    v=L[k]; charge(v); s,c=scene(); o,_=camera(v); bpy.context.view_layer.update(); dg=bpy.context.evaluated_depsgraph_get(); best=None; y0=o.y-.05
    for t in range(16,110,2):
        z=o.z+t/100; p=Vector((0,y0,z)); h,loc,*_=s.ray_cast(dg,p,Vector((0,1,0)),distance=1.2); f,av,*_=s.ray_cast(dg,p,Vector((0,0,1)),distance=.12)
        if f: break
        if h and loc.y-y0>.1: best=(z,loc.y)
    if best is None: print('SANS',i,k); continue
    z,y=best; ce=Vector((0,y-.085,z-.02)); la,ha=.23,.062
    # il ne doit rien traverser, ni dépasser devant la route plus que nécessaire
    nn=(Vector((o.x*.5,o.y,o.z))-ce).normalized(); r=Vector((0,1,0)).cross(nn).normalized(); u=nn.cross(r)
    b=.012; F=[(-la/2+b,-ha/2),(la/2-b,-ha/2),(la/2,-ha/2+b),(la/2,ha/2-b),(la/2-b,ha/2),(-la/2+b,ha/2),(-la/2,ha/2-b),(-la/2,-ha/2+b)]
    X[k]=dict(rep=[[round(q,4) for q in x] for x in (ce,r,u)],forme=F,toit=round(y,4)); 
    me=bpy.data.meshes.new('m'); me.from_pydata([ce+r*x+u*w for x,w in F],[],[tuple(range(8))]); ob=bpy.data.objects.new('m',me); s.collection.objects.link(ob)
    m=bpy.data.materials.new('m'); m.use_nodes=True; im=bpy.data.images.new('m',1,1); im.pixels=(1,0,1,1); t=m.node_tree.nodes.new('ShaderNodeTexImage'); t.image=im; m.node_tree.nodes.active=t; me.materials.append(m); me.uv_layers.new()
    c.matrix_world=mat(o,Vector((o.x*.35,o.y-.02,o.z+.8))); c.data.angle=math.radians(82); s.render.resolution_x,s.render.resolution_y=420,300; s.render.filepath=os.path.abspath(f'{D}/milieu/{i:03d}.png'); bpy.ops.render.render(write_still=True); print('OK',i,k,round(y-o.y,2),round(z-o.z,2))
json.dump(X,open(f'{D}/milieu_{part}.json','w'))
