# blender -b -P cadran_vue.py -- dossier part n mode ; brut = vue sans volant pour relever, pose = avec les compteurs posés
import sys,os; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from rendu import *
V=set(json.load(open(D+'/voitures.json'))); A=json.load(open(D+'/cadran_auto.json')); M_=json.load(open(D+'/cadran_main.json')) if os.path.exists(D+'/cadran_main.json') else {}
Q={**A,**M_}; os.makedirs(D+'/cad_'+mode,exist_ok=True); CAM={}
for i,k in enumerate(sorted(L)):
    v=L[k]; c0=[x for x in v['vehicules'] if x in V]
    if i%n!=part or not c0 or (mode=='brut' and c0[0] in A and not filtre) or (len(sys.argv)>sys.argv.index('--')+5 and str(i) not in filtre): continue
    if mode=='pose' and c0[0] not in Q: continue
    try:
        charge(v)
        if mode=='brut':
            for o in list(bpy.data.objects):
                if o.type=='MESH' and any(x in o.name.lower() for x in('rul','steer','wheel','volant')): bpy.data.objects.remove(o)
        s,c=scene()
        if i in (234,237): v['oeil']=.74
        o,_=camera(v); cible=Vector((v['siege'][0],o.y-.33,o.z+.75))
        if mode=='pose':
            q=[Vector(p) for p in Q[c0[0]]['q']]; cible=sum(q,Vector())/4
            r=(q[1]-q[0]); u=(q[0]-q[3]); w,h=r.length,u.length; r/=w; u/=h; nn=r.cross(u); ce=cible
            def rect(w,h,z,im,col=None):
                P=[ce-r*w/2+u*h/2+nn*z,ce+r*w/2+u*h/2+nn*z,ce+r*w/2-u*h/2+nn*z,ce-r*w/2-u*h/2+nn*z]; me=bpy.data.meshes.new('q'); me.from_pydata(P,[],[(0,1,2,3)]); ob=bpy.data.objects.new('q',me); bpy.context.scene.collection.objects.link(ob)
                m=bpy.data.materials.new('q'); m.use_nodes=True; t=m.node_tree.nodes.new('ShaderNodeTexImage'); t.image=im; m.node_tree.nodes.active=t; me.materials.append(m); uv=me.uv_layers.new()
                for a,b in enumerate(((0,1),(1,1),(1,0),(0,0))): uv.data[a].uv=b
            noir=bpy.data.images.new('n',4,4); noir.pixels=[.01,.01,.012,1]*16; rect(w,h,0,noir)
            l=min(w,h*3.6); rect(l,l/3.6,.002,bpy.data.images.load(os.path.abspath(D+'/defaut.png')))
        Mc=mat(o,cible); c.matrix_world=Mc; c.data.angle=math.radians(46 if mode=='pose' else 44); s.render.resolution_x,s.render.resolution_y=(400,300) if mode=='pose' else (640,480)
        CAM[i]=[[list(x) for x in Mc],math.tan(c.data.angle/2)]
        s.render.filepath=os.path.abspath(f'{D}/cad_{mode}/{i:03d}.png'); bpy.ops.render.render(write_still=True)
    except Exception as x: print('RATE',i,k,x)
json.dump(CAM,open(f'{D}/cadcam_{mode}_{part}.json','w'))
