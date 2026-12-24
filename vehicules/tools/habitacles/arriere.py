import json
L=json.load(open('vehicules.json')); R={}
for k,v in L.items():
    z=[];xs=[]
    for l in open('pack/'+v['obj'],encoding='latin1'):
        if l.startswith('v '): p=l.split(); z.append(float(p[3])); xs.append(abs(float(p[1])))
    z.sort(); R[k]=round(z[len(z)//500],2)
json.dump(R,open('arriere.json','w'))
