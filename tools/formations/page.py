"""Page à copier-coller dans ElevenLabs : build/narrations.html, un bouton par formation. Usage : python tools/formations/page.py"""
import html, pathlib, re
F = pathlib.Path('multimedia/src/main/resources/assets/multimedia/formations')
sections, liens, total = '', '', 0
for f in sorted(pathlib.Path('tools/formations/narration').glob('*.txt')):
    t = f.read_text(encoding='utf-8').strip()
    total += len(t)
    l = (F / f.name).read_text(encoding='utf-8').split('\n')
    nom, _, c = [x.strip() for x in l[0][2:].split('|')]
    pages = ['Couverture'] + [x[3:].strip() for x in l if x.startswith('== ')]
    par = re.split(r'\n\s*\n', t)
    assert len(par) == len(pages), f
    liens += f'<a href="#{f.stem}">{html.escape(nom)}</a>'
    corps = ''.join(f'<h3>{html.escape(q)}</h3><p>' + re.sub(r'(\[[^\]]*\])', r'<i>\1</i>', html.escape(x)) + '</p>' for q, x in zip(pages, par))
    sections += f'<section id="{f.stem}" style="--c:#{c}"><header><h2>{html.escape(nom)}</h2><span><code>{f.stem}.mp3</code> · {len(t)} caractères</span><button>Copier</button></header>{corps}</section>'
pathlib.Path('build/narrations.html').write_text('''<!doctype html><html lang="fr"><meta charset="utf-8"><meta name="viewport" content="width=device-width"><title>Voix des formations</title><style>
body{font:17px/1.6 system-ui,sans-serif;max-width:760px;margin:0 auto;padding:32px 20px;background:#f7f4ec;color:#1c2230}h1{margin:0 0 4px}nav{display:flex;flex-wrap:wrap;gap:8px;margin:20px 0 28px}nav a{padding:4px 12px;border-radius:99px;background:#e6dfcf;color:inherit;text-decoration:none;font-size:15px}
section{background:#fff;border-radius:14px;padding:4px 26px 18px;margin:0 0 28px;border-top:6px solid var(--c)}header{display:flex;flex-wrap:wrap;align-items:center;gap:6px 14px;position:sticky;top:0;background:#fff;padding:12px 0}h2{margin:0;font-size:24px}header span{color:#5c6370;font-size:14px;flex:1}button{font:600 15px system-ui;padding:9px 20px;border:0;border-radius:9px;background:var(--c);color:#fff;cursor:pointer}h3{margin:18px 0 2px;font-size:13px;color:#5c6370;text-transform:uppercase;letter-spacing:.04em}p{margin:0}i{font-style:normal;font-size:14px;color:#b4530f}
@media(prefers-color-scheme:dark){body{background:#14161c;color:#e8e6e0}section,header{background:#1e212a}nav a{background:#2b2f3b}h3,header span{color:#a3a9b8}i{color:#f0a35e}}</style>
<h1>Voix des formations</h1><div>''' + f'{total} caractères en tout. « Copier » prend le texte à dire et les émotions [entre crochets], sans les titres gris.</div><nav>{liens}</nav>{sections}' + '''<script>
function vieux(t,ok){const a=document.createElement('textarea');a.value=t;document.body.append(a);a.select();document.execCommand('copy');a.remove();ok()}
document.querySelectorAll('button').forEach(b=>b.onclick=()=>{const t=[...b.closest('section').querySelectorAll('p')].map(p=>p.textContent).join('\\n\\n');const ok=()=>{b.textContent='Copié';setTimeout(()=>b.textContent='Copier',1500)};if(navigator.clipboard)navigator.clipboard.writeText(t).then(ok,()=>vieux(t,ok));else vieux(t,ok)});</script></html>''', encoding='utf-8')
print(total, 'caractères')
