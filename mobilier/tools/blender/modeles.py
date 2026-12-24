"""Meubles de La Papeterie (outil repris d'Electricity) : modélise, cuit l'éclairage dans la texture, exporte le maillage et rend l'icône.

Usage (depuis mobilier/) :
  "C:/Program Files/Blender Foundation/Blender 5.3/blender.exe" -b --factory-startup -P tools/blender/modeles.py -- [noms...] [--vite]
Sorties : assets/lapapeterie_mobilier/meshes/<nom>.mesh, textures/block/<nom>.png, textures/item/<nom>.png
--vite : peu d'échantillons, pour régler une forme.
"""
import math, os, struct, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import bpy
import numpy as np
from formes import *
from formes import _frame

ARGS = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
FAST = '--vite' in ARGS
ONLY = [a for a in ARGS if not a.startswith('--')]
# Autres modules (tools/modeles) : dossier d'assets, sous-dossier des textures, scripts et part du travail viennent de l'environnement.
A = os.environ.get('MODELES_ASSETS', 'src/main/resources/assets/lapapeterie_mobilier/')
TEX = os.environ.get('MODELES_TEX', '')
PART = [int(x) for x in os.environ.get('MODELES_PART', '0/1').split('/')]
EMIS = {'vert_led': 1.2}
SEG = 12

