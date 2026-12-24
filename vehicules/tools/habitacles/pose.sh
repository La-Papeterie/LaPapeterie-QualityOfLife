B="/c/Program Files/Blender Foundation/Blender 5.3/blender.exe"
for p in 0 1 2; do "$B" -b -P pose.py -- . $p 3 > p$p.log 2>&1 & done; wait
grep -hE "^(OK|BLOQUE|RIEN|COINS|RATE|HORS|\w*Error)" p?.log | sort -u | sort -k2n
python -c "
import json,glob;R={}
for f in glob.glob('ecrans_*.json'): R.update(json.load(open(f)))
json.dump(R,open('ecrans.json','w'),indent=0);print(len(R))"
rm -rf pose; for p in 0 1 2; do "$B" -b -P rendu.py -- . $p 3 pose $1 > r$p.log 2>&1 & done; wait; grep -h RATE r?.log
