# Matériel de soin (Multimédia) : bandage, attelle, pommade, défibrillateur. Tenus en main et dans l'inventaire.
croix = lambda x, y, z, k, m='rouge_v', e=.12: [box(x - k, y - k / 3, z - e, x + k, y + k / 3, z + .05, m, .03), box(x - k / 3, y - k, z - e, x + k / 3, y + k, z + .05, m, .03)]
vue = lambda c, span: dict(c=c, span=span, yaw=28, pitch=24)

# bandage : rouleau de gaze posé sur la tranche, un pan déroulé, une agrafe
spire = [(8 + (.7 + 3.1 * k / 72) * math.cos(k * math.pi / 9), 7.2 + (.7 + 3.1 * k / 72) * math.sin(k * math.pi / 9)) for k in range(73)]
def gaze(pts, z0, z1, e=.17):
    V, F, n = [], [], len(pts)
    for i, (x, y) in enumerate(pts):
        a, b = pts[max(i - 1, 0)], pts[min(i + 1, n - 1)]
        dx, dy = b[0] - a[0], b[1] - a[1]
        l = math.hypot(dx, dy) or 1
        nx, ny = -dy / l * e, dx / l * e
        V += [(x + nx, y + ny, z0), (x - nx, y - ny, z0), (x - nx, y - ny, z1), (x + nx, y + ny, z1)]
    for i in range(n - 1):
        a, b = i * 4, i * 4 + 4
        F += [(a + k, b + k, b + (k + 1) % 4, a + (k + 1) % 4) for k in range(4)]
    F += [(0, 1, 2, 3), (n * 4 - 1, n * 4 - 2, n * 4 - 3, n * 4 - 4)]
    return Part(V, F, 'drap', 50)
asset('item_bandage', [lathe((8, 7.2, 4.9), BACK, [(0, 0), (3.72, 0), (3.95, .2), (3.95, 6), (3.72, 6.2), (0, 6.2)], 'drap', 40), gaze(spire, 4.72, 11.28), gaze([(11.9, 7.2), (12.1, 5.4), (12.5, 4.2), (13.4, 3.5), (14.6, 3.3)], 5, 11)]
      + [tube([(8 + 4.0 * math.cos(a), 7.2 + 4.0 * math.sin(a), z) for a in np.linspace(1.2, 1.9, 8)], .16, 'chrome', 8) for z in (7.2, 8.8)], 256, (), vue((8.6, 7, 8), 14), neutre=True)

# attelle : deux coques bleues, mousse, trois sangles
def coque(s):
    return [box(8 + s * 2.6 - .35, 1, 5.2, 8 + s * 2.6 + .35, 15, 10.8, 'bleu_p', .3), box(8 + s * 1.9 - .4, 1.4, 5.5, 8 + s * 1.9 + .4, 14.6, 10.5, 'mousse', .35)]
sangle = lambda y: [box(4.75, y, 4.7, 11.25, y + 1.3, 5.0, 'coque_m', .08), box(4.75, y, 11.0, 11.25, y + 1.3, 11.3, 'coque_m', .08), box(4.7, y, 4.8, 4.98, y + 1.3, 11.2, 'coque_m', .08), box(11.02, y, 4.8, 11.3, y + 1.3, 11.2, 'coque_m', .08), box(8.6, y - .15, 4.45, 10.2, y + 1.45, 4.75, 'plastique', .1)]
asset('item_attelle', coque(-1) + coque(1) + [box(5.4, 1.2, 10.3, 10.6, 14.8, 10.9, 'bleu_p', .25)] + sangle(2.4) + sangle(7.3) + sangle(12.2), 256, (), vue((8, 8, 8), 19), neutre=True)

# pommade : tube aplati vers le haut, bande rouge, bouchon
asset('item_pommade', [cyl((8, 1.2, 8), 1.55, 2.2, 'rouge_v', seg=28), lathe((8, 3.4, 8), UP, [(0, 0), (1.2, 0), (1.3, .3), (2.35, .9), (2.35, 1)], 'blanc', 28),
      Part([(8 + 2.35 * math.cos(t) * (1 + .22 * k / 8), 4.4 + k * 1.15, 8 + 2.35 * math.sin(t) * (1 - .93 * (k / 8) ** 1.3)) for k in range(9) for t in np.linspace(0, 2 * math.pi, 28, endpoint=False)],
           [(k * 28 + (i + 1) % 28, k * 28 + i, k * 28 + 28 + i, k * 28 + 28 + (i + 1) % 28) for k in range(8) for i in range(28)], 'blanc', 60),
      box(5.1, 13.4, 7.72, 10.9, 14.7, 8.28, 'plastique_gris', .08)] + croix(8, 8.9, 6.55, 1.25), 256, (), vue((8, 8, 8), 17), neutre=True)

# défibrillateur : mallette, poignée, écran, deux palettes et leurs fils
asset('item_defibrillateur', [box(2, 2, 5.4, 14, 11.6, 11, 'rouge_v', .7), box(2.7, 2.7, 5.05, 13.3, 10.9, 5.6, 'coque_m', .25), tube([(4.6, 11.3, 8.2), (4.8, 13.4, 8.2), (5.8, 14.1, 8.2), (10.2, 14.1, 8.2), (11.2, 13.4, 8.2), (11.4, 11.3, 8.2)], .55, 'coque', 14),
      box(6.9, 6.7, 4.85, 12.7, 10.3, 5.2, 'dalle', .12)] + [tube([(12.4, 8.3, 4.8), (11.2, 8.3, 4.8), (10.9, 9.0, 4.8), (10.5, 7.2, 4.8), (10.1, 9.8, 4.8), (9.7, 7.6, 4.8), (9.4, 8.3, 4.8), (7.2, 8.3, 4.8)], .09, 'led_v', 6)]
      + [cyl((x, 4.5, 5.1), .62, .35, m, FRONT) for x, m in ((8, 'led_v'), (9.9, 'jaune_s'), (11.8, 'led_r'))] + croix(4.7, 8.6, 5.0, 1.15, 'blanc')
      + [q for x in (3.7, 5.7) for q in (box(x - .75, 3.1, 4.3, x + .75, 6.2, 5.1, 'jaune_s', .25), box(x - .45, 3.7, 3.95, x + .45, 5.6, 4.4, 'coque', .2))]
      + [tube(bezier((x, 3.2, 4.8), (x, 1.2, 3.8), (x + 2, 1.0, 4.2), (8.4, 2.9, 5.2), 12), .16, 'coque', 8) for x in (3.7, 5.7)], 256, (), vue((8, 8, 8), 19), neutre=True)