# ------------------------------------------------------------------ matériaux
# couleur, métal, rugosité, vernis
MATS = {
    'noir': ((0.028, 0.029, 0.032), 0.0, 0.42, 0.25),
    'noir_mat': ((0.040, 0.041, 0.045), 0.0, 0.70, 0.0),
    'chrome': ((0.78, 0.80, 0.83), 1.0, 0.10, 0.0),
    'inox': ((0.56, 0.57, 0.59), 1.0, 0.32, 0.0),
    'laiton': ((0.76, 0.52, 0.20), 1.0, 0.24, 0.0),
    'cuivre': ((0.80, 0.38, 0.22), 1.0, 0.28, 0.0),
    'email': ((0.77, 0.775, 0.77), 0.0, 0.10, 0.6),
    'blanc_mat': ((0.70, 0.70, 0.685), 0.0, 0.45, 0.0),
    'pierre': ((0.055, 0.057, 0.062), 0.0, 0.50, 0.1),
    'caoutchouc': ((0.020, 0.020, 0.022), 0.0, 0.85, 0.0),
    'rouge': ((0.55, 0.035, 0.025), 0.0, 0.35, 0.4),
    'bleu': ((0.02, 0.13, 0.50), 0.0, 0.35, 0.4),
    'gris_bleu': ((0.10, 0.145, 0.19), 0.0, 0.40, 0.3),
    'vert_led': ((0.05, 0.9, 0.2), 0.0, 0.4, 0.0),
    'cadran': ((0.85, 0.85, 0.80), 0.0, 0.3, 0.5),
    'eau': ((0.05, 0.30, 0.55), 0.0, 0.05, 1.0),
    'buses': ((0.040, 0.041, 0.045), 0.0, 0.60, 0.0),
    'buses_chrome': ((0.62, 0.64, 0.66), 1.0, 0.22, 0.0),
    'grille': ((0.56, 0.57, 0.59), 1.0, 0.30, 0.0),
    'plastique': ((0.83, 0.83, 0.81), 0.0, 0.32, 0.15),
    'plastique_gris': ((0.33, 0.34, 0.36), 0.0, 0.42, 0.1),
    'opale': ((0.88, 0.875, 0.85), 0.0, 0.28, 0.35),
    'verre_ampoule': ((0.72, 0.73, 0.72), 0.0, 0.08, 1.0),
    'filament': ((0.75, 0.55, 0.25), 0.3, 0.3, 0.0),
    'alu': ((0.72, 0.73, 0.75), 1.0, 0.36, 0.0),
    'bronze': ((0.22, 0.15, 0.09), 1.0, 0.38, 0.0),
    'emaille_bleu': ((0.025, 0.12, 0.24), 0.0, 0.30, 0.5),
    'emaille_vert': ((0.16, 0.25, 0.20), 0.0, 0.34, 0.4),
    'fonte': ((0.12, 0.125, 0.13), 0.7, 0.55, 0.0),
    'chene': ((0.52, 0.32, 0.16), 0.0, 0.48, 0.1),
    'tissu': ((0.80, 0.74, 0.62), 0.0, 0.92, 0.0),
    'ivoire': ((0.86, 0.80, 0.66), 0.0, 0.5, 0.1),
    'jaune': ((0.85, 0.50, 0.02), 0.0, 0.38, 0.3),
    'verre_noir': ((0.008, 0.009, 0.011), 0.0, 0.06, 1.0),
    'orange': ((0.85, 0.22, 0.02), 0.0, 0.35, 0.3),
    'peint': ((0.72, 0.72, 0.71), 0.0, 0.38, 0.15),
    'velours': ((0.66, 0.66, 0.655), 0.0, 0.95, 0.0),
    'drap': ((0.72, 0.72, 0.71), 0.0, 0.9, 0.0),
    'chene_h': ((0.52, 0.32, 0.16), 0.0, 0.48, 0.1),
    'noyer_h': ((0.20, 0.11, 0.06), 0.0, 0.45, 0.1),
    'noyer': ((0.20, 0.11, 0.06), 0.0, 0.45, 0.1),
    'marbre': ((0.68, 0.68, 0.67), 0.0, 0.12, 0.5),
    'ceramique': ((0.78, 0.785, 0.78), 0.0, 0.08, 0.8),
    'miroir': ((0.62, 0.70, 0.74), 0.6, 0.08, 1.0),
    'cuir': ((0.10, 0.065, 0.045), 0.0, 0.42, 0.2),
    'feuille': ((0.07, 0.22, 0.045), 0.0, 0.55, 0.1),
    'terre': ((0.06, 0.038, 0.025), 0.0, 0.95, 0.0),
    'terracotta': ((0.50, 0.20, 0.11), 0.0, 0.75, 0.0),
    'osier': ((0.46, 0.31, 0.16), 0.0, 0.8, 0.0),
    'pneu': ((0.022, 0.022, 0.024), 0.0, 0.8, 0.0),
    'papier': ((0.80, 0.77, 0.68), 0.0, 0.8, 0.0),
    'livre_v': ((0.05, 0.16, 0.11), 0.0, 0.6, 0.0),
    'livre_b': ((0.05, 0.10, 0.24), 0.0, 0.6, 0.0),
    'livre_r': ((0.34, 0.05, 0.05), 0.0, 0.6, 0.0),
    'rose': ((0.75, 0.16, 0.30), 0.0, 0.6, 0.0),
    'braise': ((0.75, 0.13, 0.02), 0.0, 0.7, 0.0),
    'trou': ((0.004, 0.004, 0.005), 0.0, 0.95, 0.0),
}


