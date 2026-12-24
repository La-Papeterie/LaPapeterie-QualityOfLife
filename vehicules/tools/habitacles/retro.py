# blender -b -P retro.py -- dossier part nparts : trouve les glaces de rétroviseur -> retros_<part>.json, et rend une vue de contrôle par véhicule
import sys,os; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from rendu import *
import numpy as np
K=sorted(L); R={}
os.makedirs(D+'/retro',exist_ok=True)
def plaques(v):
    im=bpy.data.images[0]; w,h=im.size; px=np.empty(w*h*4,dtype=np.float32); im.pixels.foreach_get(px); px=px.reshape(h,w,4); out=[]
    for ob in bpy.data.objects:
        if ob.type!='MESH' or ob.name[0]=='$' and 'door' not in ob.name.lower() and 'zerk' not in ob.name.lower() and 'mirror' not in ob.name.lower(): continue
        me=ob.data; n=len(me.polygons)
        if not n: continue
        co=np.empty(len(me.vertices)*3); me.vertices.foreach_get('co',co); co=co.reshape(-1,3); no=np.empty(n*3); me.polygons.foreach_get('normal',no); no=no.reshape(-1,3); ar=np.empty(n); me.polygons.foreach_get('area',ar)
        uv=me.uv_layers.active.data if me.uv_layers.active else None
        ok=np.where(no[:,2]<-.5)[0]; cle=np.round(co,3); ed={}
        sel=set(ok.tolist())
        for f in ok:
            vs=list(me.polygons[f].vertices)
            for a,b in zip(vs,vs[1:]+vs[:1]): ed.setdefault(frozenset((tuple(cle[a]),tuple(cle[b]))),[]).append(f)
        vois={f:set() for f in sel}
        for l in ed.values():
            for a in l:
                for b in l:
                    if a!=b: vois[a].add(b)
        vu=set()
        for f in sel:
            if f in vu: continue
            g=[f]; vu.add(f); i=0
            while i<len(g):
                for b in vois[g[i]]:
                    if b not in vu and no[b].dot(no[f])>.975: vu.add(b); g.append(b)
                i+=1
            A=ar[g].sum()
            if not .004<A<.16: continue
            pts=np.array([co[x] for q in g for x in me.polygons[q].vertices]); c=(pts.max(0)+pts.min(0))/2
            col=[]
            if uv:
                for q in g:
                    lo=me.polygons[q].loop_indices; u=np.mean([uv[x].uv for x in lo],axis=0); us=[u]+[u*.5+np.array(uv[x].uv)*.5 for x in lo]
                    for z in us: col.append(px[int(z[1]%1*h)%h,int(z[0]%1*w)%w,:3])
            col=np.array(col) if col else np.zeros((1,3))
            out.append(dict(o=ob.name,n=(no[g]*ar[g][:,None]).sum(0)/A,a=A,c=c,pts=pts,lum=float(col.mean()),var=float(col.std(0).mean()+col.mean(0).std())))
    return out
def rect(p):
    n=Vector(p['n']).normalized(); u=Vector((0,1,0))-n*n.y; u.normalize(); r=u.cross(n); c=Vector(p['c'])
    X=[(Vector(q)-c).dot(r) for q in p['pts']]; Z=[(Vector(q)-c).dot(u) for q in p['pts']]; e=.003+max(0,max((Vector(q)-c).dot(n) for q in p['pts']))
    H=[]
    for t in range(2):
        for a in sorted(set((round(x,4),round(z,4)) for x,z in zip(X,Z)),reverse=t==1):
            while len(H)>=(2 if t==0 else m0) and (H[-1][0]-H[-2][0])*(a[1]-H[-2][1])-(H[-1][1]-H[-2][1])*(a[0]-H[-2][0])<=1e-9: H.pop()
            H.append(a)
        H.pop(); m0=len(H)+2
    p['forme']=H; p['rep']=[list(c+n*e),list(r),list(u)]
    P=lambda x,z:[round(t,4) for t in c+r*x+u*z+n*e]
    return [P(min(X),max(Z)),P(max(X),max(Z)),P(max(X),min(Z)),P(min(X),min(Z))],max(X)-min(X),max(Z)-min(Z)
