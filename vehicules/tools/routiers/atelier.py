"""Atelier commun des véhicules routiers : formes, matières propres, cuisson par couleur, OBJ, icônes, aperçus."""
import math, os, sys
import bpy, bmesh
import numpy as np
from engins import boite, profil, dalle, tour, cyl, tube, repere, bl

A = os.path.abspath('src/main/resources/assets/lapapeterie_engins') + '/'
APER = os.path.abspath('build/apercus') + '/'

# couleur, brillance (sert seulement aux aperçus)
MATS = {
    'noir': (.022, .022, .025), 'bordure': (.024, .024, .027), 'gris': (.20, .205, .215), 'chrome': (.62, .64, .67), 'plastique': (.060, .062, .068), 'garniture': (.12, .122, .13),
    'moquette': (.035, .035, .040), 'ciel': (.42, .41, .39), 'dessous': (.018, .018, .019), 'cuir': (.040, .040, .043), 'siege': (.10, .102, .112), 'cadran': (.010, .011, .014),
    'blanc': (.85, .85, .84), 'rouge': (.65, .02, .02), 'miroir': (.45, .50, .55), 'caoutchouc': (.026, .026, .028), 'jante': (.50, .51, .53), 'jante_noire': (.045, .046, .050),
    'plaque': (.86, .86, .84), 'laque': (.010, .010, .012), 'alu': (.55, .56, .58), 'orange': (.80, .28, .02), 'beige': (.42, .34, .25), 'bois': (.30, .17, .08), 'gomme': (.05, .05, .052),
    'bleu': (.01, .05, .42), 'optique': (.40, .415, .44),
}
VITRES = {'vitre': (.030, .036, .040, .34), 'pare': (.10, .12, .13, .16), 'phare': (.92, .94, .97, 1), 'feu': (.40, .006, .010, 1), 'cligno': (.95, .42, .04, 1), 'cligno_b': (.60, .585, .56, 1), 'recul': (.85, .85, .86, 1), 'jour': (.95, .97, 1, 1), 'stop': (.62, .015, .015, 1)}
LUMIERES = {'phare': '&phares', 'feu': '&feux', 'cligno': '&cligno', 'cligno_b': '&cligno', 'recul': '&recul', 'jour': '&jour', 'stop': '&stop'}


def oriente(polys, ref=None):
    """Face visible vers l'extérieur ; ref : 'haut', 'dos', ou rien pour s'éloigner de l'axe de la voiture."""
    out = []
    for p in polys:
        P = np.array(p, float)
        n = sum((np.cross(P[i] - P[0], P[i + 1] - P[0]) for i in range(1, len(P) - 1)), np.zeros(3))
        c = P.mean(0)
        d = np.array([0, 1., 0]) if ref == 'haut' else np.array([0, 0, -1.]) if ref == 'dos' else np.array([0, 0, 1.]) if ref == 'nez' else c - np.array([0, .6, np.clip(c[2], .3, 2.2)])
        out.append([tuple(q) for q in (P if n @ d > 0 else P[::-1])])
    return out


def miroir(polys):
    return [[(-x, y, z) for x, y, z in p[::-1]] for p in polys]


def deux(polys):
    return polys + miroir(polys)


def interieur(polys, e):
    """Doublure : la même surface, rentrée de e, vue de l'intérieur."""
    N, cle = {}, lambda q: tuple(np.round(q, 4))
    for p in polys:
        P = np.array(p, float)
        n = sum((np.cross(P[i] - P[0], P[i + 1] - P[0]) for i in range(1, len(P) - 1)), np.zeros(3))
        for q in p:
            N[cle(q)] = N.get(cle(q), 0) + n
    return [[tuple(np.array(q) - N[cle(q)] / (np.linalg.norm(N[cle(q)]) + 1e-12) * e) for q in p[::-1]] for p in polys]