def material(name, image):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    t = m.node_tree
    p = t.nodes['Principled BSDF']
    if name.startswith('img:'):
        # Étiquette : l'image d'origine suit la couche d'UV « src », la cuisson utilise l'autre.
        src = t.nodes.new('ShaderNodeTexImage')
        src.image = bpy.data.images.load(os.path.abspath(name[4:]), check_existing=True)
        uv = t.nodes.new('ShaderNodeUVMap')
        uv.uv_map = 'src'
        t.links.new(uv.outputs[0], src.inputs[0])
        t.links.new(src.outputs[0], p.inputs['Base Color'])
        p.inputs['Roughness'].default_value = 0.35
        if image:
            img = t.nodes.new('ShaderNodeTexImage')
            img.image = image
            img.select = True
            t.nodes.active = img
        return m
    c, metal, rough, coat = MATS[name]
    p.inputs['Base Color'].default_value = (*c, 1)
    p.inputs['Metallic'].default_value = metal
    p.inputs['Roughness'].default_value = rough
    p.inputs['Coat Weight'].default_value = coat
    p.inputs['Coat Roughness'].default_value = 0.08
    if name in EMIS:
        p.inputs['Emission Color'].default_value = (*c, 1)
        p.inputs['Emission Strength'].default_value = EMIS[name]

    def node(kind, **kw):
        n = t.nodes.new(kind)
        for k, v in kw.items():
            setattr(n, k, v)
        return n
    if name in ('buses', 'buses_chrome'):
        # picots de silicone en grille régulière (pas de 1,25 px)
        g = node('ShaderNodeNewGeometry')
        mod = node('ShaderNodeVectorMath', operation='SCALE')
        mod.inputs['Scale'].default_value = 16 / 1.25
        t.links.new(g.outputs['Position'], mod.inputs[0])
        fr = node('ShaderNodeVectorMath', operation='FRACTION')
        t.links.new(mod.outputs[0], fr.inputs[0])
        sub = node('ShaderNodeVectorMath', operation='SUBTRACT')
        sub.inputs[1].default_value = (0.5, 0.5, 0.5)
        t.links.new(fr.outputs[0], sub.inputs[0])
        flat = node('ShaderNodeVectorMath', operation='MULTIPLY')
        flat.inputs[1].default_value = (1, 1, 0)
        t.links.new(sub.outputs[0], flat.inputs[0])
        ln = node('ShaderNodeVectorMath', operation='LENGTH')
        t.links.new(flat.outputs[0], ln.inputs[0])
        ramp = node('ShaderNodeValToRGB')
        ramp.color_ramp.interpolation = 'EASE'
        dot = (0.30, 0.31, 0.33, 1) if name == 'buses' else (0.05, 0.05, 0.055, 1)
        ramp.color_ramp.elements[0].position, ramp.color_ramp.elements[0].color = 0.17, dot
        ramp.color_ramp.elements[1].position, ramp.color_ramp.elements[1].color = 0.25, (*c, 1)
        t.links.new(ln.outputs['Value'], ramp.inputs[0])
        t.links.new(ramp.outputs[0], p.inputs['Base Color'])
    if name in ('chene', 'noyer', 'chene_h', 'noyer_h'):
        # veinage dans la longueur
        co = node('ShaderNodeTexCoord')
        sc = node('ShaderNodeVectorMath', operation='MULTIPLY')
        sc.inputs[1].default_value = (2.2, 26, 26) if name.endswith('_h') else (26, 26, 2.2)
        t.links.new(co.outputs['Object'], sc.inputs[0])
        n = node('ShaderNodeTexNoise')
        n.inputs['Scale'].default_value = 2.2
        n.inputs['Detail'].default_value = 8
        n.inputs['Distortion'].default_value = 0.6
        t.links.new(sc.outputs[0], n.inputs['Vector'])
        ramp = node('ShaderNodeValToRGB')
        e = ramp.color_ramp.elements
        dk = 0.36 if name.startswith('noyer') else 1.0
        e[0].position, e[0].color = 0.32, (0.30 * dk, 0.16 * dk, 0.07 * dk, 1)
        e[1].position, e[1].color = 0.62, (0.60 * dk, 0.39 * dk, 0.20 * dk, 1)
        t.links.new(n.outputs[0], ramp.inputs[0])
        t.links.new(ramp.outputs[0], p.inputs['Base Color'])
    if name in ('tissu', 'velours', 'drap', 'osier'):
        # trame de lin
        co = node('ShaderNodeTexCoord')
        tot = None
        for ax, k in (((0, 0, 1), {'osier': 150.0, 'velours': 330.0, 'drap': 300.0}.get(name, 95.0)), ((1, 1, 0), {'osier': 90.0, 'velours': 290.0, 'drap': 260.0}.get(name, 70.0))):
            dt = node('ShaderNodeVectorMath', operation='DOT_PRODUCT')
            dt.inputs[1].default_value = [a * k for a in ax]
            t.links.new(co.outputs['Object'], dt.inputs[0])
            sn = node('ShaderNodeMath', operation='SINE')
            t.links.new(dt.outputs['Value'], sn.inputs[0])
            if tot is None:
                tot = sn
            else:
                ad = node('ShaderNodeMath', operation='ADD')
                t.links.new(tot.outputs[0], ad.inputs[0])
                t.links.new(sn.outputs[0], ad.inputs[1])
                tot = ad
        rg = node('ShaderNodeMapRange')
        rg.inputs['From Min'].default_value, rg.inputs['From Max'].default_value = -2, 2
        t.links.new(tot.outputs[0], rg.inputs[0])
        mx = node('ShaderNodeMix', data_type='RGBA')
        mx.inputs['A'].default_value = (*[v * {'osier': 0.45, 'drap': 0.95, 'velours': 0.93}.get(name, 0.82) for v in c], 1)
        mx.inputs['B'].default_value = (*[min(v * 1.12, 1) for v in c], 1)
        t.links.new(rg.outputs[0], mx.inputs['Factor'])
        t.links.new(mx.outputs['Result'], p.inputs['Base Color'])
    if name in ('inox', 'alu', 'fonte', 'bronze', 'emaille_bleu', 'emaille_vert', 'laiton', 'cuivre', 'blanc_mat', 'pierre', 'gris_bleu', 'noir_mat', 'marbre', 'terracotta', 'cuir', 'terre', 'feuille'):
        # vie de la matière : rugosité et teinte qui varient un peu
        n = node('ShaderNodeTexNoise')
        n.inputs['Scale'].default_value = {'pierre': 9, 'blanc_mat': 5}.get(name, 14)
        n.inputs['Detail'].default_value = 6
        co = node('ShaderNodeTexCoord')
        t.links.new(co.outputs['Object'], n.inputs['Vector'])
        r = node('ShaderNodeMapRange')
        r.inputs['To Min'].default_value, r.inputs['To Max'].default_value = rough * 0.75, min(rough * 1.3, 1)
        t.links.new(n.outputs[0], r.inputs[0])
        t.links.new(r.outputs[0], p.inputs['Roughness'])
        mix = node('ShaderNodeMix', data_type='RGBA')
        k = {'pierre': 0.45, 'gris_bleu': 0.8, 'terre': 0.5, 'feuille': 0.6, 'marbre': 0.82}.get(name, 0.88)
        mix.inputs['A'].default_value = (*[v * k for v in c], 1)
        mix.inputs['B'].default_value = (*[min(v * (2 - k), 1) for v in c], 1)
        t.links.new(n.outputs[0], mix.inputs['Factor'])
        t.links.new(mix.outputs['Result'], p.inputs['Base Color'])
    if image:
        img = node('ShaderNodeTexImage', image=image)
        img.select = True
        t.nodes.active = img
    return m


