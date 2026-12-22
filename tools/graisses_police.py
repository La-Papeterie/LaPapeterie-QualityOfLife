# Tire des polices fixes (une par graisse) d'une police variable a un seul axe. Usage : graisses.py source.ttf dossier 300 400 ...
import struct, sys, os
src = open(sys.argv[1], 'rb').read(); out = sys.argv[2]
U = lambda f, b, o: struct.unpack_from('>' + f, b, o)
n = U('H', src, 4)[0]; T = {}
for i in range(n):
    tag, _, o, l = struct.unpack_from('>4sIII', src, 12 + 16 * i); T[tag.decode()] = src[o:o + l]
print(sorted(T))
ax = U('H', T['fvar'], 4)[0]; assert U('H', T['fvar'], 8)[0] == 1
lo, de, hi = [v / 65536 for v in U('iii', T['fvar'], ax + 4)]; print('axe', lo, de, hi)
F2 = lambda v: v / 16384
def normal(w):
    v = 0 if w == de else (w - de) / (hi - de) if w > de else (w - de) / (de - lo)
    if 'avar' in T:
        a = T['avar']; c = U('H', a, 8)[0]; m = [tuple(map(F2, U('hh', a, 10 + 4 * i))) for i in range(c)]
        for (x0, y0), (x1, y1) in zip(m, m[1:]):
            if x0 <= v <= x1: v = y0 if x1 == x0 else y0 + (y1 - y0) * (v - x0) / (x1 - x0); break
    return v
ng = U('H', T['maxp'], 4)[0]; long = U('h', T['head'], 50)[0]
loca = [U('I', T['loca'], 4 * i)[0] if long else 2 * U('H', T['loca'], 2 * i)[0] for i in range(ng + 1)]
nh = U('H', T['hhea'], 34)[0]
hm = [U('Hh', T['hmtx'], 4 * i) if i < nh else (U('H', T['hmtx'], 4 * (nh - 1))[0], U('h', T['hmtx'], 4 * nh + 2 * (i - nh))[0]) for i in range(ng)]
def glyphe(g):
    d = T['glyf'][loca[g]:loca[g + 1]]
    if not d: return None
    nc, *bb = U('hhhhh', d, 0); p = 10
    if nc >= 0:
        ends = list(U('%dH' % nc, d, p)); p += 2 * nc; il = U('H', d, p)[0]; p += 2 + il; k = ends[-1] + 1 if ends else 0
        fl = []
        while len(fl) < k:
            f = d[p]; p += 1; r = 1
            if f & 8: r += d[p]; p += 1
            fl += [f] * r
        co = []
        for sh, sa in ((2, 16), (4, 32)):
            v = 0; c = []
            for f in fl:
                if f & sh: v += d[p] if f & sa else -d[p]; p += 1
                elif not f & sa: v += U('h', d, p)[0]; p += 2
                c.append(v)
            co.append(c)
        return ('s', ends, [f & 1 for f in fl], list(map(list, zip(*co))), bb)
    comp = []
    while 1:
        f, gi = U('HH', d, p); p += 4
        a = list(U('hh' if f & 1 else 'bb', d, p)); p += 4 if f & 1 else 2
        k = 2 if f & 8 else 4 if f & 64 else 8 if f & 128 else 0
        assert f & 2; comp.append([f, gi, a, d[p:p + k]]); p += k
        if not f & 32: break
    return ('c', comp, bb)
G = [glyphe(g) for g in range(ng)]
gv = T['gvar']; _, _, na, ns, so, gc, gf, go = U('HHHHIHHI', gv, 0); assert na == 1 and gc == ng
goff = [U('I', gv, 20 + 4 * i)[0] if gf & 1 else 2 * U('H', gv, 20 + 2 * i)[0] for i in range(ng + 1)]
shared = [F2(U('h', gv, so + 2 * i)[0]) for i in range(ns)]
def points(b, p):
    c = b[p]; p += 1
    if c == 0: return None, p
    if c & 128: c = (c & 127) << 8 | b[p]; p += 1
    r = []; v = 0
    while len(r) < c:
        h = b[p]; p += 1
        for _ in range((h & 127) + 1):
            if h & 128: v += U('H', b, p)[0]; p += 2
            else: v += b[p]; p += 1
            r.append(v)
    return r, p
def deltas(b, p, k):
    r = []
    while len(r) < k:
        h = b[p]; p += 1; c = (h & 63) + 1
        if h & 128: r += [0] * c
        elif h & 64: r += U('%dh' % c, b, p); p += 2 * c
        else: r += U('%db' % c, b, p); p += c
    return r, p
def iup(co, ends, dx, touched):
    k = len(co)
    for ax_ in (0, 1):
        s = 0
        for e in ends:
            ids = [i for i in range(s, e + 1) if i in touched]
            if ids:
                for q, a in enumerate(ids):
                    b = ids[(q + 1) % len(ids)]; i = a
                    while 1:
                        i = i + 1 if i < e else s
                        if i == b: break
                        c, c1, c2, d1, d2 = co[i][ax_], co[a][ax_], co[b][ax_], dx[a][ax_], dx[b][ax_]
                        if c1 > c2: c1, c2, d1, d2 = c2, c1, d2, d1
                        dx[i][ax_] = d1 if c1 == c2 and d1 == d2 else 0 if c1 == c2 else d1 if c <= c1 else d2 if c >= c2 else d1 + (d2 - d1) * (c - c1) / (c2 - c1)
            s = e + 1
