# cadran_auto.json (cadrans du pack) + cadran_main.json (relevés à la main) + Clio -> « compteur » dans habitacles.json
# q : coins du compteur ; c : instruments MTS qu'il remplace ; p : tablette ajoutée ; m : fond noir plus grand que lui
import json,sys,zipfile,re,os,io,contextlib
sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
H,JAR=sys.argv[1:3]; ici=os.path.dirname(os.path.abspath(__file__))
def lit(s):
    s=re.sub(r'("(?:\\.|[^"\\])*")|//[^\n]*|/\*.*?\*/',lambda m:m.group(1) or '',s,flags=re.S)
    s=re.sub(r',(\s*[}\]])',r'\1',s)
    try:return json.loads(s,strict=False)
    except json.JSONDecodeError:
        s=re.sub(r'([}\]"\d])(\s*\n\s*)(["{\[])',r'\1,\2\3',s); return json.loads(s,strict=False)
A=json.load(open(ici+'/cadran_auto.json')); M=json.load(open(ici+'/cadran_main.json')); z=zipfile.ZipFile(JAR); h=json.load(open(H,encoding='utf8')); plat=lambda q:[round(x,4) for p in q for x in p]
defs={}
for x in z.namelist():
    m=re.match(r'assets/([^/]+)/jsondefs/vehicles/(.*)\.json$',x)
    if m: defs[m[1]+':'+m[2].split('/')[-1]]=x
C={k:dict(q=plat(v['q']),c=v['caches']) for k,v in A.items()}
for k,v in M.items():
    I=lit(z.read(defs[k]).decode('utf-8-sig','replace')).get('instruments') or []
    C[k]=dict(q=plat(v['q']),c=[i for i,s in enumerate(I) if not s.get('placeOnPanel') and re.search('spd|speed|tach|smart|lcd|cluster|gauge_c|fuel|temp',str(s.get('defaultInstrument')))],**({'p':1} if v.get('pose') else {}))
# Clio : axes des deux aiguilles du modèle ; le fond couvre les cadrans modelés, sous l'arche de la casquette
for n,y,zz in (('clio2',1.0657,2.1185),('clio3',1.1317,2.2145),('clio4',1.1137,2.2385),('clio5',1.1077,2.2385)):
    x=.4075 if n=='clio2' else .4195; P=lambda dx,dy,e:[x+dx,y+dy-.1*e*.15,zz+dy*.15-e]
    C['lapapeterie_engins:'+n]=dict(q=plat([P(.17,.0472,.0145),P(-.17,.0472,.0145),P(-.17,-.0472,.0145),P(.17,-.0472,.0145)]),c=[],m=plat([P(.118,.081,.0125),P(-.118,.081,.0125),P(-.178,-.082,.0125),P(.178,-.082,.0125)]))
for k,v in C.items():
    ks=[a for a in h if a.split('#')[0]==k] or [k]
    for a in ks: h.setdefault(a,{})['compteur']=v
json.dump(h,open(H,'w',encoding='utf8',newline=''),separators=(',',':'),ensure_ascii=False)
print(len(C),'compteurs',[k for k in C if not any(a.split('#')[0]==k and 'ar' in h[a] for a in h)])