# ------------------------------------------------------------------ scène
GROUPS = ['']


def to_bl(p):
    return (p[0] / 16, -p[2] / 16, p[1] / 16)


def reset():
    bpy.ops.wm.read_factory_settings(use_empty=True)
    s = bpy.context.scene
    s.render.engine = 'CYCLES'
    s.cycles.samples = 24 if FAST else 96
    s.cycles.max_bounces = 6
    s.cycles.sample_clamp_indirect = 4
    s.view_settings.view_transform = 'Standard'
    try:
        prefs = bpy.context.preferences.addons['cycles'].preferences
        prefs.compute_device_type = 'OPTIX'
        prefs.get_devices()
        for d in prefs.devices:
            d.use = d.type == 'OPTIX'
        s.cycles.device = 'GPU'
    except Exception as e:
        print('CPU :', e)
    # Studio : la lumière ne dépend que de la hauteur (le meuble peut être tourné dans les quatre sens en jeu).
    w = bpy.data.worlds.new('studio')
    s.world = w
    w.use_nodes = True
    t = w.node_tree
    bg = t.nodes['Background']
    co = t.nodes.new('ShaderNodeTexCoord')
    sep = t.nodes.new('ShaderNodeSeparateXYZ')
    rng = t.nodes.new('ShaderNodeMapRange')
    rng.inputs[1].default_value = -1
    ramp = t.nodes.new('ShaderNodeValToRGB')
    ramp.name = 'rampe'
    e = ramp.color_ramp.elements
    e[0].position, e[0].color = 0.0, (0.34, 0.33, 0.32, 1)
    e[1].position, e[1].color = 1.0, (1.45, 1.47, 1.5, 1)
    for pos, v in ((0.40, 0.42), (0.47, 0.13), (0.53, 0.50), (0.66, 0.80), (0.80, 1.0), (0.90, 1.5)):
        n = e.new(pos)
        n.color = (v, v, v * 1.01, 1)
    t.links.new(co.outputs['Generated'], sep.inputs[0])
    t.links.new(sep.outputs['Z'], rng.inputs[0])
    t.links.new(rng.outputs[0], ramp.inputs[0])
    t.links.new(ramp.outputs[0], bg.inputs[0])
    bg.inputs[1].default_value = 0.92
    return s


