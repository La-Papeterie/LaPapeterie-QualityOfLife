# blender -b -P rendu.py -- dossier part nparts [mode] ; mode=vue : vue du conducteur ; mode=pose : avec les écrans de ecrans.json
import bpy,json,sys,os,math,mathutils,time
from mathutils import Vector,Matrix
A=sys.argv[sys.argv.index('--')+1:]; D=A[0]; part,n=int(A[1]),int(A[2]); mode=A[3] if len(A)>3 else 'vue'; filtre=A[4].split(',') if len(A)>4 else None
L=json.load(open(D+'/vehicules.json')); E=json.load(open(D+'/ecrans.json')) if mode=='pose' else {}
W,H=(560,420); FOV=math.radians(82)
OEIL=.917
def cache(n):
    l=n.lower(); return l[0] in '&*#' or any(k in l for k in('window','glass','vitre','windshield','stekl','windscreen'))
def volant(n):
    l=n.lower(); return any(k in l for k in('rul','steer','wheel','volant','handle','door','seat')) 
def camera(v):
    s=Vector(v['siege']); o=s+Vector((0,v.get('oeil',OEIL),0)); c=Vector((s.x*.18,o.y-.34,o.z+.8))
    return o,c
def mat(o,c):
    f=(c-o).normalized(); r=f.cross(Vector((0,1,0))).normalized(); u=r.cross(f); m=Matrix((r,u,-f)).transposed().to_4x4(); m.translation=o; return m
def charge(v):
    bpy.ops.wm.read_factory_settings(use_empty=True)
    bpy.ops.wm.obj_import(filepath=os.path.join(D,'pack',v['obj']),forward_axis='Y',up_axis='Z',use_split_objects=True,import_vertex_groups=False)
    im=bpy.data.images.load(os.path.abspath(os.path.join(D,'pack',v['tex']))); m=bpy.data.materials.new('m'); m.use_nodes=True
    t=m.node_tree.nodes.new('ShaderNodeTexImage'); t.image=im; t.interpolation='Closest'; m.node_tree.nodes.active=t
    for o in list(bpy.data.objects):
        if o.type!='MESH': continue
        o.data.materials.clear(); o.data.materials.append(m)
        if cache(o.name): bpy.data.objects.remove(o)
def scene():
    s=bpy.context.scene; c=bpy.data.objects.new('cam',bpy.data.cameras.new('cam')); s.collection.objects.link(c); s.camera=c
    c.data.angle=FOV; c.data.clip_start=.02; r=s.render; r.engine='BLENDER_WORKBENCH'; r.resolution_x,r.resolution_y=W,H; r.image_settings.file_format='PNG'
    d=s.display.shading; d.light='STUDIO'; d.color_type='TEXTURE'; d.show_cavity=False; s.display.render_aa='FXAA'; s.view_settings.view_transform='Standard'
    return s,c
def quad(e,nom,col):
    P=[Vector(p) for p in e]; me=bpy.data.meshes.new(nom); me.from_pydata(P,[],[(0,1,2,3)]); o=bpy.data.objects.new(nom,me); bpy.context.scene.collection.objects.link(o)
    m=bpy.data.materials.new(nom); m.use_nodes=True; im=bpy.data.images.new(nom,8,8); im.pixels=[x for i in range(64) for x in ((1,0,1,1) if i%8<4 and i>=32 else (0,1,1,1) if i>=32 else (1,1,0,1) if i%8<4 else (0,1,0,1))]
    t=m.node_tree.nodes.new('ShaderNodeTexImage'); t.image=im; t.interpolation='Closest'; m.node_tree.nodes.active=t; me.materials.append(m)
    uv=me.uv_layers.new()
    for i,c in enumerate(((0,1),(1,1),(1,0),(0,0))): uv.data[i].uv=c
if __name__=='__main__':
    os.makedirs(D+'/'+mode,exist_ok=True); K=sorted(L)
    for i,k in enumerate(K):
        if i%n!=part or filtre and k not in filtre and str(i) not in filtre: continue
        v=L[k]
        if mode=='vue' and os.path.exists(f'{D}/{mode}/{i:03d}.png') and not filtre: continue
        try:
            charge(v); s,c=scene(); o,t=camera(v); c.matrix_world=mat(o,t)
            if mode=='pose' and E.get(k): quad(E[k]['q'],'ecran',0)
            s.render.filepath=os.path.abspath(f'{D}/{mode}/{i:03d}.png'); bpy.ops.render.render(write_still=True)
        except Exception as x: print('RATE',i,k,x)
