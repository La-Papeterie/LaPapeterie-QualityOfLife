# instruments des packs -> cadran_auto.json : rectangle du bloc de compteurs (repère du véhicule), pour les voitures seulement
import zipfile,json,re,sys,math
src=open('extrait.py',encoding='utf8').read(); exec(src[src.index('def lit'):src.index('for j in jars')])
z=zipfile.ZipFile(sys.argv[1]); N=z.namelist(); I={}
for x in N:
    m=re.match(r'assets/([^/]+)/jsondefs/instruments/(.*)\.json$',x)
    if m:
        try:d=lit(z.read(x).decode('utf-8-sig','replace'))
        except Exception as e: print('INSTR',x,e); continue
        r=0; rx=ry=0
        for c in d.get('components',[]):
            if c.get('textObject'): continue
            s=c.get('scale',1) or 1; rx=max(rx,abs(c.get('xCenter',0))+c.get('textureWidth',0)*s/2); ry=max(ry,abs(c.get('yCenter',0))+c.get('textureHeight',0)*s/2)
        I[m[1]+':'+m[2].split('/')[-1]]=(rx,ry)
def voiture(p,n):
    n=n.lower(); p=p.lower()
    if any(k in p for k in('boat','motorcycle','trailer','engins','bus','transit','truck','others')): return False
    return not re.match('velo|moto|scooter|kawasaki|atv|semi_',n)
def rot(r):
    a,b,c=[math.radians(t) for t in (r or (0,0,0))]; sx,cx,sy,cy,sz,cz=math.sin(a),math.cos(a),math.sin(b),math.cos(b),math.sin(c),math.cos(c)
    return [[sx*sy*sz+cy*cz,sx*sy*cz-cy*sz,cx*sy],[cx*sz,cx*cz,-sx],[sx*cy*sz-sy*cz,sx*cy*cz+sy*sz,cx*cy]]
dot=lambda a,b:sum(p*q for p,q in zip(a,b)); add=lambda a,b,k:[p+q*k for p,q in zip(a,b)]
R={}; cars=[]; sans=[]
for x in sorted(N):
    m=re.match(r'assets/([^/]+)/jsondefs/vehicles/(.*)\.json$',x)
    if not m: continue
    pk,base=m.groups(); n=base.split('/')[-1]
    if not voiture(base[:-len(n)],n): continue
    d=lit(z.read(x).decode('utf-8-sig','replace'))
    if d['motorized'].get('isAircraft') or d['motorized'].get('isTrailer'): print('hors',n); continue
    k=pk+':'+n; cars.append(k); S=[]
    if n in ('astonmartin_valkyrie','chevrolet_150_sedan','honda_civic_fd2r','nissan_silvia_s14k2','toyota_celicaxx_2800gt'): sans.append(k); continue # relevé à la main
    for i,s in enumerate(d.get('instruments') or []):
        if s.get('placeOnPanel') or not s.get('defaultInstrument'): continue
        rx,ry=I.get(s['defaultInstrument'],(64,64)); e=s.get('scale',1)/16; M=rot(s.get('rot')); S.append(dict(i=i,n=s['defaultInstrument'].split(':')[1],p=s['pos'],w=rx*e,h=ry*e,r=[-M[a][0] for a in range(3)],u=[M[a][1] for a in range(3)],nn=[-M[a][2] for a in range(3)],an=bool(s.get('animations'))))
    core=[s for s in S if re.search('spd|speed|tach|smart|lcd|gauge_c|cluster',s['n'])]
    if not core: sans.append(k); continue
    b=max(core,key=lambda s:s['w']); G=[]
    V=[s for s in S if re.search('spd|speed|smart|lcd',s['n'])]; T=[s for s in S if 'tach' in s['n']]
    if V and T and (n.startswith('mitsubishi_gtos') or n=='eternal_venus'):
        v0,t0=min(((v,t) for v in V for t in T),key=lambda c:math.dist(c[0]['p'],c[1]['p'])); mx=[(v0['p'][0]-v0['w'],v0['p'][0]+v0['w']),(t0['p'][0]-t0['w'],t0['p'][0]+t0['w'])]; xa=min(m[0] for m in mx)-.03; xb=max(m[1] for m in mx)+.03; b=max((v0,t0),key=lambda s:s['w'])
    else: xa,xb=-9,9
    for s in S:
        v=add(s['p'],b['p'],-1)
        if xa<s['p'][0]<xb and dot(s['nn'],b['nn'])>.94 and abs(dot(v,b['nn']))<.04 and math.hypot(*v)<.38: G.append((s,dot(v,b['r']),dot(v,b['u']),dot(v,b['nn'])))
    x0=min(g[1]-g[0]['w'] for g in G);x1=max(g[1]+g[0]['w'] for g in G);y0=min(g[2]-g[0]['h'] for g in G);y1=max(g[2]+g[0]['h'] for g in G);av=max(g[3] for g in G)+.004
    O=add(b['p'],b['nn'],av); P=lambda x,y:[round(t,4) for t in add(add(O,b['r'],x),b['u'],y)]
    R[k]=dict(q=[P(x0,y1),P(x1,y1),P(x1,y0),P(x0,y0)],l=round(x1-x0,3),h=round(y1-y0,3),caches=[g[0]['i'] for g in G],autres=[s['n'] for s in S if s['i'] not in [g[0]['i'] for g in G]],an=any(g[0]['an'] for g in G))
json.dump(R,open('cadran_auto.json','w')); json.dump(cars,open('voitures.json','w'))
print(len(cars),'voitures',len(R),'auto; sans instruments:',len(sans),sans)
import collections
print('largeurs',sorted(v['l'] for v in R.values())[::12]); print('hauteurs',sorted(v['h'] for v in R.values())[::12]); print('ratio',sorted(round(v['l']/max(.001,v['h']),1) for v in R.values())[::12]); print('autres',collections.Counter(a for v in R.values() for a in v['autres'])); print('animés',[k for k,v in R.items() if v['an']])