def build(parts, name, image):
    GROUPS[:] = ['']
    mats = {}
    objs = []
    for i, p in enumerate(parts):
        me = bpy.data.meshes.new(f'{name}_{i}')
        me.from_pydata([to_bl(v) for v in p.v], [], p.f)
        me.validate()
        o = bpy.data.objects.new(me.name, me)
        bpy.context.collection.objects.link(o)
        key = (p.mat, getattr(p, 'group', ''))   # un matériau par groupe : ceux des sources s'allument à la deuxième cuisson
        if key not in mats:
            mats[key] = material(p.mat, image)
            mats[key]['grp'] = key[1]
        me.materials.append(mats[key])
        lay = me.uv_layers.new(name='bake')
        src = me.uv_layers.new(name='src')
        if hasattr(p, 'uv'):
            for li, loop in enumerate(me.loops):
                src.data[li].uv = p.uv[loop.vertex_index]
        me.uv_layers.active = me.uv_layers['bake']
        me.uv_layers['bake'].active_render = True
        g = getattr(p, 'group', '')
        if g not in GROUPS:
            GROUPS.append(g)
        at = me.attributes.new('grp', 'INT', 'FACE')
        at.data.foreach_set('value', [GROUPS.index(g)] * len(me.polygons))
        bpy.context.view_layer.objects.active = o
        bpy.ops.object.select_all(action='DESELECT')
        o.select_set(True)
        bpy.ops.object.mode_set(mode='EDIT')
        bpy.ops.mesh.select_all(action='SELECT')
        if not hasattr(p, 'uv') and not hasattr(p, 'brut'):
            bpy.ops.mesh.normals_make_consistent(inside=False)
        bpy.ops.object.mode_set(mode='OBJECT')
        bpy.ops.object.shade_smooth_by_angle(angle=math.radians(p.smooth))
        objs.append(o)
    bpy.ops.object.select_all(action='DESELECT')
    for o in objs:
        o.select_set(True)
    bpy.context.view_layer.objects.active = objs[0]
    if len(objs) > 1:
        bpy.ops.object.join()
    return bpy.context.view_layer.objects.active


def surround(kind):
    """Mur, sol ou plafond gris clair : ne sont pas cuits, mais ombrent et renvoient la lumière comme en jeu."""
    m = bpy.data.materials.new('mur')
    m.use_nodes = True
    m.node_tree.nodes['Principled BSDF'].inputs['Base Color'].default_value = (0.42, 0.42, 0.42, 1)
    out = []
    quads = {'mur': [(-24, -8, 16.02), (40, -8, 16.02), (40, 48, 16.02), (-24, 48, 16.02)], 'sol': [(-16, -0.02, -24), (32, -0.02, -24), (32, -0.02, 32), (-16, -0.02, 32)],
             'plafond': [(-8, 16.02, -8), (24, 16.02, -8), (24, 16.02, 24), (-8, 16.02, 24)]}
    for k in kind:
        me = bpy.data.meshes.new(k)
        me.from_pydata([to_bl(v) for v in quads[k]], [], [(0, 1, 2, 3)])
        me.materials.append(m)
        o = bpy.data.objects.new(k, me)
        bpy.context.collection.objects.link(o)
        out.append(o)
    return out


