# apercu.sh nom... : cuisson rapide en parallèle, une planche par modèle dans build/apercus
cd "$(dirname "$0")/../.."
B="/c/Program Files/Blender Foundation/Blender 5.3/blender.exe"
SC=${SCRIPT:-voitures.py}
for n in "$@"; do ( "$B" -b --factory-startup -P tools/routiers/$SC -- $n ${OPT---vite} 2>&1 | grep -E "^==|Error|error|File|line " | tail -15 ) & done; wait
python - "$@" <<'P'
import sys, glob
from PIL import Image
for n in sys.argv[1:]:
    f = sorted(glob.glob(f'build/apercus/{n}_[0-9].png')) + sorted(glob.glob(f'build/apercus/{n}_v?.png'))
    a = [Image.open(x).convert('RGB') for x in f]
    w, h = 900, 560
    m = Image.new('RGB', (w * 2, h * ((len(a) + 1) // 2)))
    for i, x in enumerate(a): m.paste(x, (i % 2 * w, i // 2 * h))
    m.save(f'build/apercus/{n}_m.png')
P