for i,k in enumerate(K):
    if i%n!=part or filtre and str(i) not in filtre: continue
    v=L[k]
    try:
        charge(v); s,c=scene(); o,_=camera(v); C=plaques(v); res={}
        demi=max(abs(x) for ob in bpy.data.objects if ob.type=='MESH' for x in (min(q.co.x for q in ob.data.vertices),max(q.co.x for q in ob.data.vertices)))
        def note(p,zone,vm=.12):
            q,la,ha=rect(p); rem=p['a']/(la*ha+1e-9); asp=la/(ha+1e-9)
            if rem<.55 or la<.06 or ha<.04 or zone!='c' and (not .38<asp<3.4 or max(abs(q[0]) for q in p['pts'])<demi*(.9 if vm<.2 else .78) or p['c'][2]-o.z<(.12 if vm<.2 else .03) or p['var']>vm) or zone=='c' and asp>7: return -1
            s=p['lum']*1.2-p['var']*3+rem
            if zone=='c': s+=min(p['a'],.05)*10+(1 if 1.6<asp<6 else -1)-abs(p['c'][0])*2
            else: s+=min(p['a'],.08)*8+abs(p['c'][0])/demi*3-(1 if asp>3.2 else 0)
            return s
        Z={'c':lambda p:abs(p['c'][0])<.28 and p['c'][1]>o.y-.3 and .15<p['c'][2]-o.z<1.3,
           'g':lambda p:p['c'][0]>demi*.72 and o.y-.75<p['c'][1]<o.y+.7 and -.2<p['c'][2]-o.z<1.8,
           'd':lambda p:p['c'][0]<-demi*.72 and o.y-.75<p['c'][1]<o.y+.7 and -.2<p['c'][2]-o.z<1.8}
        for z,f in Z.items():
            if i in (15,16,26,151,234) and z!='c': continue
            if z=='c' and (k.startswith('new_cars') or i in (2,13,14,20,21,22,26,29,51,129,209,211,212,213,214)): continue
            l=[(note(p,z),j,p) for j,p in enumerate(C) if f(p)]; l=[x for x in l if x[0]>0]
            if not l and z!='c' and filtre: print('CAND',i,z,round(demi,2),[(round(p['a'],3),[round(float(t),2) for t in p['c']-np.array(o)],round(max(abs(q[0]) for q in p['pts']),2),round(p['lum'],2),round(p['var'],2),[round(t,2) for t in rect(p)[1:]]) for p in C if f(p) and p['a']>.015][:6])
            if not l and z!='c': l=[(note(p,z,.6),j,p) for j,p in enumerate(C) if f(p)]; l=[x for x in l if x[0]>0]
            if l:
                m=max(l,key=lambda x:x[:2]); q,la,ha=rect(m[2]); res[z]=dict(q=q,l=round(la,3),h=round(ha,3),note=round(m[0],2),lum=round(m[2]['lum'],2),var=round(m[2]['var'],3),o=m[2]['o'],forme=m[2]['forme'],rep=[[round(t,4) for t in x] for x in m[2]['rep']])
        R[k]=res
        def pan(r,nom):
            C,rr,uu=[Vector(x) for x in r['rep']]; me=bpy.data.meshes.new(nom); me.from_pydata([C+rr*x+uu*y for x,y in r['forme']],[],[tuple(range(len(r['forme'])))]); ob=bpy.data.objects.new(nom,me); s.collection.objects.link(ob)
            m=bpy.data.materials.new(nom); m.use_nodes=True; im=bpy.data.images.new(nom,1,1); im.pixels=(1,0,1,1); t=m.node_tree.nodes.new('ShaderNodeTexImage'); t.image=im; m.node_tree.nodes.active=t; me.materials.append(m); me.uv_layers.new()
        for z in res: pan(res[z],'r'+z)
        c.data.angle=math.radians(46)
        for z in 'gcd':
            f=os.path.abspath(f'{D}/retro/{i:03d}{z}.png')
            if os.path.exists(f): os.remove(f)
            if z not in res: continue
            C,rr,uu=[Vector(x) for x in res[z]['rep']]; nn=rr.cross(uu); oe=o if z=='c' else C+nn*.32+Vector((0,.03,0))
            c.data.angle=math.radians(46 if z=='c' else 80); c.matrix_world=mat(oe,C); s.render.resolution_x,s.render.resolution_y=280,210; s.render.filepath=f; bpy.ops.render.render(write_still=True)
    except Exception as x:
        import traceback; traceback.print_exc(); print('RATE',i,k,x)
json.dump(R,open(f'{D}/retros_{part}.json','w'))
