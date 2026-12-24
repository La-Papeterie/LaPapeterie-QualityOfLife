B="/c/Program Files/Blender Foundation/Blender 5.3/blender.exe"; for p in 0 1 2; do "$B" -b -P retro.py -- . $p 3 > q$p.log 2>&1 & done; wait; grep -h -B8 "RATE" q?.log | head -20
python -c "
import json,glob
R={}
for f in glob.glob('retros_[0-9].json'): R.update(json.load(open(f)))
json.dump(R,open('retros.json','w')); print(len(R),{z:sum(z in R[k] for k in R) for z in 'gcd'})"