def export(o, path, suite=False):
    me = o.data
    uv, src = me.uv_layers['bake'].data, me.uv_layers['src'].data
    norm = me.corner_normals
    by = {g: [] for g in GROUPS}
    grp = [d.value for d in me.attributes['grp'].data]

    def corner(li, uv=uv):
        v = me.vertices[me.loops[li].vertex_index].co
        n = norm[li].vector
        return (v.x, v.z, -v.y, uv[li].uv.x, 1 - uv[li].uv.y, n.x, n.z, -n.y)
    # Bouts d'un ruban : cuits contre leur voisin, ils seraient noirs. Ils prennent la teinte de la plus grande face de leur matière.
    end = {}
    if suite:
        tip = {p.index for p in me.polygons if abs(p.normal.x) > 0.99}
        for p in me.polygons:
            if p.index in tip:
                big = max((q for q in me.polygons if q.index not in tip and q.material_index == p.material_index), key=lambda q: q.area)
                end[p.index] = sum((uv[i].uv for i in big.loop_indices), uv[0].uv * 0) / len(big.loop_indices)
    for poly in me.polygons:
        L = list(poly.loop_indices)
        quads = by[GROUPS[grp[poly.index]]]
        if GROUPS[grp[poly.index]].startswith('i_'):  # image d'origine, nette : pas passée par la cuisson
            quads.append([corner(i, src) for i in L])
            continue
        if poly.index in end:
            u = end[poly.index]
            c = [(*corner(i)[:3], u.x, 1 - u.y, *corner(i)[5:]) for i in L]
            quads.append(c if len(c) == 4 else c + [c[2]])
            continue
        if len(L) == 4:
            quads.append([corner(i) for i in L])
        elif len(L) == 3:
            c = [corner(i) for i in L]
            quads.append(c + [c[2]])
        else:  # éventail en quads (faces planes : disques, plaques)
            c = [corner(i) for i in L]
            i = 1
            while i < len(c) - 1:
                if i + 2 <= len(c) - 1:
                    quads.append([c[0], c[i], c[i + 1], c[i + 2]])
                    i += 2
                else:
                    quads.append([c[0], c[i], c[i + 1], c[i + 1]])
                    i += 1
    for g, quads in by.items():
        write(path.replace('.mesh', ('_' + g if g else '') + '.mesh'), quads)
    return sum(map(len, by.values()))


def write(path, quads):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'wb') as f:
        f.write(struct.pack('>i', len(quads)))
        for q in quads:
            for c in q:
                f.write(struct.pack('>8f', *c))


def icon(s, name, center, span, yaw=35, pitch=28, extra=()):
    """Vue 3/4 orthographique, fond transparent, 128 px."""
    cam = bpy.data.cameras.new('cam')
    cam.type = 'ORTHO'
    cam.ortho_scale = span / 16
    o = bpy.data.objects.new('cam', cam)
    bpy.context.collection.objects.link(o)
    c = np.array(to_bl(center))
    a, p = math.radians(yaw), math.radians(pitch)
    d = np.array([math.sin(a) * math.cos(p), math.cos(a) * math.cos(p), math.sin(p)])
    o.location = c + d * 6
    from mathutils import Vector
    o.rotation_euler = Vector(-d).to_track_quat('-Z', 'Y').to_euler()
    s.camera = o
    sun = bpy.data.objects.new('cle', bpy.data.lights.new('cle', 'AREA'))
    sun.data.energy = 60
    sun.data.size = 1.6
    sun.location = c + np.array([1.6, 2.2, 2.6])
    sun.rotation_euler = Vector(c - np.array(sun.location)).to_track_quat('-Z', 'Y').to_euler()
    bpy.context.collection.objects.link(sun)
    s.render.film_transparent = True
    s.render.resolution_x = s.render.resolution_y = 256
    s.render.image_settings.file_format = 'PNG'
    s.render.image_settings.color_mode = 'RGBA'
    s.render.filepath = os.path.abspath('build/apercus/' + name + '.png')
    s.cycles.samples = 32 if FAST else 64
    bpy.ops.render.render(write_still=True)