def solide(f):
    """Forme fermée de l'atelier des engins, chanfreinée, en polygones bien orientés."""
    V, F, m, b = f
    t = bmesh.new()
    vs = [t.verts.new(v) for v in V]
    for q in F:
        try:
            t.faces.new([vs[k] for k in dict.fromkeys(q)])
        except ValueError:
            pass
    bmesh.ops.recalc_face_normals(t, faces=t.faces)
    if b:
        ar = [e for e in t.edges if len(e.link_faces) == 2 and e.calc_face_angle(0) > math.radians(28)]
        bmesh.ops.bevel(t, geom=ar, offset=b, segments=2 if b > .008 else 1, affect='EDGES', clamp_overlap=True, material=-1)
    r = [[tuple(v.co) for v in f.verts] for f in t.faces]
    t.free()
    return r


def barre(a, b, n, l, e):
    """Barre plate de a à b, large de l, épaisse de e dans la direction n."""
    a, b, n = (np.asarray(v, float) for v in (a, b, n))
    u = b - a
    w = np.cross(u, n)
    w = w / np.linalg.norm(w) * l / 2
    k = n / np.linalg.norm(n) * e / 2
    V = [tuple(p + s * w + t * k) for p in (a, b) for s in (-1, 1) for t in (-1, 1)]
    return V, [(0, 1, 3, 2), (4, 6, 7, 5), (0, 4, 5, 1), (2, 3, 7, 6), (0, 2, 6, 4), (1, 5, 7, 3)], 'x', min(l, e) * .25


def coussin(c, r, n=3., nu=18, nv=10):
    """Superellipsoïde : boîte très arrondie."""
    g = lambda v: math.copysign(abs(v) ** (2 / n), v)
    P = [[(c[0] + r[0] * g(math.cos(v)) * g(math.cos(u)), c[1] + r[1] * g(math.sin(v)), c[2] + r[2] * g(math.cos(v)) * g(math.sin(u))) for u in np.linspace(0, 2 * math.pi, nu, False)] for v in np.linspace(-math.pi / 2, math.pi / 2, nv + 1)]
    out = []
    for i in range(nv):
        for k in range(nu):
            q = [P[i][k], P[i + 1][k], P[i + 1][(k + 1) % nu], P[i][(k + 1) % nu]]
            q = [p for j, p in enumerate(q) if math.dist(p, q[j - 1]) > 1e-6]
            if len(q) > 2:
                N = sum((np.cross(np.subtract(q[j], q[0]), np.subtract(q[j + 1], q[0])) for j in range(1, len(q) - 1)), np.zeros(3))
                out.append(q if N @ (np.mean(q, 0) - np.array(c)) > 0 else q[::-1])
    return out


def losange(c, e1, e2, n, a, b, e=.004):
    """Emblème : un losange évidé, en relief."""
    c, e1, e2, n = (np.asarray(v, float) for v in (c, e1, e2, n))
    n = n / np.linalg.norm(n)
    ex = [c + e1 * a * x + e2 * b * y for x, y in ((1, 0), (0, 1), (-1, 0), (0, -1))]
    it = [c + (p - c) * .52 for p in ex]
    out = []
    for i in range(4):
        j = (i + 1) % 4
        h = [ex[i] + n * e, ex[j] + n * e, it[j] + n * e, it[i] + n * e]
        out += [h, [ex[i], ex[j], ex[j] + n * e, ex[i] + n * e], [it[j], it[i], it[i] + n * e, it[j] + n * e]]
    r = []
    for q in out:
        N = np.cross(q[1] - q[0], q[2] - q[0])
        d = n if abs(N @ n) > 1e-9 else np.mean(q, 0) - c
        r.append([tuple(p) for p in (q if N @ d > 0 else q[::-1])])
    return r