def varie(g, v):
    gl = G[g]; adv, lsb = hm[g]; xmin = gl[-1][0] if gl else 0
    pts = ([] if not gl else [list(p) for p in gl[3]] if gl[0] == 's' else [list(c[2]) for c in gl[1]])
    base = pts + [[xmin - lsb, 0], [xmin - lsb + adv, 0], [0, 0], [0, 0]]; k = len(base); tot = [[0, 0] for _ in base]
    a, z = go + goff[g], go + goff[g + 1]
    if a < z:
        c, do = U('HH', gv, a); p = a + 4; q = a + do; sp = None
        if c & 0x8000: sp, q = points(gv, q)
        for _ in range(c & 0xfff):
            size, ti = U('HH', gv, p); p += 4
            if ti & 0x8000: pk = F2(U('h', gv, p)[0]); p += 2
            else: pk = shared[ti & 0xfff]
            if ti & 0x4000: s, e = map(F2, U('hh', gv, p)); p += 4
            else: s, e = min(pk, 0), max(pk, 0)
            sc = 1 if pk == 0 or v == pk else 0 if v <= s or v >= e else (v - s) / (pk - s) if v < pk else (e - v) / (e - pk)
            r = q; pt = sp
            if ti & 0x2000: pt, r = points(gv, r)
            m = k if pt is None else len(pt); X, r = deltas(gv, r, m); Y, r = deltas(gv, r, m); q += size
            if not sc: continue
            dx = [[0, 0] for _ in base]; ids = range(k) if pt is None else pt
            for i, x, y in zip(ids, X, Y): dx[i] = [x, y]
            if pt is not None and gl and gl[0] == 's': iup(base, gl[1], dx, set(pt))
            for i in range(k): tot[i][0] += sc * dx[i][0]; tot[i][1] += sc * dx[i][1]
    r = [[round(x + d), round(y + e)] for (x, y), (d, e) in zip(base, tot)]
    return r[:k - 4], r[k - 3][0] - r[k - 4][0], r[k - 4][0]
def creer(w):
    v = normal(w); V = [varie(g, v) for g in range(ng)]; box = {}
    def contour(g):
        gl = G[g]
        if not gl: return []
        if gl[0] == 's': return V[g][0]
        r = []
        for (f, gi, _, tr), (ox, oy) in zip(gl[1], V[g][0]):
            m = (1, 0, 0, 1)
            if len(tr) == 2: x = F2(U('h', tr, 0)[0]); m = (x, 0, 0, x)
            elif len(tr) == 4: x, y = map(F2, U('hh', tr, 0)); m = (x, 0, 0, y)
            elif len(tr) == 8: m = tuple(map(F2, U('hhhh', tr, 0)))
            r += [[round(x * m[0] + y * m[2] + ox), round(x * m[1] + y * m[3] + oy)] for x, y in contour(gi)]
        return r
    glyf = b''; lo_ = []; hmtx = b''; lsbs = b''
    for g in range(ng):
        lo_.append(len(glyf)); gl = G[g]; pts, adv, org = V[g]; c = contour(g)
        bb = [min(p[0] for p in c), min(p[1] for p in c), max(p[0] for p in c), max(p[1] for p in c)] if c else [0] * 4
        hmtx += struct.pack('>Hh', max(0, adv), bb[0] - org if c else 0); box[g] = bb
        if not gl: continue
        if gl[0] == 's':
            d = struct.pack('>5h', len(gl[1]), *bb) + struct.pack('>%dH' % len(gl[1]), *gl[1]) + b'\0\0'
            d += bytes(gl[2])
            for a in (0, 1):
                l = 0
                for p in pts: d += struct.pack('>h', p[a] - l); l = p[a]
        else:
            d = struct.pack('>5h', -1, *bb)
            for (f, gi, _, tr), p in zip(gl[1], pts): d += struct.pack('>HHhh', (f | 1) & ~0x100, gi, *p) + tr
        glyf += d + b'\0' * (-len(d) % 4)
    lo_.append(len(glyf)); t = dict(T)
    for x in ('fvar', 'gvar', 'avar', 'HVAR', 'MVAR', 'STAT', 'DSIG', 'fpgm', 'prep', 'cvt ', 'cvar', 'gasp', 'GSUB', 'GDEF'): t.pop(x, None)
    t['glyf'] = glyf; t['loca'] = struct.pack('>%dI' % (ng + 1), *lo_); t['hmtx'] = hmtx
    h = bytearray(t['head']); struct.pack_into('>h', h, 50, 1); struct.pack_into('>I', h, 8, 0); t['head'] = bytes(h)
    h = bytearray(t['hhea']); struct.pack_into('>H', h, 34, ng); t['hhea'] = bytes(h)
    if 'OS/2' in t: h = bytearray(t['OS/2']); struct.pack_into('>H', h, 4, w); t['OS/2'] = bytes(h)
    tags = sorted(t); k = len(tags); e = k.bit_length() - 1; o = 12 + 16 * k; d = struct.pack('>IHHHH', 0x10000, k, 16 << e, e, 16 * k - (16 << e)); body = b''
    for tag in tags:
        b = t[tag]; pad = b + b'\0' * (-len(b) % 4); cs = sum(struct.unpack('>%dI' % (len(pad) // 4), pad)) & 0xffffffff
        d += struct.pack('>4sIII', tag.encode(), cs, o + len(body), len(b)); body += pad
    p = os.path.join(out, 'outfit_%d.ttf' % w); open(p, 'wb').write(d + body); return p
for w in map(int, sys.argv[3:]): p = creer(w); print(p, os.path.getsize(p))