def bake(s, o, image):
    bpy.ops.object.select_all(action='DESELECT')
    o.select_set(True)
    bpy.context.view_layer.objects.active = o
    bpy.ops.object.mode_set(mode='EDIT')
    bpy.ops.mesh.select_all(action='SELECT')
    o.data.uv_layers.active = o.data.uv_layers['bake']
    bpy.ops.uv.smart_project(angle_limit=math.radians(60), island_margin=0.006, area_weight=0.0, correct_aspect=True, scale_to_bounds=False)
    bpy.ops.uv.pack_islands(margin=0.006, rotate=True)
    bpy.ops.object.mode_set(mode='OBJECT')
    s.render.bake.margin = 8
    s.render.bake.margin_type = 'EXTEND'
    bpy.ops.object.bake(type='COMBINED', margin=8, use_clear=True)


def ecarte(o, sens):
    """Portes et tiroirs sont cuits loin du meuble : fermés, l'intérieur serait tout noir et le resterait une fois ouvert. Un bouton de fleur aussi : il noircirait la fleur qui prend sa place."""
    noms = sorted({g.removesuffix('_t') for g in GROUPS if g.startswith(('porte', 'tiroir', 'couvercle', 'm_', 'bouton'))})
    if not noms:
        return
    grp = [d.value for d in o.data.attributes['grp'].data]
    loin = {}
    for p in o.data.polygons:
        g = GROUPS[grp[p.index]].removesuffix('_t')
        if g in noms:
            for v in p.vertices:
                loin[v] = noms.index(g) + 1
    for v, k in loin.items():
        o.data.vertices[v].co.y -= sens * 5 * k
    o.data.update()


LIT = ('glow', 'bulb')


def light_up(o, watts):
    """Allume les sources : diffuseurs et ampoules deviennent émissifs, un peu moins sur les bords."""
    for m in o.data.materials:
        if m.get('grp') not in LIT:
            continue
        t = m.node_tree
        p = t.nodes['Principled BSDF']
        face = t.nodes.new('ShaderNodeLayerWeight')
        face.inputs['Blend'].default_value = 0.35
        rng = t.nodes.new('ShaderNodeMapRange')
        rng.inputs['To Min'].default_value, rng.inputs['To Max'].default_value = watts, watts * 0.62
        t.links.new(face.outputs['Facing'], rng.inputs[0])
        t.links.new(rng.outputs[0], p.inputs['Emission Strength'])
        p.inputs['Emission Color'].default_value = (1, 1, 1, 1)


def save(img, name, size):
    img.filepath_raw = os.path.abspath(A + 'textures/block/' + TEX + name + '.png')
    img.file_format = 'PNG'
    os.makedirs(os.path.dirname(img.filepath_raw), exist_ok=True)
    img.save()


COMPTE = [0]


def asset(name, parts, size=256, walls=('mur',), view=None, glass=None, lit=None, derive=None, suite=False, neutre=False):
    """Tout le trajet d'un modèle. lit : force des sources, pour une deuxième texture <nom>_on.
    derive : {groupe: [(suffixe, fonction)]} : poses d'une pièce mobile, faites après la cuisson.
    suite : ce bloc se prolonge ; ses voisins comptent dans l'éclairage cuit, pour des raccords invisibles. True : gauche et droite ; sinon liste de décalages (x, y, z) en blocs.
    neutre : lumière égale partout, pour ce qui se pose aussi au plafond, retourné."""
    COMPTE[0] += 1
    if ONLY and name not in ONLY or (COMPTE[0] - 1) % PART[1] != PART[0]:
        return
    try:
        _asset(name, parts() if callable(parts) else parts, size, walls, view, glass, lit, derive, suite, neutre)
    except Exception as e:
        print(f'Error {name} : {e!r}')


