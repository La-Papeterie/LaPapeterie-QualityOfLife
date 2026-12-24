# Extrait modèles, textures et sièges conducteurs des packs MTS -> vehicules.json
import zipfile,json,re,sys,os
jars=sys.argv[1:-1]; out=sys.argv[-1]; L={}
def lit(s):
    s=re.sub(r'("(?:\\.|[^"\\])*")|//[^\n]*|/\*.*?\*/',lambda m:m.group(1) or '',s,flags=re.S)
    s=re.sub(r',(\s*[}\]])',r'\1',s)
    try:return json.loads(s,strict=False)
    except json.JSONDecodeError:
        s=re.sub(r'([}\]"\d])(\s*\n\s*)(["{\[])',r'\1,\2\3',s); return json.loads(s,strict=False)
for j in jars:
    z=zipfile.ZipFile(j); N=set(z.namelist())
    for p in sorted(N):
        m=re.match(r'assets/([^/]+)/jsondefs/vehicles/(.*)\.json$',p)
        if not m: continue
        pk,base=m.groups()
        try:d=lit(z.read(p).decode('utf8','replace'))
        except Exception as e: print('ERR',p,e); continue
        c=[q for q in d.get('parts') or [] if q.get('isController')]
        if not c: print('sans conducteur',p); continue
        sysn=base.split('/')[-1]; dos=base[:-len(sysn)]
        for i,df in enumerate(d.get('definitions') or [{}]):
            mo=df.get('modelName') or sysn; k=pk+':'+dos+mo
            if k in L: L[k]['vehicules']=sorted(set(L[k]['vehicules'])|{pk+':'+sysn}); continue
            obj=f'assets/{pk}/objmodels/vehicles/{dos}{mo}.obj'
            tx=f'assets/{pk}/textures/vehicles/{dos}'+(df.get('textureName') or sysn+df.get('subName',''))+'.png'
            if obj not in N or tx not in N: print('manque',obj if obj not in N else '',tx if tx not in N else ''); continue
            for f in(obj,tx):
                o=os.path.join(out,'pack',f); os.makedirs(os.path.dirname(o),exist_ok=True)
                if not os.path.exists(o): open(o,'wb').write(z.read(f))
            an=[a['objectName'] for a in (d.get('rendering') or {}).get('animatedObjects') or [] if a.get('objectName')]
            L[k]=dict(vehicules=[pk+':'+sysn],obj=obj,tex=tx,siege=c[0]['pos'],rot=c[0].get('rot'),anime=an)
json.dump(L,open(os.path.join(out,'vehicules.json'),'w'),indent=1); print(len(L),'modèles', sum(len(v['vehicules']) for v in L.values()))