# ------------------------------------------------------------------ Blender
def fabrique(nom, parts, mats, S):
    me, bm = bpy.data.meshes.new(nom), bmesh.new()
    o = bpy.data.objects.new(nom, me)
    for polys, m in parts:
        if m not in mats:
            mats[m] = bpy.data.materials.new(m)
        if me.materials.find(mats[m].name) < 0:
            me.materials.append(mats[m])
        i = me.materials.find(mats[m].name)
        t = bmesh.new()
        for p in polys:
            try:
                f = t.faces.new([t.verts.new(bl([v * S for v in q])) for q in p])
            except ValueError:
                continue
            f.material_index = i
            f.smooth = True
        bmesh.ops.remove_doubles(t, verts=t.verts, dist=.0004)
        bmesh.ops.dissolve_degenerate(t, edges=t.edges, dist=.0002)
        if len(t.faces) > 60:   # la découpe laisse beaucoup de facettes presque planes : on les réunit, sans toucher aux bords communs avec les pièces voisines
            bmesh.ops.dissolve_limit(t, angle_limit=math.radians(9 if m in ('garniture', 'ciel', 'moquette', 'dessous') else 2.6), use_dissolve_boundaries=False, verts=t.verts, edges=t.edges, delimit=set())
            bmesh.ops.triangulate(t, faces=[f for f in t.faces if len(f.verts) > 4], quad_method='BEAUTY', ngon_method='BEAUTY')
        tmp = bpy.data.meshes.new('t')
        t.to_mesh(tmp)
        t.free()
        bm.from_mesh(tmp)
        bpy.data.meshes.remove(tmp)
    bmesh.ops.triangulate(bm, faces=[f for f in bm.faces if len(f.verts) > 4])
    bm.to_mesh(me)
    bm.free()
    bpy.context.collection.objects.link(o)
    return o


# Reflet du ciel et du sol selon la pente : [(composante verticale de la normale, clarté)] ; sans lui, une carrosserie paraît en plastique mat
REFLETS = {'peinture': ([(-1, .55), (-.15, .74), (.12, .86), (.45, .97), (1, 1)], .020), 'laque': ([(-1, 1), (1, 1)], .035), 'vernis': ([(-1, .6), (0, .8), (1, 1)], .03),
           'chrome': ([(-1, .30), (-.25, .16), (-.02, .24), (.06, 1.0), (.35, 1.25), (1, 1.0)], 0), 'jante': ([(-1, .5), (-.1, .62), (.1, .95), (1, 1.12)], 0), 'alu': ([(-1, .6), (-.05, .72), (.1, 1), (1, 1.1)], 0)}


def reflet(t, sortie, m):
    pente, ciel = REFLETS[m]
    g, x = t.nodes.new('ShaderNodeNewGeometry'), t.nodes.new('ShaderNodeSeparateXYZ')
    t.links.new(g.outputs['Normal'], x.inputs[0])

    def rampe(P):
        a, r = t.nodes.new('ShaderNodeMapRange'), t.nodes.new('ShaderNodeValToRGB')
        a.inputs['From Min'].default_value = -1
        t.links.new(x.outputs['Z'], a.inputs[0])
        t.links.new(a.outputs[0], r.inputs[0])
        while len(r.color_ramp.elements) < len(P):
            r.color_ramp.elements.new(.5)
        for e, (n, v) in zip(r.color_ramp.elements, P):
            e.position, e.color = (n + 1) / 2, (v, v, v, 1)
        return r.outputs[0]

    def mele(mode, a, b):
        q = t.nodes.new('ShaderNodeMix')
        q.data_type, q.blend_type = 'RGBA', mode
        q.inputs['Factor'].default_value = 1
        t.links.new(a, q.inputs['A'])
        t.links.new(b, q.inputs['B'])
        return q.outputs['Result']
    s = mele('MULTIPLY', sortie, rampe(pente))
    return mele('ADD', s, rampe([(-1, 0), (.12, 0), (.40, ciel), (.75, ciel * .55), (1, ciel * .8)])) if ciel else s