def _asset(name, parts, size, walls, view, glass, lit, derive, suite, neutre):
    s = reset()
    if neutre:
        for e, v in zip(s.world.node_tree.nodes['rampe'].color_ramp.elements, (1.1, .62, .36, .36, .62, .82, .98, 1.1)):  # même chose vu du dessus ou du dessous
            e.color = (v, v, v, 1)
    if FAST:
        size //= 2
    img = bpy.data.images.new(name, size, size, alpha=False)
    o = build(parts, name, img)
    w = surround(walls)
    for d in [(-1, 0, 0), (1, 0, 0)] if suite is True else suite or ():
        c = bpy.data.objects.new(f'voisin{d}', o.data)
        c.location = (d[0], -d[2], d[1])
        bpy.context.collection.objects.link(c)
        w.append(c)
    ecarte(o, 1)
    bake(s, o, img)
    ecarte(o, -1)
    save(img, name, size)
    n = export(o, A + 'meshes/' + name + '.mesh', suite is True)
    for g, poses in (derive or {}).items():
        path = A + 'meshes/' + name + '_' + g + '.mesh'
        quads = read(path)
        os.remove(path)
        for suffix, f in poses:
            write(path.replace('.mesh', suffix + '.mesh'), [[f(c) for c in q] for q in quads])
    if glass:
        write(A + 'meshes/' + name + '_verre.mesh', glass)
    v = view or {}
    if lit:
        light_up(o, lit)
        bpy.ops.object.select_all(action='DESELECT')
        o.select_set(True)
        bpy.context.view_layer.objects.active = o
        bpy.ops.object.bake(type='COMBINED', margin=8, use_clear=True)
        save(img, name + '_on', size)
    for x in w:
        bpy.data.objects.remove(x)
    if view is not False:
        if glass:
            add_glass(glass[::2])
        icon(s, name, v.get('c', (8, 8, 8)), v.get('span', 24), v.get('yaw', 35), v.get('pitch', 28))
    print(f'== {name} : {n} quads, {size} px')


def read(path):
    d = open(path, 'rb').read()
    n = struct.unpack('>i', d[:4])[0]
    f = struct.unpack(f'>{n * 32}f', d[4:])
    return [[f[q * 32 + i * 8:q * 32 + i * 8 + 8] for i in range(4)] for q in range(n)]


def drop(o, group):
    import bmesh
    bm = bmesh.new()
    bm.from_mesh(o.data)
    lay = bm.faces.layers.int['grp']
    bmesh.ops.delete(bm, geom=[f for f in bm.faces if f[lay] == GROUPS.index(group)], context='FACES')
    bm.to_mesh(o.data)
    bm.free()


def add_glass(quads):
    m = bpy.data.materials.new('verre')
    m.use_nodes = True
    p = m.node_tree.nodes['Principled BSDF']
    p.inputs['Base Color'].default_value = (0.75, 0.92, 0.95, 1)
    p.inputs['Alpha'].default_value = 0.22
    p.inputs['Roughness'].default_value = 0.05
    for i, q in enumerate(quads):
        me = bpy.data.meshes.new(f'verre{i}')
        me.from_pydata([(c[0], -c[2], c[1]) for c in q], [], [(0, 1, 2, 3)])
        me.materials.append(m)
        bpy.context.collection.objects.link(bpy.data.objects.new(me.name, me))


for f in os.environ['MODELES_SCRIPTS'].split(';') if 'MODELES_SCRIPTS' in os.environ else [os.path.join(os.path.dirname(os.path.abspath(__file__)), x) for x in ('meubles.py', 'meubles2.py', 'plantes.py')]:
    exec(open(f, encoding='utf-8').read())
