# ecrans.json + retros.json -> assets/lapapeterie_vehicules/habitacles.json (repère du véhicule, en blocs)
import json,sys
L=json.load(open('vehicules.json')); E=json.load(open('ecrans.json')); R=json.load(open('retros.json')); A=json.load(open('arriere.json')); K=sorted(L)
faux={13:'g',14:'g',18:'gd',19:'gd',20:'g',21:'g',84:'gd',96:'gd',134:'gd',164:'d',187:'d',203:'gd',225:'gd',231:'gd'}
import glob
M={}
for f in glob.glob('milieu_[0-9].json'): M.update(json.load(open(f)))
out={}; n=0
for i,k in enumerate(K):
    d={}
    if k in E: d['ecran']=[x for p in E[k]['q'] for x in p]; d.update({'pose':1} if E[k]['mode']=='c' else {})
    for z in 'gcd':
        r=R[k].get(z)
        if r and z not in faux.get(i,''): d[z]=dict(o=r['rep'][0],x=r['rep'][1],y=r['rep'][2],f=[t for p in r['forme'] for t in p]); n+=1
    if 'c' not in d and k in M and i not in (2,22): d['c']=dict(o=M[k]['rep'][0],x=M[k]['rep'][1],y=M[k]['rep'][2],f=[t for p in M[k]['forme'] for t in p],toit=M[k]['toit']); n+=1
    d['ar']=A[k]
    if len(d)==1: continue
    for v in L[k]['vehicules']:
        m=k.split('/')[-1].split(':')[-1]; c=v if v.split(':')[1]==m else v+'#'+m
        out[c]=d
# grand écran de la cloison, relevé à la main sur le modèle : image, et emplacement d'origine à couvrir
out['new_cars:mercedes_v_class'].update(grand=[0.64,1.622,1.688,-0.64,1.622,1.688,-0.64,1.04,1.688,0.64,1.04,1.688],fond=[0.652,1.634,1.6905,-0.652,1.634,1.6905,-0.742,1.026,1.6905,0.742,1.026,1.6905])
json.dump(out,open(sys.argv[1],'w'),separators=(',',':')); print(len(out),'véhicules',sum('ecran' in d for d in out.values()),'écrans',n,'glaces',[c for c in out if '#' in c])