def peint(mats, peinture, seule=False):
    """Matières à cuire : couleur, léger grain, ombre des creux."""
    for n, m in mats.items():
        if n in VITRES:
            c = VITRES[n][:3]
        else:
            c = peinture if n == 'peinture' else MATS[n]
        if seule and n != 'peinture':
            c = (0, 0, 0)
        m.use_nodes = True
        t = m.node_tree
        im = next((x for x in t.nodes if x.type == 'TEX_IMAGE'), None)
        img = im.image if im else None
        t.nodes.clear()
        ao = t.nodes.new('ShaderNodeAmbientOcclusion')
        ao.samples, ao.only_local = 16, False
        ao.inputs['Distance'].default_value = .16
        r = t.nodes.new('ShaderNodeMapRange')
        r.inputs['To Min'].default_value = .38
        t.links.new(ao.outputs['AO'], r.inputs[0])
        x = t.nodes.new('ShaderNodeMix')
        x.data_type, x.blend_type = 'RGBA', 'MULTIPLY'
        x.inputs['Factor'].default_value = 1
        x.inputs['A'].default_value = (*c, 1)
        t.links.new(r.outputs[0], x.inputs['B'])
        e, s = t.nodes.new('ShaderNodeEmission'), t.nodes.new('ShaderNodeOutputMaterial')
        r_ = x.outputs['Result']
        if n in REFLETS and not (seule and n != 'peinture'):
            r_ = reflet(t, r_, n) if not seule else reflet_seul(t, r_)
        t.links.new(r_, e.inputs[0])
        t.links.new(e.outputs[0], s.inputs[0])
        i = t.nodes.new('ShaderNodeTexImage')
        i.image = img
        t.nodes.active = i


def reflet_seul(t, sortie):
    """Pour le masque de peinture : la pente, sans l'éclat du ciel, qui ne prend pas la couleur de la voiture."""
    pente, ciel = REFLETS['peinture']
    REFLETS['peinture'] = (pente, 0)
    try:
        return reflet(t, sortie, 'peinture')
    finally:
        REFLETS['peinture'] = (pente, ciel)


def sauve_obj(objs, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    out, n, tr = [], 1, 0
    for o in objs:
        me = o.data
        uv, norm = me.uv_layers.active.data, me.corner_normals
        iv, it, inn = {}, {}, {}
        F = []
        V, T, N = [], [], []

        def ind(d, l, k):
            if k not in d:
                d[k] = len(l)
                l.append(k)
            return d[k]
        for p in me.polygons:
            q = []
            for li in p.loop_indices:
                c = me.vertices[me.loops[li].vertex_index].co
                w = norm[li].vector
                u = uv[li].uv
                q.append((ind(iv, V, '%.4f %.4f %.4f' % (c.x, c.z, -c.y)), ind(it, T, '%.4f %.4f' % (u[0], u[1])), ind(inn, N, '%.3f %.3f %.3f' % (w.x, w.z, -w.y))))
            F.append(q)
            tr += len(q) - 2
        out.append((o.name, V, T, N, F))
    L, a, b, c = [], 1, 1, 1
    for nom, V, T, N, F in out:
        L.append('o ' + nom)
        L += ['v ' + v for v in V] + ['vt ' + v for v in T] + ['vn ' + v for v in N]
        L += ['f ' + ' '.join('%d/%d/%d' % (i + a, j + b, k + c) for i, j, k in q) for q in F]
        a, b, c = a + len(V), b + len(T), c + len(N)
    with open(path, 'w') as f:
        f.write('\n'.join(L) + '\n')
    return tr


def cuit(nom, dossier, objets, peintures, res=1024, S=1., vite=False, icone=True, vues=(), fantomes=()):
    """Un modèle, une texture par couleur. Les verres et les feux tiennent chacun dans une pastille de couleur unie, avec leur transparence."""
    bpy.ops.wm.read_factory_settings(use_empty=True)
    s = bpy.context.scene
    s.render.engine = 'CYCLES'
    s.cycles.samples = 4 if vite else 24
    s.view_settings.view_transform = 'Standard'
    try:
        p = bpy.context.preferences.addons['cycles'].preferences
        p.compute_device_type = 'OPTIX'
        p.get_devices()
        for d in p.devices:
            d.use = d.type == 'OPTIX'
        s.cycles.device = 'GPU'
    except Exception as e:
        print('CPU', e)
    if vite:
        res //= 2
    mats = {}
    objs = [fabrique(k, v, mats, S) for k, v in objets.items() if v]
    bpy.ops.object.select_all(action='DESELECT')
    for o in objs:
        o.select_set(True)
        bpy.context.view_layer.objects.active = o
    bpy.ops.object.shade_smooth_by_angle(angle=math.radians(32))
    bpy.ops.object.mode_set(mode='EDIT')
    bpy.ops.mesh.select_all(action='SELECT')
    bpy.ops.uv.smart_project(angle_limit=math.radians(66), island_margin=2.0 / res, area_weight=.4)
    bpy.ops.object.mode_set(mode='OBJECT')
    # bande du haut réservée aux pastilles
    noms = list(VITRES)
    k = 1 - 20 / res
    for o in objs:
        uv = o.data.uv_layers.active.data
        for p in o.data.polygons:
            m = o.data.materials[p.material_index].name
            for li in p.loop_indices:
                u = uv[li].uv
                uv[li].uv = ((noms.index(m) * 16 + 8) / res, 1 - 8 / res) if m in VITRES else (u[0], u[1] * k)
    n = sauve_obj(objs, A + 'objmodels/%s/%s.obj' % (dossier, nom))
    # la peinture entre dans l'image par une simple multiplication : deux cuissons suffisent pour toutes les couleurs
    def cuisson(coul, seule):
        image = bpy.data.images.new(nom + str(seule), res, res, alpha=True, float_buffer=True)
        peint(mats, coul, seule)
        for m in mats.values():
            m.node_tree.nodes.active.image = image
        for o in objs:
            o.select_set(True)
        bpy.context.view_layer.objects.active = objs[0]
        bpy.ops.object.bake(type='EMIT', margin=3, use_clear=True)
        return np.array(image.pixels[:], np.float32).reshape(res, res, 4)
    fond = cuisson((0, 0, 0), False)
    teinte = cuisson((1, 1, 1), True) if 'peinture' in mats else fond * 0
    images = {}
    for pn, (_, coul) in peintures.items():
        px = fond.copy()
        px[..., :3] += teinte[..., :3] * np.array(coul, np.float32)
        c = np.clip(px[..., :3], 0, 1)
        px[..., :3] = np.where(c <= .0031308, 12.92 * c, 1.055 * c ** (1 / 2.4) - .055)
        px[..., 3] = 1
        lin = lambda c: 12.92 * c if c <= .0031308 else 1.055 * c ** (1 / 2.4) - .055
        for i, v in enumerate(noms):
            px[res - 16:, i * 16:i * 16 + 16] = (*[lin(q) for q in VITRES[v][:3]], VITRES[v][3])
        ch = A + 'textures/%s/%s%s.png' % (dossier, nom, '_' + pn if pn else '')
        os.makedirs(os.path.dirname(ch), exist_ok=True)
        image = bpy.data.images.new(nom + pn, res, res, alpha=True)
        image.pixels[:] = px.ravel()
        image.filepath_raw, image.file_format = ch, 'PNG'
        image.save()
        images[pn] = ch
    print('==', nom, len(objs), 'objets', n, 'triangles')
    apercu(s, nom, dossier, objs, images, vues, icone, fantomes, S)


def apercu(s, nom, dossier, objs, images, vues, icone, fantomes=(), S=1):
    from mathutils import Vector
    m = bpy.data.materials.new('vue')
    m.use_nodes = True
    t = m.node_tree
    im = t.nodes.new('ShaderNodeTexImage')
    pb = t.nodes['Principled BSDF']
    t.links.new(im.outputs[0], pb.inputs['Base Color'])
    t.links.new(im.outputs[1], pb.inputs['Alpha'])
    pb.inputs['Roughness'].default_value = .35
    for o in objs:
        for i in range(len(o.data.materials)):
            o.data.materials[i] = m
    for parts, pos, cote in fantomes:  # roues montrées sur les aperçus seulement
        mm = {}
        o = fabrique('f', parts, mm, S)
        for k, q in mm.items():
            q.use_nodes = True
            q.node_tree.nodes['Principled BSDF'].inputs['Base Color'].default_value = (*MATS[k], 1)
        o.location = bl(pos)
        o.rotation_euler = (0, 0, 0 if cote > 0 else math.pi)
        objs = objs + [o]
    bpy.context.view_layer.update()
    w = bpy.data.worlds.new('w')
    s.world = w
    w.use_nodes = True
    w.node_tree.nodes['Background'].inputs[0].default_value = (.75, .8, .9, 1)
    w.node_tree.nodes['Background'].inputs[1].default_value = .8
    sun = bpy.data.objects.new('s', bpy.data.lights.new('s', 'SUN'))
    sun.data.energy = 3.0
    sun.rotation_euler = (math.radians(42), math.radians(18), math.radians(25))
    bpy.context.collection.objects.link(sun)
    P = np.array([o.matrix_world @ v.co for o in objs for v in o.data.vertices])
    lo, hi = P.min(0), P.max(0)
    c = (lo + hi) / 2
    cam = bpy.data.objects.new('cam', bpy.data.cameras.new('cam'))
    bpy.context.collection.objects.link(cam)
    s.camera = cam
    s.render.image_settings.file_format = 'PNG'
    s.render.image_settings.color_mode = 'RGBA'
    s.cycles.samples = 24
    os.makedirs(APER, exist_ok=True)

    def cadre(d):
        d = np.array(d, float)
        d /= np.linalg.norm(d)
        cam.data.type = 'ORTHO'
        q = Vector(-d).to_track_quat('-Z', 'Y')
        loc = np.array([q.inverted() @ Vector(p - c) for p in P])
        cam.data.ortho_scale = 1.05 * max(np.ptp(loc[:, 0]), np.ptp(loc[:, 1]) * s.render.resolution_x / s.render.resolution_y)
        dec = q @ Vector(((loc[:, 0].max() + loc[:, 0].min()) / 2, (loc[:, 1].max() + loc[:, 1].min()) / 2, 0))
        cam.location, cam.rotation_euler = Vector(c + d * 30) + dec, q.to_euler()

    s.render.film_transparent = True
    if icone:
        s.render.resolution_x = s.render.resolution_y = 128
        for pn, ch in images.items():
            im.image = bpy.data.images.load(ch, check_existing=False)
            cadre((.75, -.75, .42))
            s.render.filepath = A + 'textures/item/%s/%s%s.png' % (dossier, nom, '_' + pn if pn else '')
            bpy.ops.render.render(write_still=True)
    s.render.film_transparent = False
    s.render.resolution_x, s.render.resolution_y = 900, 560
    im.image = bpy.data.images.load(list(images.values())[0], check_existing=False)
    for i, d in enumerate(((.8, -.9, .35), (1, 0, .06), (-.7, .9, .4), (0, -1, .08), (0, 1, .08))):
        cadre(d)
        s.render.filepath = APER + '%s_%d.png' % (nom, i)
        bpy.ops.render.render(write_still=True)
    for i, (oe, ci, fov) in enumerate(vues):
        cam.data.type, cam.data.angle, cam.data.clip_start = 'PERSP', math.radians(fov), .02
        a, b = Vector(bl(oe)), Vector(bl(ci))
        cam.location, cam.rotation_euler = a, (b - a).to_track_quat('-Z', 'Y').to_euler()
        s.render.filepath = APER + '%s_v%d.png' % (nom, i)
        bpy.ops.render.render(write_still=True)
